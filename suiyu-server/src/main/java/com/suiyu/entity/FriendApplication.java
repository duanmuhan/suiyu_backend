package com.suiyu.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 好友申请，用户为发起方，对方为接收方。 */
@Data
@TableName("suiyu_friend_request")
public class FriendApplication {
    /** 记录自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 申请发起人编号。 */
    private Long userId;

    /** 申请接收人编号。 */
    private Long friendId;

    /** 申请状态：PENDING 待处理，FRIEND 已同意，IGNORED 已忽略。 */
    private String status;

    /** 好友申请附言。 */
    private String note;

    /** 记录创建时间。 */
    private LocalDateTime createdAt;

    /** 记录最后更新时间。 */
    private LocalDateTime updatedAt;
}
