-- 随遇 MySQL 初始化脚本，对应 suiyu-server/src/main/resources/changelog.yaml。
-- 使用自定义库名时请同时修改下方 CREATE DATABASE 和 USE。
CREATE DATABASE IF NOT EXISTS suiyu DEFAULT CHARACTER SET utf8mb4;
USE suiyu;

-- 用户资料。标签按行存储，未设置时允许为 NULL。
CREATE TABLE IF NOT EXISTS suiyu_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    phone CHAR(11) NOT NULL,
    username VARCHAR(48) NOT NULL,
    avatar VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL,
    last_login_at DATETIME NOT NULL,
    tags VARCHAR(255),
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_phone (phone),
    UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 兼容尚未增加标签字段的旧版用户表。
SET @tags_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'suiyu_user' AND column_name = 'tags'),
    'DO 0',
    'ALTER TABLE suiyu_user ADD COLUMN tags VARCHAR(255)'
);
PREPARE tags_migration FROM @tags_sql;
EXECUTE tags_migration;
DEALLOCATE PREPARE tags_migration;

-- 登录验证码
CREATE TABLE IF NOT EXISTS suiyu_login_code (
    phone CHAR(11) NOT NULL,
    digest CHAR(64) NOT NULL,
    attempts INT NOT NULL,
    sent_at DATETIME NOT NULL,
    expires_at DATETIME NOT NULL,
    PRIMARY KEY (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 登录会话
CREATE TABLE IF NOT EXISTS suiyu_session (
    token_hash CHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    expires_at DATETIME NOT NULL,
    PRIMARY KEY (token_hash),
    KEY idx_session_expiry (expires_at),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES suiyu_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 每对用户只保留一行，各自独立设置拉黑状态。
CREATE TABLE IF NOT EXISTS suiyu_relationship (
    low_id BIGINT NOT NULL,
    high_id BIGINT NOT NULL,
    relation_status VARCHAR(12) NOT NULL DEFAULT 'NONE',
    sender_id BIGINT,
    note VARCHAR(120),
    changed_at DATETIME(6),
    low_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    high_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    last_mode VARCHAR(8),
    interacted_at DATETIME(6),
    PRIMARY KEY (low_id, high_id),
    KEY idx_relation_high (high_id, interacted_at),
    KEY idx_relation_low (low_id, interacted_at),
    CONSTRAINT fk_relation_low FOREIGN KEY (low_id) REFERENCES suiyu_user(id),
    CONSTRAINT fk_relation_high FOREIGN KEY (high_id) REFERENCES suiyu_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
