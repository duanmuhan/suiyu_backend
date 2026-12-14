package com.suiyu.service;

import com.suiyu.exception.AuthException;
import com.suiyu.mapper.BlacklistMapper;
import com.suiyu.mapper.FriendApplicationMapper;
import com.suiyu.mapper.FriendMapper;
import com.suiyu.mapper.RecentInteractionMapper;
import com.suiyu.vo.FriendVO;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 维护用户自己的好友列表、申请、黑名单和匹配记录。 */
@Service
@RequiredArgsConstructor
public class FriendService {
    private final FriendMapper friends;
    private final FriendApplicationMapper applications;
    private final BlacklistMapper blacklist;
    private final RecentInteractionMapper interactions;
    private final ApplicationEventPublisher events;

    /** 仅按昵称和随遇号查找，空关键词不返回全站用户。 */
    public List<FriendVO> search(long me, String keyword) {
        String q = keyword.strip();
        if (q.isEmpty()) return List.of();
        if (q.length() > 64) throw new AuthException(400, "搜索内容过长");
        return friends.search(me, q);
    }

    public List<FriendVO> friends(long me) {
        return friends.friends(me);
    }

    public List<FriendVO> requests(long me) {
        return applications.requests(me);
    }

    public List<FriendVO> recent(long me) {
        return friends.recent(me);
    }

    public List<FriendVO> blocked(long me) {
        return blacklist.blocked(me);
    }

    /** 在入队事务中锁住账号，直到 Redis 完成入队，防止拉黑操作遗漏新会话。 */
    public List<String> exclusions(long me) {
        friends.lockUser(me);
        return blacklist.exclusions(me);
    }

    /** 双方确认匹配后才记录互动。若拉黑先完成，不允许迟到的确认事件恢复互动记录。 */
    @Transactional
    public void interacted(long a, long b, String mode) {
        lockPair(a, b);
        if (!blacklist.isExcluded(a, b)) interactions.interacted(a, b, mode);
    }

    /** 所有关系变更都先按相同顺序锁定两个账号，避免并发申请或删除造成单向好友。 */
    private void lockPair(long me, long other) {
        if (other <= 0 || me == other) throw new AuthException(400, "请选择其他用户");
        if (friends.lockUsers(me, other).size() != 2) throw new AuthException(404, "用户不存在");
    }

    /** 双方同一时间只能有一条待审批申请。被忽略后再申请会替换上次处理结果。 */
    @Transactional
    public void apply(long me, long other, String note) {
        note = note == null ? "" : note.strip();
        if (note.length() > 120) throw new AuthException(400, "申请说明最多 120 个字符");
        lockPair(me, other);
        if (blacklist.isExcluded(me, other) || friends.isFriend(me, other) || applications.pending(me, other))
            throw new AuthException(409, "当前无法重复或继续申请");
        applications.clearBoth(me, other);
        applications.apply(me, other, note);
    }

    /** 只有接收人能审批。申请状态和双方好友记录一起提交，任意一步失败均回滚。 */
    @Transactional
    public void decide(long me, long other, boolean accept) {
        lockPair(me, other);
        if (blacklist.isExcluded(me, other) || applications.decide(me, other, accept ? "FRIEND" : "IGNORED") != 1)
            throw new AuthException(409, "没有可处理的好友申请");
        if (accept) friends.addBoth(me, other);
    }

    /** 双向删除好友和原申请，保留已经发生的匹配互动。 */
    @Transactional
    public void delete(long me, long other) {
        lockPair(me, other);
        if (friends.deleteBoth(me, other) == 0) throw new AuthException(409, "双方不是好友");
        applications.clearBoth(me, other);
    }

    /** 通知匹配模块双方是否仍需互相排除，避免单方解封误取消另一方的屏蔽。 */
    @Value
    public static class BlockChange {
        long me;
        long other;
        boolean blocked;
    }

    /** 拉黑只写当前用户的黑名单，同时清除双方好友、申请和互动。解除不会自动恢复关系。 */
    @Transactional
    public void block(long me, long other, boolean block) {
        lockPair(me, other);
        if (block) {
            blacklist.block(me, other);
            friends.deleteBoth(me, other);
            applications.clearBoth(me, other);
            interactions.clearBoth(me, other);
        } else if (blacklist.unblock(me, other) != 1) {
            throw new AuthException(409, "该用户不在黑名单中");
        }
        events.publishEvent(new BlockChange(me, other, blacklist.isExcluded(me, other)));
    }
}
