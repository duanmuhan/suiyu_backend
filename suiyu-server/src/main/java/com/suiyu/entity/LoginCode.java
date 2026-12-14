package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 短信登录验证码。 */
@Data
@TableName("suiyu_login_code")
public class LoginCode {
    /** 验证码记录自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录手机号，每个号码只保留一条记录。 */
    private String phone;

    /** 验证码加盐摘要，核销后清空。 */
    private String digest;

    /** 当前验证码连续校验失败次数。 */
    private Integer attempts;

    /** 最近一次发送时间，用于限制发送频率。 */
    private LocalDateTime sentAt;

    /** 验证码失效时间。 */
    private LocalDateTime expiresAt;
}
