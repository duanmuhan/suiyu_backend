package com.suiyu.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 当前用户的个人资料。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserVO {
    /** 用户自增编号，客户端展示为随遇号。 */
    private long id;
    /** 当前用户的公开昵称。 */
    private String username;
    /** 头像地址，可为相对路径。 */
    private String avatar;
    /** 已隐藏中间四位的手机号。 */
    private String phone;
    /** 按展示顺序排列的个人标签，未设置时返回空列表。 */
    private List<String> tags;
}
