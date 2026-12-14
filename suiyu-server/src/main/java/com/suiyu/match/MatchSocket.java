package com.suiyu.match;

import com.suiyu.service.AuthService;
import com.suiyu.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.suiyu.exception.AuthException;
import org.springframework.dao.DataAccessException;
import lombok.extern.slf4j.Slf4j;
import java.io.IOException;
import java.util.*;

@Slf4j
@Configuration
@EnableWebSocket
@EnableScheduling
@RequiredArgsConstructor
public class MatchSocket extends TextWebSocketHandler implements WebSocketConfigurer {
    private final AuthService auth;
    private final ObjectMapper json;
    private final Map<String, Client> clients = new HashMap<>();
    private final MatchService matches;
    private final String node = UUID.randomUUID().toString();

    private static class Client {
        final WebSocketSession socket;
        long seen = System.currentTimeMillis();
        long paired;
        UserVO user;
        String mode;
        String id;
        boolean ready;
        boolean started;
        Client(WebSocketSession socket) { this.socket = socket; }
    }

    @Bean
    public static ServletServerContainerFactoryBean matchContainer() {
        var container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(1_100_000);
        return container;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/api/match");
    }

    @Override
    public synchronized void afterConnectionEstablished(WebSocketSession socket) {
        clients.put(socket.getId(), new Client(socket));
    }

    @Override
    protected void handleTextMessage(WebSocketSession socket, TextMessage message) throws Exception {
        JsonNode msg = json.readTree(message.getPayload());
        String type = msg.path("type").asString("");
        if ("join".equals(type) || "bind".equals(type)) {
            String token = msg.path("token").asString("");
            UserVO user;
            try {
                user = auth.me(token);
            } catch (com.suiyu.exception.AuthException e) {
                socket.close(new CloseStatus(4001, "login required"));
                return;
            }
            join(socket, user, msg);
        } else {
            receive(socket, type, msg);
        }
    }

    /** bind 认领当前用户的 HTTP 会话，join 则直接通过 WebSocket 排队。 */
    private synchronized void join(WebSocketSession socket, UserVO user, JsonNode msg) throws IOException {
        Client c = clients.get(socket.getId());
        if (c == null || !socket.isOpen()) return;
        if (c.user != null) {
            end(c, 4002);
            return;
        }
        String address = node + ":" + socket.getId();
        if ("bind".equals(msg.path("type").asString(""))) {
            List<?> result = matches.query("http:bind", Long.toString(user.getId()), address);
            if (result.isEmpty()) {
                end(c, 4002);
                return;
            }
            c.id = result.getFirst().toString();
            c.mode = result.get(1).toString();
        } else {
            c.mode = msg.path("mode").asString("");
            try {
                matches.join(user, address, c.mode, msg.path("image").asString(""), msg.path("caption").asString(""));
            } catch (AuthException ex) {
                end(c, ex.getStatus() == 400 && "photo".equals(c.mode) ? 4003 : 4002);
                return;
            }
            c.id = address;
        }
        c.user = user;
        send(c, Map.of("type", "waiting"));
    }

    private synchronized void receive(WebSocketSession socket, String type, JsonNode msg) throws IOException {
        Client c = clients.get(socket.getId());
        if (c == null || c.user == null) return;
        if ("ping".equals(type)) {
            long result = matches.command("ping", c.id);
            if (result != 1) {
                end(c, result == -1 ? 4005 : 4004);
                return;
            }
            c.seen = System.currentTimeMillis();
            send(c, Map.of("type", "pong"));
        } else if ("leave".equals(type)) {
            end(c, 1000);
        } else if ("ready".equals(type) && c.paired != 0 && !c.ready) {
            c.ready = true;
            if (!matches.ready("ready", c.id)) end(c, 4005);
        } else if (c.started && "photo".equals(c.mode) && "chat".equals(type)) {
            String text = msg.path("text").asString("").strip();
            if (!text.isEmpty() && text.length() <= 300)
                relay(c, Map.of("type", "chat", "text", text));
        } else if (c.started && !"photo".equals(c.mode) && "signal".equals(type)
                && msg.path("data").isObject() && msg.path("data").toString().length() < 65536) {
            relay(c, Map.of("type", "signal", "data", msg.path("data")));
        }
    }

    private void relay(Client c, Object event) {
        if (matches.command("relay", c.id, json.writeValueAsString(event)) != 1) end(c, 4005);
    }

    @Scheduled(fixedDelay = 1000)
    public synchronized void tick() {
        long now = System.currentTimeMillis();
        for (Client c : List.copyOf(clients.values())) {
            if (!c.socket.isOpen() || now - c.seen > 16000 ||
                    (c.paired != 0 && !c.started && now - c.paired > 8000)) end(c, 4004);
        }
        matches.pair();
    }

    /** 按实例收件箱顺序投递，确保通话开始通知先于后续信令。 */
    @Scheduled(fixedDelay = 75)
    public synchronized void dispatch() {
        if (clients.isEmpty()) return;
        List<?> batch = matches.query("poll", node);
        for (Object raw : batch) {
            String item = (String) raw;
            int split = item.indexOf('|');
            Client c = clients.get(item.substring(node.length() + 1, split));
            if (c == null) continue;
            String payload = item.substring(split + 1);
            try {
                switch (payload) {
                    case "closed" -> end(c, 1000);
                    case "ended" -> end(c, 4005);
                    case "caller", "callee" -> {
                        c.paired = System.currentTimeMillis();
                        send(c, Map.of("type", "paired"));
                    }
                    default -> {
                        c.started = true;
                        c.socket.sendMessage(new TextMessage(payload));
                    }
                }
            } catch (IOException | IllegalStateException e) {
                end(c, 4004);
            }
        }
    }

    private void send(Client c, Object event) throws IOException {
        c.socket.sendMessage(new TextMessage(json.writeValueAsString(event)));
    }

    @Override
    public synchronized void afterConnectionClosed(WebSocketSession socket, CloseStatus status) {
        end(clients.get(socket.getId()), 1000);
    }

    @Override
    public synchronized void handleTransportError(WebSocketSession socket, Throwable cause) {
        end(clients.get(socket.getId()), 4004);
    }

    /** 先移除本地连接再清理共享会话，防止关闭回调重复通知对方。 */
    private void end(Client c, int code) {
        if (c == null || clients.remove(c.socket.getId()) == null) return;
        if (c.id != null) {
            try {
                matches.command("leave", c.id);
            } catch (DataAccessException e) {
                log.warn("Redis unavailable during match cleanup, waiting for lease expiry", e);
            }
        }
        try {
            if (c.socket.isOpen()) c.socket.close(new CloseStatus(code));
        } catch (IOException ignored) {
            // Already disconnected.
        }
    }
}
