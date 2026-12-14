package com.suiyu.mapper;

import com.suiyu.entity.LoginSession;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginSessionMapper extends BaseMapper<LoginSession> {
    /** 按令牌唯一摘要查找会话，令牌轮换不改变自增主键。 */
    default LoginSession findByTokenHash(String tokenHash) {
        return selectOne(Wrappers.<LoginSession>lambdaQuery().eq(LoginSession::getTokenHash, tokenHash));
    }
}

