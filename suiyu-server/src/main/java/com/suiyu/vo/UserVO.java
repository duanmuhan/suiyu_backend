package com.suiyu.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserVO {
    private long id;
    private String username;
    private String avatar;
    private String phone;
    private List<String> tags;
}
