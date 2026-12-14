package com.suiyu.match;

import com.suiyu.exception.AuthException;
import com.suiyu.request.MatchRequest;
import com.suiyu.service.FriendService;
import org.springframework.context.event.EventListener;
import com.suiyu.vo.MatchStatusVO;
import com.suiyu.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.*;

@Service
@RequiredArgsConstructor
public class MatchService {
    private final ObjectMapper json;
    private final FriendService friends;
    private final StringRedisTemplate redis;
    private static final Set<String> MODES = Set.of("voice", "video", "photo");
    private static final DefaultRedisScript<Long> COMMAND = script(Long.class);
    private static final DefaultRedisScript<List> POLL = script(List.class);

    @Value("${suiyu.match.namespace:suiyu:match}")
    private String namespace;

    private static <T> DefaultRedisScript<T> script(Class<T> type) {
        var script = new DefaultRedisScript<T>();
        script.setLocation(new ClassPathResource("match.lua"));
        script.setResultType(type);
        return script;
    }

    private List<String> keys() {
        return List.of("{" + namespace + "}:");
    }

    long command(String op, String id, String... args) {
        var params = new ArrayList<>(List.of(op, id));
        params.addAll(List.of(args));
        return redis.execute(COMMAND, keys(), params.toArray());
    }

    List<?> query(String op, String... args) {
        var params = new ArrayList<>(List.of(op));
        params.addAll(List.of(args));
        return redis.execute(POLL, keys(), params.toArray());
    }

    /** 三种模式独立配对，Redis 脚本统一处理多个实例同时取人的情况。 */
    void pair() {
        for (String mode : MODES) command("pair", mode);
    }

    /** HTTP 入队先预留会话，后续由同一账号绑定实时连接接收消息。 */
    @Transactional
    public MatchStatusVO join(UserVO user, MatchRequest request) {
        if (request.getMatchType() == null) throw new AuthException(400, "请选择匹配类型");
        String mode = request.getMatchType().name().toLowerCase(Locale.ROOT);
        join(user, "http:" + UUID.randomUUID(), mode, request.getImage(), request.getCaption());
        return new MatchStatusVO("WAITING", request.getMatchType());
    }

    /** 两种入口共用入队逻辑，仅向对方提供公开资料，并在入队时同步双向黑名单。 */
    @Transactional
    public void join(UserVO user, String id, String mode, String image, String caption) {
        if (!MODES.contains(mode)) throw new AuthException(400, "不支持的匹配类型");
        Map<String, String> profile = new HashMap<>();
        profile.put("name", user.getUsername());
        profile.put("avatar", user.getAvatar());
        if ("photo".equals(mode)) {
            if (caption == null) caption = "";
            if (image == null || !image.startsWith("data:image/jpeg;base64,/9j/") ||
                    image.length() > 1_000_000 || caption.length() > 120)
                throw new AuthException(400, "请提供 JPEG 照片，说明最多 120 个字符");
            profile.put("image", image);
            profile.put("caption", caption);
        }
        var args = new ArrayList<>(List.of(mode, Long.toString(user.getId()), json.writeValueAsString(profile)));
        args.addAll(friends.exclusions(user.getId()));
        if (command("join", id, args.toArray(String[]::new)) != 1)
            throw new AuthException(409, "当前账号已在匹配中");
    }

    public MatchStatusVO status(long userId) {
        List<?> result = query("http:status", Long.toString(userId));
        return new MatchStatusVO(result.getFirst().toString(), result.size() == 1 ? null :
                MatchType.valueOf(result.get(1).toString().toUpperCase(Locale.ROOT)));
    }

    /** 黑名单变更立即同步到已排队的会话，双方正在匹配时同步结束。 */
    @EventListener
    public void updateBlock(FriendService.BlockChange change) {
        command(change.isBlocked() ? "block" : "unblock", Long.toString(change.getMe()), Long.toString(change.getOther()));
    }

    /** 只有触发双方首次就绪的请求会收到两个用户编号和模式，避免重复确认刷新互动时间。 */
    boolean ready(String op, String id) {
        List<?> result = query(op, id);
        if (result.size() == 3) {
            friends.interacted(Long.parseLong(result.get(0).toString()), Long.parseLong(result.get(1).toString()),
                    result.get(2).toString());
        }
        return !result.isEmpty();
    }

    public void confirm(long userId) {
        if (!ready("http:ready", Long.toString(userId)))
            throw new AuthException(409, "尚未配对或匹配已结束");
    }

    public void cancel(long userId) {
        if (command("http:cancel", Long.toString(userId)) != 1)
            throw new AuthException(409, "没有可取消的匹配，已开始的会话请使用退出接口");
    }

    public void leave(long userId) {
        if (command("http:leave", Long.toString(userId)) != 1)
            throw new AuthException(409, "当前没有匹配会话");
    }

    public Map<MatchType, Long> counts() {
        List<?> values = query("count");
        var counts = new EnumMap<MatchType, Long>(MatchType.class);
        for (MatchType type : MatchType.values())
            counts.put(type, Long.parseLong(values.get(type.ordinal()).toString()));
        return counts;
    }
}
