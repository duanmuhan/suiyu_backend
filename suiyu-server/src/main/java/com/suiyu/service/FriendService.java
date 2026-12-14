package com.suiyu.service;

import com.suiyu.exception.AuthException;
import com.suiyu.vo.FriendVO;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FriendService {
    private final NamedParameterJdbcTemplate db;
    private final ApplicationEventPublisher events;
    private static final String PAIR = " low_id=LEAST(:me,:other) AND high_id=GREATEST(:me,:other) ";
    private static final String VISIBLE = " AND NOT low_blocked AND NOT high_blocked ";
    private static final String FIELDS = """
            SELECT u.id, u.username AS name, u.avatar,
              CASE WHEN r.low_blocked OR r.high_blocked THEN 'BLOCKED'
                   WHEN r.relation_status='PENDING' THEN IF(r.sender_id=:me,'SENT','RECEIVED')
                   WHEN r.relation_status='IGNORED' AND r.sender_id=:me THEN 'NONE'
                   ELSE COALESCE(r.relation_status,'NONE') END AS status,
              r.note, r.last_mode, r.interacted_at
            """;
    private static final String RELATED = FIELDS + """
            FROM suiyu_relationship r JOIN suiyu_user u ON u.id=IF(r.low_id=:me,r.high_id,r.low_id)
            WHERE (r.low_id=:me OR r.high_id=:me)
            """;
    private static final BeanPropertyRowMapper<FriendVO> MAPPER = new BeanPropertyRowMapper<>(FriendVO.class);

    public List<FriendVO> search(long me, String keyword) {
        String q = keyword.strip();
        if (q.isEmpty()) return List.of();
        if (q.length() > 64) throw new AuthException(400, "搜索内容过长");
        return db.query(FIELDS + """
                FROM suiyu_user u LEFT JOIN suiyu_relationship r
                  ON r.low_id=LEAST(:me,u.id) AND r.high_id=GREATEST(:me,u.id)
                WHERE u.id<>:me AND (r.low_id IS NULL OR (NOT r.low_blocked AND NOT r.high_blocked))
                  AND (CAST(u.id AS CHAR)=:q OR LOCATE(:q,u.username)>0)
                ORDER BY CAST(u.id AS CHAR)=:q DESC, u.username LIMIT 30
                """, Map.of("me", me, "q", q), MAPPER);
    }

    public List<FriendVO> friends(long me) {
        return db.query(RELATED + VISIBLE + " AND relation_status='FRIEND' ORDER BY u.username", Map.of("me", me), MAPPER);
    }

    public List<FriendVO> requests(long me) {
        return db.query(RELATED + VISIBLE + """
                AND sender_id<>:me AND relation_status IN ('PENDING','FRIEND','IGNORED')
                ORDER BY relation_status='PENDING' DESC, changed_at DESC
                """, Map.of("me", me), MAPPER);
    }

    public List<FriendVO> recent(long me) {
        return db.query(RELATED + VISIBLE + """
                AND interacted_at IS NOT NULL ORDER BY interacted_at DESC, u.id LIMIT 50
                """, Map.of("me", me), MAPPER);
    }

    public List<FriendVO> blocked(long me) {
        return db.query(RELATED + " AND IF(low_id=:me,low_blocked,high_blocked) ORDER BY changed_at DESC",
                Map.of("me", me), MAPPER);
    }

    public List<String> exclusions(long me) {
        // Keep a concurrent block from missing a session between this read and Redis join.
        db.queryForObject("SELECT id FROM suiyu_user WHERE id=:me FOR UPDATE", Map.of("me", me), Long.class);
        return db.queryForList("""
                SELECT IF(low_id=:me,high_id,low_id) FROM suiyu_relationship
                WHERE (low_id=:me OR high_id=:me) AND (low_blocked OR high_blocked)
                """, Map.of("me", me), String.class);
    }

    public void interacted(long a, long b, String mode) {
        db.update("""
                INSERT INTO suiyu_relationship(low_id,high_id,last_mode,interacted_at)
                VALUES(LEAST(:a,:b),GREATEST(:a,:b),:mode,NOW(6))
                ON DUPLICATE KEY UPDATE last_mode=IF(low_blocked OR high_blocked,last_mode,:mode),
                  interacted_at=IF(low_blocked OR high_blocked,interacted_at,NOW(6))
                """, Map.of("a", a, "b", b, "mode", mode));
    }

    private Map<String, Object> pair(long me, long other) {
        if (other <= 0 || me == other) throw new AuthException(400, "请选择其他用户");
        return Map.of("me", me, "other", other);
    }

    // The unique pair key serializes requests from either direction.
    private void ensurePair(Map<String, Object> args) {
        if (db.queryForList("SELECT id FROM suiyu_user WHERE id=:other", args, Long.class).isEmpty())
            throw new AuthException(404, "用户不存在");
        db.update("""
                INSERT INTO suiyu_relationship(low_id,high_id) VALUES(LEAST(:me,:other),GREATEST(:me,:other))
                ON DUPLICATE KEY UPDATE low_id=low_id
                """, args);
    }

    @Transactional
    public void apply(long me, long other, String note) {
        var args = new java.util.HashMap<>(pair(me, other));
        note = note == null ? "" : note.strip();
        if (note.length() > 120) throw new AuthException(400, "申请说明最多 120 个字符");
        args.put("note", note);
        ensurePair(args);
        int updated = db.update("""
                UPDATE suiyu_relationship SET relation_status='PENDING',sender_id=:me,note=:note,changed_at=NOW(6)
                WHERE relation_status IN ('NONE','IGNORED') AND
                """ + PAIR + VISIBLE, args);
        if (updated != 1) throw new AuthException(409, "当前无法重复或继续申请");
    }

    public void decide(long me, long other, boolean accept) {
        var args = new java.util.HashMap<>(pair(me, other));
        args.put("status", accept ? "FRIEND" : "IGNORED");
        int updated = db.update("""
                UPDATE suiyu_relationship SET relation_status=:status,changed_at=NOW(6)
                WHERE sender_id=:other AND relation_status='PENDING' AND
                """ + PAIR + VISIBLE, args);
        if (updated != 1) throw new AuthException(409, "没有可处理的好友申请");
    }

    public void delete(long me, long other) {
        int updated = db.update("""
                UPDATE suiyu_relationship SET relation_status='NONE',sender_id=NULL,note=NULL,changed_at=NOW(6)
                WHERE relation_status='FRIEND' AND
                """ + PAIR, pair(me, other));
        if (updated != 1) throw new AuthException(409, "双方不是好友");
    }

    @Value
    public static class BlockChange {
        long me;
        long other;
        boolean blocked;
    }

    @Transactional
    public void block(long me, long other, boolean block) {
        var args = pair(me, other);
        db.queryForList("SELECT id FROM suiyu_user WHERE id IN (:me,:other) ORDER BY id FOR UPDATE", args, Long.class);
        String flag = me < other ? "low_blocked" : "high_blocked";
        if (block) {
            ensurePair(args);
            db.update("UPDATE suiyu_relationship SET " + flag + """
                    =TRUE,relation_status='NONE',sender_id=NULL,note=NULL,changed_at=NOW(6),
                    interacted_at=NULL,last_mode=NULL WHERE
                    """ + PAIR, args);
        } else if (db.update("UPDATE suiyu_relationship SET " + flag + "=FALSE WHERE " + PAIR +
                " AND " + flag, args) != 1) {
            throw new AuthException(409, "该用户不在黑名单中");
        }
        boolean excluded = Boolean.TRUE.equals(db.queryForObject(
                "SELECT low_blocked OR high_blocked FROM suiyu_relationship WHERE " + PAIR, args, Boolean.class));
        events.publishEvent(new BlockChange(me, other, excluded));
    }
}
