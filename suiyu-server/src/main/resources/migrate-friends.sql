-- 旧模型中一行代表一对用户。先展开双方各自的视角，再根据不同业务写入新表。
INSERT INTO suiyu_friend (user_id, friend_id, created_at, updated_at)
SELECT IF(d.rev, r.high_id, r.low_id), IF(d.rev, r.low_id, r.high_id),
       COALESCE(r.changed_at, NOW(6)), COALESCE(r.changed_at, NOW(6))
FROM suiyu_relationship r CROSS JOIN (SELECT 0 AS rev UNION ALL SELECT 1) d
WHERE r.relation_status = 'FRIEND' AND NOT r.low_blocked AND NOT r.high_blocked
ON DUPLICATE KEY UPDATE id = suiyu_friend.id;

INSERT INTO suiyu_friend_request (user_id, friend_id, status, note, created_at, updated_at)
SELECT sender_id, IF(sender_id = low_id, high_id, low_id), relation_status, note,
       COALESCE(changed_at, NOW(6)), COALESCE(changed_at, NOW(6))
FROM suiyu_relationship
WHERE sender_id IN (low_id, high_id) AND relation_status IN ('PENDING','FRIEND','IGNORED')
  AND NOT low_blocked AND NOT high_blocked
ON DUPLICATE KEY UPDATE id = suiyu_friend_request.id;

INSERT INTO suiyu_blacklist (user_id, friend_id, created_at, updated_at)
SELECT IF(d.rev, r.high_id, r.low_id), IF(d.rev, r.low_id, r.high_id),
       COALESCE(r.changed_at, NOW(6)), COALESCE(r.changed_at, NOW(6))
FROM suiyu_relationship r CROSS JOIN (SELECT 0 AS rev UNION ALL SELECT 1) d
WHERE IF(d.rev, r.high_blocked, r.low_blocked)
ON DUPLICATE KEY UPDATE id = suiyu_blacklist.id;

INSERT INTO suiyu_recent_interaction (user_id, friend_id, last_mode, interacted_at, created_at, updated_at)
SELECT IF(d.rev, r.high_id, r.low_id), IF(d.rev, r.low_id, r.high_id),
       r.last_mode, r.interacted_at, r.interacted_at, r.interacted_at
FROM suiyu_relationship r CROSS JOIN (SELECT 0 AS rev UNION ALL SELECT 1) d
WHERE r.interacted_at IS NOT NULL AND NOT r.low_blocked AND NOT r.high_blocked
ON DUPLICATE KEY UPDATE id = suiyu_recent_interaction.id;
