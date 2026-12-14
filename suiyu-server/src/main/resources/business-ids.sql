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

SET @pk_sql = IF(
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_relationship' AND column_name = 'id'),
    'MODIFY COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''好友关系记录自增主键''',
    'DROP PRIMARY KEY, ADD COLUMN id BIGINT NOT NULL AUTO_INCREMENT COMMENT ''好友关系记录自增主键'' FIRST, ADD PRIMARY KEY (id), ADD UNIQUE KEY uk_relationship_pair (low_id, high_id)'
);
SET @upgrade_sql = IF(
    NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_relationship' AND column_name = 'id') OR
    EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'suiyu_relationship' AND column_comment = ''),
    CONCAT('ALTER TABLE suiyu_relationship
    ', @pk_sql, ',
    MODIFY COLUMN low_id BIGINT NOT NULL COMMENT ''双方中较小的用户编号，与较大编号组成唯一键'',
    MODIFY COLUMN high_id BIGINT NOT NULL COMMENT ''双方中较大的用户编号'',
    MODIFY COLUMN relation_status VARCHAR(12) NOT NULL DEFAULT ''NONE'' COMMENT ''关系状态：NONE 无关系，PENDING 待处理，FRIEND 好友，IGNORED 已忽略'',
    MODIFY COLUMN sender_id BIGINT COMMENT ''最近一次好友申请的发起人编号'',
    MODIFY COLUMN note VARCHAR(120) COMMENT ''好友申请附言'',
    MODIFY COLUMN changed_at DATETIME(6) COMMENT ''最近一次关系变更时间'',
    MODIFY COLUMN low_blocked BOOLEAN NOT NULL DEFAULT FALSE COMMENT ''编号较小的用户是否拉黑对方'',
    MODIFY COLUMN high_blocked BOOLEAN NOT NULL DEFAULT FALSE COMMENT ''编号较大的用户是否拉黑对方'',
    MODIFY COLUMN last_mode VARCHAR(8) COMMENT ''最近一次双方确认的匹配方式：voice 语音、video 视频、photo 照片'',
    MODIFY COLUMN interacted_at DATETIME(6) COMMENT ''最近一次双方确认匹配的时间'',
    COMMENT = ''好友申请、双向关系、拉黑与最近互动'''),
    'DO 0'
);
PREPARE upgrade_table FROM @upgrade_sql;
EXECUTE upgrade_table;
DEALLOCATE PREPARE upgrade_table;
