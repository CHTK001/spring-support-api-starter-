-- =====================================================================
-- V8.2__init_all_account.sql - spring-api-support-common-account-starter 全量表结构
-- 通道: INIT 同步建表（表结构先于种子数据就位）
-- 说明: 本文件是该模块唯一的建表入口。
--
-- 版本递进: V8.1 -> V8.2。FlywayLike 按「脚本名 + 版本」记账。
-- 本文件只持有账号、程序凭据与登录账号表；渠道表归 AI，模板和发送日志归 message。
--
-- 幂等: 建表 IF NOT EXISTS，可反复执行。
-- =====================================================================


-- ---------------------------------------------------------------------
-- 统一账号与服务凭据
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_account` (
    `sys_account_id`             VARCHAR(64)  NOT NULL COMMENT '账号标识（UUID）',
    `sys_account_code`           VARCHAR(128) NOT NULL COMMENT '账号编码（业务唯一键，设备 / 模板按它引用）',
    `sys_account_name`           VARCHAR(128) NOT NULL COMMENT '账号名称（展示用）',
    `sys_account_kind`           VARCHAR(32)  NOT NULL COMMENT '账号种类（API_KEY / EMAIL / SMS）',
    `sys_account_vendor`         VARCHAR(64)  DEFAULT NULL COMMENT '厂商 / 服务商（如 aliyun / smtp / huawei）',
    `sys_account_channel_key`    VARCHAR(128) DEFAULT NULL COMMENT '所属渠道标识（可空）',
    `sys_account_username`       VARCHAR(255) DEFAULT NULL COMMENT '登录名 / 发件邮箱 / 手机号',
    `sys_account_secret`         TEXT         DEFAULT NULL COMMENT '敏感凭据（enc: 前缀密文）',
    `sys_account_endpoint`       VARCHAR(512) DEFAULT NULL COMMENT '服务地址（SMTP/POP 主机、API baseUrl）',
    `sys_account_config`         TEXT         DEFAULT NULL COMMENT '类型专属配置 JSON（端口/SSL/默认发件人等）',
    `sys_account_owner`          VARCHAR(64)  DEFAULT NULL COMMENT '归属用户（空表示部署级共享）',
    `sys_account_status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1 启用 / 0 停用）',
    `sys_account_default`        TINYINT      NOT NULL DEFAULT 0 COMMENT '是否同种类默认账号',
    `sys_account_verify_status`  VARCHAR(16)  NOT NULL DEFAULT 'UNKNOWN' COMMENT '校验状态（UNKNOWN/VALID/INVALID）',
    `sys_account_verify_at`      BIGINT       DEFAULT NULL COMMENT '最近校验时间（毫秒）',
    `sys_account_verify_message` VARCHAR(512) DEFAULT NULL COMMENT '最近校验结果说明',
    `sys_account_deleted`        TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0 正常 / 1 已删除）',
    `sys_account_created_at`     BIGINT       DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_account_updated_at`     BIGINT       DEFAULT NULL COMMENT '更新时间（毫秒）',
    PRIMARY KEY (`sys_account_id`),
    UNIQUE KEY `uk_account_code` (`sys_account_code`),
    KEY `idx_account_kind` (`sys_account_kind`),
    KEY `idx_account_owner` (`sys_account_owner`),
    KEY `idx_account_status` (`sys_account_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='统一账号';

