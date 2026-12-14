package com.suiyu.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 使用短信验证码登录，首次登录时自动创建账号。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {
    /** 接收验证码的手机号，可带 +86 前缀。 */
    private String phone;
    /** 六位数字验证码，验证成功后立即失效。 */
    private String code;
}
