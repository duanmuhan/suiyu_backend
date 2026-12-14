package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 好友列表，每段好友关系各存两个方向。 */
@Data
@TableName("suiyu_friend")
public class Friend {
    /** 记录自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 当前用户编号。 */
    private Long userId;

    /** 对方用户编号。 */
    private Long friendId;

    /** 当前用户给好友设置的备注，仅自己可见。 */
    private String remark;

    /** 记录创建时间。 */
    private LocalDateTime createdAt;

    /** 记录最后更新时间。 */
    private LocalDateTime updatedAt;
}
