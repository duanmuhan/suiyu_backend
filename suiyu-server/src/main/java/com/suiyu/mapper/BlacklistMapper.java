package com.suiyu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.suiyu.entity.Blacklist;
import com.suiyu.vo.FriendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 用户黑名单持久层。me 代表当前用户，other 代表对方。 */
@Mapper
public interface BlacklistMapper extends BaseMapper<Blacklist> {
    /** 仅展示自己主动拉黑的人。 */
    List<FriendVO> blocked(@Param("me") long me);

    /** 匹配时排除我拉黑的人和拉黑我的人。 */
    List<String> exclusions(@Param("me") long me);

    /** 任意方向存在拉黑记录时禁止互动。 */
    boolean isExcluded(@Param("me") long me, @Param("other") long other);

    /** 只建立自己对对方的单向屏蔽。 */
    int block(@Param("me") long me, @Param("other") long other);

    /** 解除时保留对方独立设置的屏蔽。 */
    int unblock(@Param("me") long me, @Param("other") long other);
}
