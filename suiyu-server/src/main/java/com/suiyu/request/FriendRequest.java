package com.suiyu.request;

import lombok.Data;

/** 发送好友申请的请求，接收人由接口路径指定。 */
@Data
public class FriendRequest {
    /** 申请附言，可省略，去除首尾空白后最多 120 个字符。 */
    private String note;
}