-- ---------------------------------------------------------------------
-- 外部访问密钥（原 V6.5__add_account.sql）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_account_app_key` (
    `sys_account_app_key_id`          VARCHAR(64)  NOT NULL COMMENT '密钥标识（UUID）',
    `sys_account_app_key_name`        VARCHAR(128) NOT NULL COMMENT '密钥名称',
    `sys_account_app_key_app_key`     VARCHAR(128) NOT NULL COMMENT '访问 Key（标识，可明文查询）',
    `sys_account_app_key_secret`      TEXT         DEFAULT NULL COMMENT '访问 Secret（enc: 前缀密文）',
    `sys_account_app_key_owner`       VARCHAR(64)  DEFAULT NULL COMMENT '归属用户（空表示部署级共享）',
    `sys_account_app_key_status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1 启用 / 0 停用）',
    `sys_account_app_key_expire_at`   BIGINT       DEFAULT NULL COMMENT '过期时间（毫秒，空表示永不过期）',
    `sys_account_app_key_ip_whitelist` VARCHAR(512) DEFAULT NULL COMMENT 'IP 白名单（逗号分隔）',
    `sys_account_app_key_remark`      VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `sys_account_app_key_scope`       VARCHAR(1024) DEFAULT NULL COMMENT 'OAuth 授权范围（逗号分隔）',
    `sys_account_app_key_grant_types` VARCHAR(512) DEFAULT NULL COMMENT 'OAuth 授权类型（逗号分隔）',
    `sys_account_app_key_redirect_uris` VARCHAR(2000) DEFAULT NULL COMMENT 'OAuth 回调地址（逗号分隔）',
    `sys_account_app_key_last_used_at` BIGINT      DEFAULT NULL COMMENT '最近使用时间（毫秒）',
    `sys_account_app_key_call_limit`  BIGINT      NOT NULL DEFAULT 0 COMMENT '调用上限次数（0 表示不限制）',
    `sys_account_app_key_call_count`  BIGINT      NOT NULL DEFAULT 0 COMMENT '已用调用次数（仅统计成功鉴权）',
    `sys_account_app_key_deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0 正常 / 1 已删除）',
    `sys_account_app_key_created_at`  BIGINT       DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_account_app_key_updated_at`  BIGINT       DEFAULT NULL COMMENT '更新时间（毫秒）',
    PRIMARY KEY (`sys_account_app_key_id`),
    UNIQUE KEY `uk_app_key` (`sys_account_app_key_app_key`),
    KEY `idx_app_key_owner` (`sys_account_app_key_owner`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号模块外部访问密钥';

-- ---------------------------------------------------------------------
-- Cookie 池（原 V6.5__add_account.sql）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_account_cookie` (
    `sys_account_cookie_id`         VARCHAR(64)  NOT NULL COMMENT 'Cookie 标识（UUID）',
    `sys_account_cookie_name`       VARCHAR(128) NOT NULL COMMENT '名称（展示用）',
    `sys_account_cookie_domain`     VARCHAR(255) DEFAULT NULL COMMENT '作用域域名',
    `sys_account_cookie_path`       VARCHAR(255) DEFAULT '/' COMMENT '作用路径',
    `sys_account_cookie_value`      TEXT         DEFAULT NULL COMMENT 'Cookie 内容（enc: 前缀密文）',
    `sys_account_cookie_owner`      VARCHAR(64)  DEFAULT NULL COMMENT '归属用户（空表示部署级共享）',
    `sys_account_cookie_status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1 启用 / 0 停用）',
    `sys_account_cookie_expire_at`  BIGINT       DEFAULT NULL COMMENT '过期时间（毫秒，空表示会话级）',
    `sys_account_cookie_source`     VARCHAR(64)  DEFAULT NULL COMMENT '来源（如 trae / duckduckgo / manual）',
    `sys_account_cookie_remark`     VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `sys_account_cookie_deleted`    TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0 正常 / 1 已删除）',
    `sys_account_cookie_created_at` BIGINT       DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_account_cookie_updated_at` BIGINT       DEFAULT NULL COMMENT '更新时间（毫秒）',
    PRIMARY KEY (`sys_account_cookie_id`),
    KEY `idx_cookie_owner` (`sys_account_cookie_owner`),
    KEY `idx_cookie_domain` (`sys_account_cookie_domain`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号模块 Cookie 池';

-- ---------------------------------------------------------------------
-- 密钥库（原 V6.6__add_account_secret.sql；V6.7 的类型列与 V6.8 的放宽
-- 已在列定义中内联为最终形态 VARCHAR(64)，索引一并内联）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_account_secret` (
    `sys_account_secret_id`         VARCHAR(64)  NOT NULL COMMENT '密钥标识（UUID）',
    `sys_account_secret_name`       VARCHAR(128) NOT NULL COMMENT '密钥名称（展示用）',
    `sys_account_secret_provider`   VARCHAR(64)  DEFAULT NULL COMMENT '密钥用途 / 厂商（aliyun / tencent / huawei / custom）',
    `sys_account_secret_type`       VARCHAR(64)  DEFAULT NULL COMMENT '密钥类型（多值逗号分隔：sms/mail/storage/payment/api/other）',
    `sys_account_secret_access_key` VARCHAR(255) DEFAULT NULL COMMENT 'AccessKeyId / 账号标识（可明文查询）',
    `sys_account_secret_secret`     TEXT         DEFAULT NULL COMMENT 'AccessKeySecret（enc: 前缀密文）',
    `sys_account_secret_region`     VARCHAR(64)  DEFAULT NULL COMMENT '区域（如 cn-hangzhou）',
    `sys_account_secret_endpoint`   VARCHAR(512) DEFAULT NULL COMMENT '服务地址（可空，按厂商默认）',
    `sys_account_secret_owner`      VARCHAR(64)  DEFAULT NULL COMMENT '归属用户（空表示部署级共享）',
    `sys_account_secret_status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1 启用 / 0 停用）',
    `sys_account_secret_remark`     VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `sys_account_secret_deleted`    TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0 正常 / 1 已删除）',
    `sys_account_secret_created_at` BIGINT       DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_account_secret_updated_at` BIGINT       DEFAULT NULL COMMENT '更新时间（毫秒）',
    PRIMARY KEY (`sys_account_secret_id`),
    KEY `idx_account_secret_owner` (`sys_account_secret_owner`),
    KEY `idx_account_secret_provider` (`sys_account_secret_provider`),
    KEY `idx_account_secret_type` (`sys_account_secret_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号模块密钥库';

-- ---------------------------------------------------------------------
-- 上游余额查询配置（原 V6.9__add_credit_config.sql；V6.10 的 AK/SK 两列
-- 已在列定义中内联为最终形态）
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_account_credit_config` (
    `sys_account_credit_config_provider` VARCHAR(64)   NOT NULL COMMENT '上游 provider id（网关里的标识）',
    `sys_account_credit_config_kind`     VARCHAR(32)   DEFAULT NULL COMMENT '查询实现（expression / new-api / sub2api / openai / host，空表示按表达式回落）',
    `sys_account_credit_config_url`      VARCHAR(1024) DEFAULT NULL COMMENT '余额接口地址',
    `sys_account_credit_config_method`   VARCHAR(8)    DEFAULT NULL COMMENT 'HTTP 方法（GET / POST / PUT，空按 GET）',
    `sys_account_credit_config_header`   VARCHAR(64)   DEFAULT NULL COMMENT '令牌请求头名（空按 Authorization）',
    `sys_account_credit_config_token`    TEXT          DEFAULT NULL COMMENT '令牌（enc: 前缀密文）',
    `sys_account_credit_config_expr`     VARCHAR(512)  DEFAULT NULL COMMENT '字段表达式，多段用分号分隔',
    `sys_account_credit_config_billing`  VARCHAR(16)   DEFAULT NULL COMMENT '计费币种口径（usd / cny，空按表达式币种）',
    `sys_account_credit_config_status`   TINYINT       NOT NULL DEFAULT 1 COMMENT '状态（1 启用 / 0 停用）',
    `sys_account_credit_config_remark`   VARCHAR(512)  DEFAULT NULL COMMENT '备注',
    `sys_account_credit_config_deleted`  TINYINT       NOT NULL DEFAULT 0 COMMENT '逻辑删除（0 正常 / 1 已删除）',
    `sys_account_credit_config_created_at` BIGINT      DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_account_credit_config_updated_at` BIGINT      DEFAULT NULL COMMENT '更新时间（毫秒）',
    `sys_account_credit_config_ak`       VARCHAR(512)  DEFAULT NULL COMMENT 'Access Key（AK/SK 签名类余额接口用，enc: 前缀密文）',
    `sys_account_credit_config_sk`       VARCHAR(512)  DEFAULT NULL COMMENT 'Secret Key（AK/SK 签名类余额接口用，enc: 前缀密文）',
    PRIMARY KEY (`sys_account_credit_config_provider`),
    KEY `idx_account_credit_config_status` (`sys_account_credit_config_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='上游余额查询配置';

-- ---------------------------------------------------------------------
-- 外部 API AK/SK 签发台账（V8.1 新增，独立于 sys_account_app_key）
-- AppKey 是「直接比对」的访问密钥；AK/SK 是「客户端签名、服务端验签」的
-- API 凭据，SK 只落密文、不回显。支持启停 / 过期 / IP 白名单 / 可访问前缀。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_account_ak_sk` (
    `sys_account_ak_sk_id`          VARCHAR(64)  NOT NULL COMMENT '密钥标识（UUID）',
    `sys_account_ak_sk_name`        VARCHAR(128) NOT NULL COMMENT '名称',
    `sys_account_ak_sk_ak`          VARCHAR(128) NOT NULL COMMENT 'AccessKeyId（标识，可明文查询）',
    `sys_account_ak_sk_sk`          TEXT         DEFAULT NULL COMMENT 'SecretAccessKey（enc: 前缀密文）',
    `sys_account_ak_sk_owner`       VARCHAR(64)  DEFAULT NULL COMMENT '归属用户（空=部署级共享）',
    `sys_account_ak_sk_status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态（1 启用 / 0 停用）',
    `sys_account_ak_sk_expire_at`   BIGINT       DEFAULT NULL COMMENT '过期时间（毫秒，空=永不过期）',
    `sys_account_ak_sk_ip_whitelist` VARCHAR(512) DEFAULT NULL COMMENT 'IP 白名单（逗号分隔，支持 * 与前缀 *）',
    `sys_account_ak_sk_scopes`      VARCHAR(512) DEFAULT NULL COMMENT '允许的 API 前缀（逗号分隔，空=不限制）',
    `sys_account_ak_sk_remark`      VARCHAR(512) DEFAULT NULL COMMENT '备注',
    `sys_account_ak_sk_last_used_at` BIGINT      DEFAULT NULL COMMENT '最近使用时间（毫秒）',
    `sys_account_ak_sk_call_limit`  BIGINT      NOT NULL DEFAULT 0 COMMENT '调用上限次数（0 表示不限制）',
    `sys_account_ak_sk_call_count`  BIGINT      NOT NULL DEFAULT 0 COMMENT '已用调用次数（仅统计成功验签）',
    `sys_account_ak_sk_deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除（0 正常 / 1 已删除）',
    `sys_account_ak_sk_created_at`  BIGINT       DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_account_ak_sk_updated_at`  BIGINT       DEFAULT NULL COMMENT '更新时间（毫秒）',
    PRIMARY KEY (`sys_account_ak_sk_id`),
    UNIQUE KEY `uk_ak_sk_ak` (`sys_account_ak_sk_ak`),
    KEY `idx_ak_sk_owner` (`sys_account_ak_sk_owner`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账号模块外部 API AK/SK 签发台账';

-- =====================================================================
-- 登录账号（人使用的登录身份）：一个用户多个账号，与外部服务凭据分离。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_login_account` (
    `sys_login_account_id` VARCHAR(64) NOT NULL COMMENT '登录账号标识（UUID）',
    `sys_login_account_user_id` INT NOT NULL COMMENT '所属用户ID（sys_user.sys_user_id）',
    `sys_login_account_type` VARCHAR(32) NOT NULL COMMENT '账号类型：PASSWORD/PHONE/EMAIL/THIRD_PARTY',
    `sys_login_account_identifier` VARCHAR(255) NOT NULL COMMENT '登录标识：用户名/手机号/邮箱/provider:openId',
    `sys_login_account_secret` VARCHAR(255) DEFAULT NULL COMMENT '口令摘要（md5Hex(口令+盐)）',
    `sys_login_account_salt` VARCHAR(255) DEFAULT NULL COMMENT '口令盐',
    `sys_login_account_status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1启用/0停用',
    `sys_login_account_verified` TINYINT NOT NULL DEFAULT 0 COMMENT '是否已验证：1是/0否',
    `sys_login_account_last_login_at` BIGINT DEFAULT NULL COMMENT '最近登录时间（毫秒）',
    `sys_login_account_deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除/1已删除',
    `sys_login_account_created_at` BIGINT DEFAULT NULL COMMENT '创建时间（毫秒）',
    `sys_login_account_updated_at` BIGINT DEFAULT NULL COMMENT '更新时间（毫秒）',
    PRIMARY KEY (`sys_login_account_id`),
    UNIQUE KEY `uk_login_account_type_identifier` (`sys_login_account_type`, `sys_login_account_identifier`),
    KEY `idx_login_account_user` (`sys_login_account_user_id`),
    KEY `idx_login_account_identifier` (`sys_login_account_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录账号（人使用的登录身份）';

-- ---------------------------------------------------------------------
-- 登录账号的第三方身份绑定：挂在账号上，不直接绑用户
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_login_account_third_party` (
    `sys_login_account_third_party_id` VARCHAR(64) NOT NULL COMMENT '绑定标识（UUID）',
    `sys_login_account_third_party_account_id` VARCHAR(64) NOT NULL COMMENT '登录账号ID',
    `sys_login_account_third_party_provider` VARCHAR(64) NOT NULL COMMENT '第三方类型：GITHUB/GITEE/WECHAT等',
    `sys_login_account_third_party_open_id` VARCHAR(128) NOT NULL COMMENT '第三方openId',
    `sys_login_account_third_party_union_id` VARCHAR(128) DEFAULT NULL COMMENT '第三方unionId',
    `sys_login_account_third_party_uid` VARCHAR(128) DEFAULT NULL COMMENT '第三方uid',
    `sys_login_account_third_party_nick_name` VARCHAR(255) DEFAULT NULL COMMENT '第三方昵称',
    `sys_login_account_third_party_avatar` VARCHAR(512) DEFAULT NULL COMMENT '第三方头像',
    `sys_login_account_third_party_status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1已绑定/0已解绑',
    `sys_login_account_third_party_bind_time` DATETIME DEFAULT NULL COMMENT '绑定时间',
    `sys_login_account_third_party_unbind_time` DATETIME DEFAULT NULL COMMENT '解绑时间',
    PRIMARY KEY (`sys_login_account_third_party_id`),
    UNIQUE KEY `uk_login_third_party_provider_open` (`sys_login_account_third_party_provider`, `sys_login_account_third_party_open_id`),
    KEY `idx_login_third_party_account` (`sys_login_account_third_party_account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='登录账号第三方身份绑定';

-- ---------------------------------------------------------------------
-- 存量库增量迁移：调用上限次数（V8.2 追加）
-- 新列已并入上面两处建表语句；这里用 IF NOT EXISTS 兜住已存在的旧表。
-- ---------------------------------------------------------------------
ALTER TABLE `sys_account_app_key`
    ADD COLUMN IF NOT EXISTS `sys_account_app_key_call_limit` BIGINT NOT NULL DEFAULT 0 COMMENT '调用上限次数（0 表示不限制）',
    ADD COLUMN IF NOT EXISTS `sys_account_app_key_call_count` BIGINT NOT NULL DEFAULT 0 COMMENT '已用调用次数（仅统计成功鉴权）';

ALTER TABLE `sys_account_ak_sk`
    ADD COLUMN IF NOT EXISTS `sys_account_ak_sk_call_limit` BIGINT NOT NULL DEFAULT 0 COMMENT '调用上限次数（0 表示不限制）',
    ADD COLUMN IF NOT EXISTS `sys_account_ak_sk_call_count` BIGINT NOT NULL DEFAULT 0 COMMENT '已用调用次数（仅统计成功验签）';
