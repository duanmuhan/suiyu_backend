-- 随遇 MySQL 初始化脚本，对应 suiyu-server/src/main/resources/changelog.yaml。
-- 使用自定义库名时请同时修改下方 CREATE DATABASE 和 USE。
CREATE DATABASE IF NOT EXISTS suiyu DEFAULT CHARACTER SET utf8mb4;
USE suiyu;

SET NAMES utf8mb4;

-- 用户账号与个人资料
CREATE TABLE IF NOT EXISTS suiyu_user (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '用户自增主键，同时作为随遇号',
    phone CHAR(11) NOT NULL COMMENT '登录手机号，唯一',
    username VARCHAR(48) NOT NULL COMMENT '用户昵称，唯一',
    avatar VARCHAR(255) NOT NULL COMMENT '头像地址',
    created_at DATETIME NOT NULL COMMENT '账号创建时间',
    last_login_at DATETIME NOT NULL COMMENT '最近一次验证码登录时间',
    tags VARCHAR(255) COMMENT '个人标签，按展示顺序以换行符分隔',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_phone (phone),
    UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户账号与个人资料';

-- 兼容尚未增加标签字段的旧版用户表。
SET @tags_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'suiyu_user' AND column_name = 'tags'),
    'DO 0',
    'ALTER TABLE suiyu_user ADD COLUMN tags VARCHAR(255) COMMENT ''个人标签，按展示顺序以换行符分隔'''
);
PREPARE tags_migration FROM @tags_sql;
EXECUTE tags_migration;
DEALLOCATE PREPARE tags_migration;

-- 短信登录验证码
CREATE TABLE IF NOT EXISTS suiyu_login_code (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '验证码记录自增主键',
    phone CHAR(11) NOT NULL COMMENT '登录手机号，每个号码只保留一条记录',
    digest CHAR(64) NOT NULL COMMENT '验证码加盐摘要，核销后清空',
    attempts INT NOT NULL DEFAULT 0 COMMENT '当前验证码连续校验失败次数',
    sent_at DATETIME NOT NULL COMMENT '最近一次发送时间，用于限制发送频率',
    expires_at DATETIME NOT NULL COMMENT '验证码失效时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_login_code_phone (phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='短信登录验证码';

-- 用户登录会话
CREATE TABLE IF NOT EXISTS suiyu_session (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '登录会话自增主键，续期时保持不变',
    token_hash CHAR(64) NOT NULL COMMENT '登录令牌的 SHA-256 摘要，续期时替换',
    user_id BIGINT NOT NULL COMMENT '所属用户的随遇号',
    expires_at DATETIME NOT NULL COMMENT '会话到期时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_token_hash (token_hash),
    KEY idx_session_expiry (expires_at),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES suiyu_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户登录会话';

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

-- 兼容已有数据的业务库，保留原业务键的唯一性。每张表的主键变更在同一条 ALTER 内完成。
-- 本地早期版本使用可空 TIMESTAMP，保留其默认值和时区行为。
SET @created_at_type = (SELECT IF(data_type = 'timestamp', 'TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP', 'DATETIME NOT NULL')
    FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_user' AND column_name = 'created_at');
SET @last_login_at_type = (SELECT IF(data_type = 'timestamp', 'TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP', 'DATETIME NOT NULL')
    FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_user' AND column_name = 'last_login_at');
SET @upgrade_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_user' AND column_comment = ''),
    CONCAT('ALTER TABLE suiyu_user
    MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''用户自增主键，同时作为随遇号'',
    MODIFY COLUMN phone CHAR(11) NOT NULL COMMENT ''登录手机号，唯一'',
    MODIFY COLUMN username VARCHAR(48) NOT NULL COMMENT ''用户昵称，唯一'',
    MODIFY COLUMN avatar VARCHAR(255) NOT NULL COMMENT ''头像地址'',
    MODIFY COLUMN created_at ', @created_at_type, ' COMMENT ''账号创建时间'',
    MODIFY COLUMN last_login_at ', @last_login_at_type, ' COMMENT ''最近一次验证码登录时间'',
    MODIFY COLUMN tags VARCHAR(255) COMMENT ''个人标签，按展示顺序以换行符分隔'',
    COMMENT = ''用户账号与个人资料'''),
    'DO 0'
);
PREPARE upgrade_table FROM @upgrade_sql;
EXECUTE upgrade_table;
DEALLOCATE PREPARE upgrade_table;

SET @pk_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_login_code' AND column_name = 'id'),
    'MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''验证码记录自增主键''',
    'DROP PRIMARY KEY, ADD COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''验证码记录自增主键'' FIRST, ADD PRIMARY KEY (id), ADD UNIQUE KEY uk_login_code_phone (phone)'
);
SET @upgrade_sql = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_login_code' AND column_name = 'id') OR
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_login_code' AND column_comment = ''),
    CONCAT('ALTER TABLE suiyu_login_code
    ', @pk_sql, ',
    MODIFY COLUMN phone CHAR(11) NOT NULL COMMENT ''登录手机号，每个号码只保留一条记录'',
    MODIFY COLUMN digest CHAR(64) NOT NULL COMMENT ''验证码加盐摘要，核销后清空'',
    MODIFY COLUMN attempts INT NOT NULL DEFAULT 0 COMMENT ''当前验证码连续校验失败次数'',
    MODIFY COLUMN sent_at DATETIME NOT NULL COMMENT ''最近一次发送时间，用于限制发送频率'',
    MODIFY COLUMN expires_at DATETIME NOT NULL COMMENT ''验证码失效时间'',
    COMMENT = ''短信登录验证码'''),
    'DO 0'
);
PREPARE upgrade_table FROM @upgrade_sql;
EXECUTE upgrade_table;
DEALLOCATE PREPARE upgrade_table;

SET @pk_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_session' AND column_name = 'id'),
    'MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''登录会话自增主键，续期时保持不变''',
    'DROP PRIMARY KEY, ADD COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''登录会话自增主键，续期时保持不变'' FIRST, ADD PRIMARY KEY (id), ADD UNIQUE KEY uk_session_token_hash (token_hash)'
);
SET @upgrade_sql = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_session' AND column_name = 'id') OR
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_session' AND column_comment = ''),
    CONCAT('ALTER TABLE suiyu_session
    ', @pk_sql, ',
    MODIFY COLUMN token_hash CHAR(64) NOT NULL COMMENT ''登录令牌的 SHA-256 摘要，续期时替换'',
    MODIFY COLUMN user_id BIGINT NOT NULL COMMENT ''所属用户的随遇号'',
    MODIFY COLUMN expires_at DATETIME NOT NULL COMMENT ''会话到期时间'',
    COMMENT = ''用户登录会话'''),
    'DO 0'
);
PREPARE upgrade_table FROM @upgrade_sql;
EXECUTE upgrade_table;
DEALLOCATE PREPARE upgrade_table;
