package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("suiyu_login_code")
public class LoginCode {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String digest;
    private Integer attempts;
    private LocalDateTime sentAt;
    private LocalDateTime expiresAt;
}

