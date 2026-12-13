package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("suiyu_user")
public class Account {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String phone;
    private String username;
    private String avatar;
    private String tags;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
}


