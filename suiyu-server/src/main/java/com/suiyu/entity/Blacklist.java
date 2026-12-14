package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 黑名单，仅记录主动拉黑的方向。 */
@Data
@TableName("suiyu_blacklist")
public class Blacklist {
    /** 记录自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 当前用户编号。 */
    private Long userId;

    /** 被拉黑的用户编号。 */
    private Long friendId;

    /** 记录创建时间。 */
    private LocalDateTime createdAt;

    /** 记录最后更新时间。 */
    private LocalDateTime updatedAt;
}
