package com.suiyu.vo;

import lombok.Data;
import java.time.LocalDateTime;

/** 好友、搜索、申请、黑名单及最近互动共用的对方资料，不含手机号。 */
@Data
public class FriendVO {
    /** 对方的随遇号，用于发送申请和管理关系。 */
    private long id;
    /** 对方的公开昵称。 */
    private String name;
    /** 对方的头像地址。 */
    private String avatar;
    /** 相对当前用户的状态：NONE 无关系，SENT 已申请，RECEIVED 待处理，FRIEND 好友，IGNORED 已忽略，BLOCKED 已拉黑。 */
    private String status;
    /** 对方发送的好友申请附言，非申请列表可为空。 */
    private String note;
    /** 最近一次匹配方式，voice 语音、video 视频、photo 照片。 */
    private String lastMode;
    /** 最近一次双方确认匹配的时间，无互动记录时为空。 */
    private LocalDateTime interactedAt;
}
