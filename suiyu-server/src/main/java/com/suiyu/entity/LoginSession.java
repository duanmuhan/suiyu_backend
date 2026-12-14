package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户登录会话。 */
@Data
@TableName("suiyu_session")
public class LoginSession {
    /** 登录会话自增主键，续期时保持不变。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录令牌的 SHA-256 摘要，续期时替换。 */
    private String tokenHash;

    /** 所属用户的随遇号。 */
    private Long userId;

    /** 会话到期时间。 */
    private LocalDateTime expiresAt;
}
