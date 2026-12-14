package com.suiyu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.suiyu.entity.Friend;
import com.suiyu.vo.FriendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 好友关系和对外展示的用户信息持久层。me 代表当前用户，other 代表对方。 */
@Mapper
public interface FriendMapper extends BaseMapper<Friend> {
    /** 昵称模糊查询或随遇号精确查询，过滤自己和互相屏蔽的用户。 */
    List<FriendVO> search(@Param("me") long me, @Param("q") String q);

    /** 从当前用户的好友列表取对方资料。 */
    List<FriendVO> friends(@Param("me") long me);

    /** 按最后匹配时间倒序取最近五十人。 */
    List<FriendVO> recent(@Param("me") long me);

    /** 入队前锁定账号，避免并发拉黑漏掉新会话。 */
    Long lockUser(@Param("me") long me);

    /** 固定加锁顺序，串行处理双方同时发起的业务操作。 */
    List<Long> lockUsers(@Param("me") long me, @Param("other") long other);

    /** 检查当前用户是否已添加对方。 */
    boolean isFriend(@Param("me") long me, @Param("other") long other);

    /** 同意申请后一次写入双方各自的好友记录。 */
    int addBoth(@Param("me") long me, @Param("other") long other);

    /** 删除任一方的好友时同步移除反向记录。 */
    int deleteBoth(@Param("me") long me, @Param("other") long other);
}
