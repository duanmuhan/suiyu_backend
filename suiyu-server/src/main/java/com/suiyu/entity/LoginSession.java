package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("suiyu_session")
public class LoginSession {
    @TableId(type = IdType.INPUT)
    private String tokenHash;
    private Long userId;
    private LocalDateTime expiresAt;
}

