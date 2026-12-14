package com.suiyu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.suiyu.entity.FriendApplication;
import com.suiyu.vo.FriendVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 好友申请持久层。me 代表当前用户，other 代表对方。 */
@Mapper
public interface FriendApplicationMapper extends BaseMapper<FriendApplication> {
    /** 只返回当前用户收到的申请和处理结果。 */
    List<FriendVO> requests(@Param("me") long me);

    /** 双向检查待处理申请，避免双方交叉申请。 */
    boolean pending(@Param("me") long me, @Param("other") long other);

    /** 当前用户是发起方，目标账号是接收方。 */
    int apply(@Param("me") long me, @Param("other") long other, @Param("note") String note);

    /** 仅接收方可处理对方发来的待审批申请。 */
    int decide(@Param("me") long me, @Param("other") long other, @Param("status") String status);

    /** 重新申请、删除或拉黑时清理双方原有的申请状态。 */
    int clearBoth(@Param("me") long me, @Param("other") long other);
}
