package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 双方确认匹配后的最近互动。 */
@Data
@TableName("suiyu_recent_interaction")
public class RecentInteraction {
    /** 记录自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 当前用户编号。 */
    private Long userId;

    /** 对方用户编号。 */
    private Long friendId;

    /** 最近的匹配方式：voice 语音、video 视频、photo 照片。 */
    private String lastMode;

    /** 最近一次双方确认匹配的时间。 */
    private LocalDateTime interactedAt;

    /** 记录创建时间。 */
    private LocalDateTime createdAt;

    /** 记录最后更新时间。 */
    private LocalDateTime updatedAt;
}
