package com.suiyu.controller;

import com.suiyu.exception.AuthException;
import com.suiyu.request.LoginRequest;
import com.suiyu.request.SendCodeRequest;
import com.suiyu.request.TagsRequest;
import com.suiyu.service.AuthService;
import com.suiyu.vo.*;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping({"/code", "/sms/send"})
    @Operation(summary = "获取登录验证码")
    public MessageVO send(@RequestBody SendCodeRequest input, HttpServletRequest request) {
        return authService.send(input, request.getRemoteAddr());
    }

    @PostMapping({"/login", "/sms/verify"})
    @Operation(summary = "验证码登录，首次登录自动注册")
    public ResponseEntity<LoginVO> login(@RequestBody LoginRequest input) {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(authService.login(input));
    }

    @PostMapping("/refresh")
    @Operation(summary = "免登续期，使用有效令牌换取新令牌和用户资料")
    public ResponseEntity<LoginVO> refresh(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(authService.refresh(token(auth)));
    }

    @GetMapping("/me")
    @Operation(summary = "查询当前用户")
    public UserVO me(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return authService.me(token(auth));
    }

    @PutMapping("/me/tags")
    @Operation(summary = "替换个人标签，传空数组清空")
    public UserVO updateTags(@RequestHeader(value = "Authorization", defaultValue = "") String auth,
                             @RequestBody TagsRequest input) {
        return authService.updateTags(token(auth), input);
    }

    @PostMapping("/logout")
    @Operation(summary = "退出登录")
    public void logout(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        authService.logout(token(auth));
    }

    private String token(String auth) {
        return auth.startsWith("Bearer ") ? auth.substring(7) : "";
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<MessageVO> handle(AuthException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new MessageVO(ex.getMessage()));
    }
}
