package com.suiyu.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class FriendVO {
    private long id;
    private String name;
    private String avatar;
    private String status;
    private String note;
    private String lastMode;
    private LocalDateTime interactedAt;
}
