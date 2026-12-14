package com.suiyu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.suiyu.entity.RecentInteraction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 最近互动记录持久层。me 代表当前用户，other 代表对方。 */
@Mapper
public interface RecentInteractionMapper extends BaseMapper<RecentInteraction> {
    /** 双方各保留一条最近互动，重复匹配只更新模式和时间。 */
    int interacted(@Param("me") long me, @Param("other") long other, @Param("mode") String mode);

    /** 拉黑时从双方的最近互动中移除。 */
    int clearBoth(@Param("me") long me, @Param("other") long other);
}
