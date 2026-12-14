package com.suiyu.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 接口操作提示或业务错误信息。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageVO {
    /** 可展示给客户端的提示内容。 */
    private String message;
}
