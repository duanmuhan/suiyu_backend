CREATE TABLE IF NOT EXISTS suiyu_friend (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录自增主键',
    user_id BIGINT NOT NULL COMMENT '当前用户编号',
    friend_id BIGINT NOT NULL COMMENT '对方用户编号',
    remark VARCHAR(64) COMMENT '当前用户给好友设置的备注，仅自己可见',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_friend_direction (user_id, friend_id),
    CONSTRAINT fk_friend_owner FOREIGN KEY (user_id) REFERENCES suiyu_user(id),
    CONSTRAINT fk_friend_target FOREIGN KEY (friend_id) REFERENCES suiyu_user(id),
    CONSTRAINT chk_friend_distinct CHECK (user_id <> friend_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友列表，每段好友关系各存两个方向';

CREATE TABLE IF NOT EXISTS suiyu_friend_request (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录自增主键',
    user_id BIGINT NOT NULL COMMENT '申请发起人编号',
    friend_id BIGINT NOT NULL COMMENT '申请接收人编号',
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING' COMMENT '申请状态：PENDING 待处理，FRIEND 已同意，IGNORED 已忽略',
    note VARCHAR(120) COMMENT '好友申请附言',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_friend_request_direction (user_id, friend_id),
    KEY idx_friend_request_inbox (friend_id, status, updated_at),
    CONSTRAINT fk_friend_request_owner FOREIGN KEY (user_id) REFERENCES suiyu_user(id),
    CONSTRAINT fk_friend_request_target FOREIGN KEY (friend_id) REFERENCES suiyu_user(id),
    CONSTRAINT chk_friend_request_distinct CHECK (user_id <> friend_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='好友申请，用户为发起方，对方为接收方';

CREATE TABLE IF NOT EXISTS suiyu_blacklist (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录自增主键',
    user_id BIGINT NOT NULL COMMENT '当前用户编号',
    friend_id BIGINT NOT NULL COMMENT '被拉黑的用户编号',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_blacklist_direction (user_id, friend_id),
    CONSTRAINT fk_blacklist_owner FOREIGN KEY (user_id) REFERENCES suiyu_user(id),
    CONSTRAINT fk_blacklist_target FOREIGN KEY (friend_id) REFERENCES suiyu_user(id),
    CONSTRAINT chk_blacklist_distinct CHECK (user_id <> friend_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='黑名单，仅记录主动拉黑的方向';

CREATE TABLE IF NOT EXISTS suiyu_recent_interaction (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录自增主键',
    user_id BIGINT NOT NULL COMMENT '当前用户编号',
    friend_id BIGINT NOT NULL COMMENT '对方用户编号',
    last_mode VARCHAR(8) COMMENT '最近的匹配方式：voice 语音、video 视频、photo 照片',
    interacted_at DATETIME(6) NOT NULL COMMENT '最近一次双方确认匹配的时间',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '记录创建时间',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '记录最后更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_recent_interaction_direction (user_id, friend_id),
    KEY idx_recent_user_time (user_id, interacted_at),
    CONSTRAINT fk_recent_interaction_owner FOREIGN KEY (user_id) REFERENCES suiyu_user(id),
    CONSTRAINT fk_recent_interaction_target FOREIGN KEY (friend_id) REFERENCES suiyu_user(id),
    CONSTRAINT chk_recent_interaction_distinct CHECK (user_id <> friend_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='双方确认匹配后的最近互动';
