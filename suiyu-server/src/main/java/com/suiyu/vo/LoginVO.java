package com.suiyu.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 验证码登录或免登续期成功后的会话信息。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO {
    /** 新签发的登录令牌，客户端应安全保存并替换旧令牌。 */
    private String token;
    /** 当前登录用户的个人资料。 */
    private UserVO user;
}
