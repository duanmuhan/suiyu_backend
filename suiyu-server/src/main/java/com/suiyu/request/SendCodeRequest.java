package com.suiyu.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 请求发送手机登录验证码。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SendCodeRequest {
    /** 待验证的手机号，可带 +86 前缀。 */
    private String phone;
}
