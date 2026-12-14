package com.suiyu.controller;

import com.suiyu.exception.AuthException;
import com.suiyu.request.FriendRequest;
import com.suiyu.service.AuthService;
import com.suiyu.service.FriendService;
import com.suiyu.vo.FriendVO;
import com.suiyu.vo.MessageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/friends")
@RequiredArgsConstructor
@Tag(name = "好友与最近互动")
@SecurityRequirement(name = "matchBearer")
public class FriendController {
    private final AuthService authService;
    private final FriendService friends;

    private long me(String auth) {
        return authService.me(auth.startsWith("Bearer ") ? auth.substring(7) : "").getId();
    }

    @GetMapping
    @Operation(summary = "我的好友")
    public List<FriendVO> friends(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return friends.friends(me(auth));
    }

    @GetMapping("/search")
    @Operation(summary = "按昵称或随遇号搜索")
    public List<FriendVO> search(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @RequestParam String q) {
        return friends.search(me(auth), q);
    }

    @GetMapping("/requests")
    @Operation(summary = "收到的好友申请")
    public List<FriendVO> requests(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return friends.requests(me(auth));
    }

    @GetMapping("/recent")
    @Operation(summary = "最近互动的人")
    public List<FriendVO> recent(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return friends.recent(me(auth));
    }

    @GetMapping("/blocked")
    @Operation(summary = "我的黑名单")
    public List<FriendVO> blocked(@RequestHeader(value = "Authorization", defaultValue = "") String auth) {
        return friends.blocked(me(auth));
    }

    @PostMapping("/requests/{id}")
    @Operation(summary = "发送好友申请")
    public void apply(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @PathVariable long id, @RequestBody(required = false) FriendRequest input) {
        friends.apply(me(auth), id, input == null ? null : input.getNote());
    }

    @PostMapping("/requests/{id}/accept")
    @Operation(summary = "同意申请并互加好友")
    public void accept(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @PathVariable long id) {
        friends.decide(me(auth), id, true);
    }

    @PostMapping("/requests/{id}/ignore")
    @Operation(summary = "忽略申请")
    public void ignore(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @PathVariable long id) {
        friends.decide(me(auth), id, false);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "双向删除好友")
    public void delete(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @PathVariable long id) {
        friends.delete(me(auth), id);
    }

    @PostMapping("/blocked/{id}")
    @Operation(summary = "拉黑并解除好友关系")
    public void block(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @PathVariable long id) {
        friends.block(me(auth), id, true);
    }

    @DeleteMapping("/blocked/{id}")
    @Operation(summary = "取消拉黑")
    public void unblock(@RequestHeader(value = "Authorization", defaultValue = "") String auth, @PathVariable long id) {
        friends.block(me(auth), id, false);
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<MessageVO> handle(AuthException ex) {
        return ResponseEntity.status(ex.getStatus()).body(new MessageVO(ex.getMessage()));
    }
}
