package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户账号与个人资料。 */
@Data
@TableName("suiyu_user")
public class Account {
    /** 用户自增主键，同时作为随遇号。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 登录手机号，唯一。 */
    private String phone;

    /** 用户昵称，唯一。 */
    private String username;

    /** 头像地址。 */
    private String avatar;

    /** 账号创建时间。 */
    private LocalDateTime createdAt;

    /** 最近一次验证码登录时间。 */
    private LocalDateTime lastLoginAt;

    /** 个人标签，按展示顺序以换行符分隔。 */
    private String tags;
}
