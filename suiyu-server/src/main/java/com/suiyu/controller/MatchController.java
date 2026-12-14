package com.suiyu.controller;

import com.suiyu.exception.AuthException;
import com.suiyu.match.MatchService;
import com.suiyu.match.MatchType;
import com.suiyu.request.MatchRequest;
import com.suiyu.service.AuthService;
import com.suiyu.vo.MatchStatusVO;
import com.suiyu.vo.MessageVO;
import com.suiyu.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/match")
@RequiredArgsConstructor
@Tag(name = "实时随机匹配")
@SecurityScheme(name = "matchBearer", type = SecuritySchemeType.HTTP, scheme = "bearer")
@SecurityRequirement(name = "matchBearer")
public class MatchController {
    private final AuthService authService;
    private final MatchService matches;

    private UserVO user(String auth) {
        return authService.me(auth.startsWith("Bearer ") ? auth.substring(7) : "");
    }

    @PostMapping("/join")
    @Operation(summary = "发起随机匹配")
    public MatchStatusVO join(@RequestHeader(value = "Authorization", defaultValue = "") String auth,
                              @RequestBody MatchRequest request) {
        return matches.join(user(auth), request);
    }

    @PostMapping("/cancel")
    @Operation(summary = "取消未开始的匹配")
    public void cancel(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        matches.cancel(user(auth).getId());
    }

    @GetMapping("/status")
    @Operation(summary = "查询当前匹配状态")
    public MatchStatusVO status(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return matches.status(user(auth).getId());
    }

    @PostMapping("/confirm")
    @Operation(summary = "确认配对，双方确认后开始")
    public void confirm(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        matches.confirm(user(auth).getId());
    }

    @PostMapping("/leave")
    @Operation(summary = "退出当前匹配并通知对方")
    public void leave(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        matches.leave(user(auth).getId());
    }

    @GetMapping("/count")
    @Operation(summary = "查询三个队列的等待人数")
    public Map<MatchType, Long> count(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        user(auth);
        return matches.counts();
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<MessageVO> handle(AuthException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new MessageVO(ex.getMessage()));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<MessageVO> unavailable() {
        return ResponseEntity.status(503).body(new MessageVO("匹配服务暂不可用，请稍后重试"));
    }
}
