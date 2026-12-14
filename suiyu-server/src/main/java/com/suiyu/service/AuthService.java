package com.suiyu.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.suiyu.entity.*;
import com.suiyu.mapper.*;
import com.suiyu.request.*;
import com.suiyu.vo.*;
import com.suiyu.exception.AuthException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

@Slf4j
@Service
public class AuthService {
    private static final int SESSION_MONTHS = 6;
    private final AccountMapper accounts;
    private final LoginCodeMapper codes;
    private final LoginSessionMapper sessions;
    private final SecureRandom random = new SecureRandom();
    private final String salt = token();
    private final boolean local;

    public AuthService(AccountMapper accounts, LoginCodeMapper codes, LoginSessionMapper sessions, @Value("${suiyu.local-code:false}") boolean local) {
        this.accounts = accounts;
        this.codes = codes;
        this.sessions = sessions;
        this.local = local;
    }

    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String normalize(String phone) {
        return phone == null ? null : phone.replaceFirst("^\\+86", "");
    }

    private boolean valid(String phone) {
        return phone != null && phone.matches("1[3-9][0-9]{9}");
    }

    @Transactional
    public MessageVO send(SendCodeRequest input, String remoteAddress) {
        String phone = normalize(input.getPhone());
        if (!valid(phone)) throw new AuthException(400, "请输入正确的手机号");
        if (!local || !Set.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1").contains(remoteAddress))
            throw new AuthException(503, "短信服务尚未配置");
        LocalDateTime now = LocalDateTime.now().withNano(0);
        String code = Integer.toString(random.nextInt(100000, 1000000));
        LoginCode entry = new LoginCode();
        entry.setPhone(phone);
        entry.setDigest(hash(salt + phone + code));
        entry.setAttempts(0);
        entry.setSentAt(now);
        entry.setExpiresAt(now.plusMinutes(5));
        int changed;
        if (codes.selectById(phone) == null) {
            try {
                changed = codes.insert(entry);
            } catch (DuplicateKeyException conflict) {
                changed = 0;
            }
        } else {
            changed = codes.update(entry, Wrappers.<LoginCode>lambdaUpdate()
                    .eq(LoginCode::getPhone, phone)
                    .le(LoginCode::getSentAt, now.minusSeconds(60)));
        }
        if (changed == 0) throw new AuthException(429, "请在 60 秒后重试");
        log.info("Local login code (***{}): {}", phone.substring(7), code);
        return new MessageVO("本地调试验证码请查看后端控制台");
    }

    // 验证失败时也要提交错误次数。
    @Transactional(noRollbackFor = AuthException.class)
    public LoginVO login(LoginRequest input) {
        String phone = normalize(input.getPhone());
        if (!valid(phone) || input.getCode() == null || !input.getCode().matches("[0-9]{6}"))
            throw new AuthException(400, "请检查手机号和验证码");
        LocalDateTime now = LocalDateTime.now().withNano(0);
        int consumed = codes.update(Wrappers.<LoginCode>lambdaUpdate()
                .eq(LoginCode::getPhone, phone)
                .eq(LoginCode::getDigest, hash(salt + phone + input.getCode()))
                .lt(LoginCode::getAttempts, 5)
                .gt(LoginCode::getExpiresAt, now)
                .set(LoginCode::getDigest, "")
                .set(LoginCode::getExpiresAt, now));
        if (consumed == 0) {
            codes.update(Wrappers.<LoginCode>lambdaUpdate()
                    .eq(LoginCode::getPhone, phone)
                    .gt(LoginCode::getExpiresAt, now)
                    .lt(LoginCode::getAttempts, 5)
                    .setIncrBy(LoginCode::getAttempts, 1));
            throw new AuthException(401, "验证码错误或已失效");
        }
        Account account = accounts.selectOne(Wrappers.<Account>lambdaQuery().eq(Account::getPhone, phone));
        if (account == null) {
            String seed = token().substring(0, 10);
            account = new Account();
            account.setPhone(phone);
            account.setUsername("随遇_" + seed);
            account.setAvatar("/api/avatar/" + seed + ".svg");
            account.setCreatedAt(now);
            account.setLastLoginAt(now);
            accounts.insert(account);
        } else {
            accounts.update(Wrappers.<Account>lambdaUpdate()
                    .eq(Account::getId, account.getId()).set(Account::getLastLoginAt, now));
        }
        String token = token();
        sessions.delete(Wrappers.<LoginSession>lambdaQuery().le(LoginSession::getExpiresAt, now));
        LoginSession session = new LoginSession();
        session.setTokenHash(hash(token));
        session.setUserId(account.getId());
        session.setExpiresAt(now.plusMonths(SESSION_MONTHS));
        sessions.insert(session);
        return new LoginVO(token, profile(account));
    }

    @Transactional
    public LoginVO refresh(String oldToken) {
        if (oldToken.isBlank()) throw new AuthException(401, "请先登录");
        String nextToken = token();
        String nextHash = hash(nextToken);
        LocalDateTime now = LocalDateTime.now().withNano(0);
        // 在同一条更新中校验有效期并替换主键，并发刷新只有一次能成功。
        int changed = sessions.update(Wrappers.<LoginSession>lambdaUpdate()
                .eq(LoginSession::getTokenHash, hash(oldToken))
                .gt(LoginSession::getExpiresAt, now)
                .set(LoginSession::getTokenHash, nextHash)
                .set(LoginSession::getExpiresAt, now.plusMonths(SESSION_MONTHS)));
        if (changed != 1) throw new AuthException(401, "登录已失效，请重新登录");
        LoginSession session = sessions.selectById(nextHash);
        return new LoginVO(nextToken, profile(accounts.selectById(session.getUserId())));
    }

    private UserVO user(String token) {
        LoginSession session = sessions.selectById(hash(token));
        if (session == null || !session.getExpiresAt().isAfter(LocalDateTime.now())) return null;
        return profile(accounts.selectById(session.getUserId()));
    }

    private UserVO profile(Account account) {
        return new UserVO(account.getId(), account.getUsername(), account.getAvatar(),
                account.getPhone().replaceFirst("(.{3}).{4}", "$1****"),
                account.getTags() == null ? List.of() : account.getTags().lines().toList());
    }

    public UserVO me(String token) {
        UserVO current = user(token);
        if (current == null) throw new AuthException(401, "请先登录");
        return current;
    }

    @Transactional
    public UserVO updateTags(String token, TagsRequest input) {
        UserVO current = me(token);
        String tags = input.toStorage();
        accounts.update(Wrappers.<Account>lambdaUpdate()
                .eq(Account::getId, current.getId()).set(Account::getTags, tags));
        return profile(accounts.selectById(current.getId()));
    }

    public void logout(String token) {
        sessions.deleteById(hash(token));
    }
}
