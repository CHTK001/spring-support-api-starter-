-- =====================================================================
-- V1.0__init_all_api_common_system.sql - spring-api-support-common-system-starter 全量表结构（Flyway 收敛版）
-- 2026-12-01 合并: 原 V1.3__init_all_api_common_system.sql（建表基线）与
--   V1.4__add_api_common_system_menu_columns.sql（sys_menu 六个动态显示列，ADD COLUMN IF NOT EXISTS）
--   按原顺序并入本文件并删除原文件；换新文件名以便存量库补跑新增内容。
-- 通道: INIT 同步建表（表结构先于种子数据就位）
-- 说明: 本文件是本模块唯一的建表入口。本次收敛把
--   V1.2__init_all_api_common_system.sql（全量建表）、
--   V1.2.1__ornament_dynamic_pendants.sql（饰品字典增量）、
--   V1.2.2__ornament_anchor_outfit.sql（锚点列 + 搭配方案表）
--   按版本顺序原样并入本文件并删除原文件。
-- 幂等: 建表一律 CREATE TABLE IF NOT EXISTS；补列走 information_schema +
--   PREPARE/EXECUTE；增量语句均带存在性守卫，可重复执行。FlywayLike 按
--   文件名记账，新文件名对存量库会补跑一次。
-- 顺序: 旧文件内容按 V1.2 -> V1.2.1 -> V1.2.2 原序拼接，未做任何语句改写。
-- =====================================================================

-- >>>>>>> merged from V1.2__init_all_api_common_system.sql <<<<<<<

-- =====================================================================
-- V1.2__init_all_api_common_system.sql - spring-api-support-common-system-starter 全量表结构
-- 通道: INIT 同步建表（表结构先于种子数据就位）
-- 版本递进原因: FlywayLike 按「脚本名 + 版本」记账，命中成功记录即跳过，
--   故本次把 sys_menu 动态显示条件两列的定义对齐到 ENDPOINT 语义后必须递进版本号，
--   否则存量库不会重跑、列注释不会刷新。
-- 迁移口径: 本文件只用通用 SQL（CREATE TABLE IF NOT EXISTS + 内联列定义），
--   无数据字典判存、无动态 SQL 执行段；
--   原 V1.1__initdata_monitor_endpoint_condition.sql 里的
--   sys_menu 两列 MODIFY 改表语句已内联进下面的 CREATE TABLE sys_menu。
-- 幂等: 建表 IF NOT EXISTS，可反复执行。
-- @author CH
-- @since 4.0.0
-- =====================================================================

-- ---------------------------------------------------------------------
-- 来源: V1.0__init_sys_error_log.sql
-- ---------------------------------------------------------------------
/*
 * 前端异常上报日志表 - 数据库初始化脚本
 *
 * 包含表:
 *   - sys_error_log: 前端异常上报日志表, 承接 monitor worker 批量上报的运行时错误
 *
 * 使用 CREATE TABLE IF NOT EXISTS 保证脚本幂等, 已存在的库不会重复建表。
 *
 * @author CH
 * @since 2026-08-08
 */
CREATE TABLE IF NOT EXISTS `sys_error_log` (
  `sys_error_log_id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '异常日志ID',
  `sys_error_key` varchar(512) DEFAULT NULL COMMENT '去重指纹(message+source+行列号归一化)',
  `sys_error_source` varchar(32) DEFAULT NULL COMMENT '异常来源: js:JS运行时错误 rejection:未处理Promise拒绝 resource:资源加载失败 manual:手动捕获',
  `sys_error_message` varchar(2000) DEFAULT NULL COMMENT '异常消息',
  `sys_error_stack` text DEFAULT NULL COMMENT '异常堆栈',
  `sys_error_filename` varchar(512) DEFAULT NULL COMMENT '出错文件URL',
  `sys_error_lineno` INT DEFAULT NULL COMMENT '出错行号',
  `sys_error_colno` INT DEFAULT NULL COMMENT '出错列号',
  `sys_error_resource_url` varchar(512) DEFAULT NULL COMMENT '资源加载失败的目标URL',
  `sys_error_tag_name` varchar(32) DEFAULT NULL COMMENT '资源元素标签(如IMG/SCRIPT/LINK)',
  `sys_error_first_at` BIGINT DEFAULT NULL COMMENT '首次发生时间(毫秒时间戳)',
  `sys_error_count` INT DEFAULT 1 COMMENT '去重窗口内累计发生次数',
  `sys_error_report_time` BIGINT DEFAULT NULL COMMENT '客户端上报时间(毫秒时间戳)',
  `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
  `create_by` INT DEFAULT NULL COMMENT '创建人',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
  `update_by` INT DEFAULT NULL COMMENT '更新人',
  `sys_error_status` int NULL DEFAULT 0 COMMENT '处理状态: 0-未处理 1-已处理 2-已忽略',
  PRIMARY KEY (`sys_error_log_id`),
  KEY `sys_error_log_idx_error_log_source` (`sys_error_source`),
  KEY `sys_error_log_idx_error_log_key` (`sys_error_key`),
  KEY `sys_error_log_idx_error_log_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='前端异常上报日志表';

-- ---------------------------------------------------------------------
-- 来源: SysUserTripartiteBind 实体（第三方账号绑定），此前无对应建表脚本
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user_tripartite_bind` (
  `user_id` int NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `sys_tenant_id` int NULL DEFAULT NULL COMMENT '租户ID',
  `login_code_type` varchar(255) NULL DEFAULT NULL COMMENT '登录类型',
  `login_username` varchar(255) NULL DEFAULT NULL COMMENT '登录账号',
  `login_uuid` varchar(255) NULL DEFAULT NULL COMMENT '三方唯一标识',
  `login_avatar` varchar(255) NULL DEFAULT NULL COMMENT '头像',
  `login_name` varchar(255) NULL DEFAULT NULL COMMENT '昵称',
  `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
  `create_by` int NULL DEFAULT NULL COMMENT '创建人',
  `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
  `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
  `update_by` int NULL DEFAULT NULL COMMENT '更新人',
  `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户第三方绑定';

-- ---------------------------------------------------------------------
-- 来源: 用户域建表自 spring-api-support-system-starter 下沉
-- 本模块已承载 SysUser/SysRole/SysDept/SysUserRole 的实体、Mapper 与登录服务，
-- 建表必须随代码归口；否则任何只嵌入本模块的宿主（如采集调度平台）
-- 在 /v2/user/login 上会因缺表直接失败。
-- ---------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `sys_dept` (
    `sys_dept_id` INT NOT NULL AUTO_INCREMENT COMMENT '机构ID - 主键自增',
    `sys_dept_name` varchar(255)  NULL DEFAULT NULL COMMENT '机构名称 - 组织/部门的显示名称',
    `sys_dept_pid` INT NULL DEFAULT NULL COMMENT '父机构ID - 上级组织的ID，顶级为0',
    `sys_dept_tree_id` varchar(255)  NULL DEFAULT NULL COMMENT '机构链路 - 从根节点到当前节点的ID路径',
    `sys_dept_code` varchar(255)  NULL DEFAULT NULL COMMENT '组织编码 - 机构的唯一业务编码',
    `sys_dept_principal` varchar(255)  NULL DEFAULT NULL COMMENT '部门负责人 - 该部门的负责人姓名',
    `sys_dept_contact` varchar(255)  NULL DEFAULT NULL COMMENT '负责人联系方式 - 负责人的电话或其他联系方式',
    `sys_dept_sort` INT NULL DEFAULT NULL COMMENT '排序优先级 - 数值越小越靠前',
    `sys_dept_status` INT NULL DEFAULT NULL COMMENT '状态 - 0:启用, 1:禁用',
    `sys_dept_remark` varchar(255)  NULL DEFAULT NULL COMMENT '备注 - 附加说明信息',
    `sys_dept_data_permission` INT NULL DEFAULT NULL COMMENT '数据权限类型 - 1:全部可见, 2:本人可见, 3:所在部门可见, 4:所在部门及子级可见, 5:选择的部门可见',
    `sys_dept_data_permission_dept_id` varchar(255)  NULL DEFAULT NULL COMMENT '数据权限可见部门ID列表 - 当数据权限类型为5时，存储可见的部门ID，逗号分隔',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    `sys_dept_data_permission_dept_ids` varchar(1024) NULL DEFAULT NULL COMMENT '自定义数据权限可见的部门ID列表(JSON数组)',
    PRIMARY KEY (`sys_dept_id`),
    INDEX `sys_dept_idx_dept_pid` (`sys_dept_pid`),
    INDEX `sys_dept_idx_dept_code` (`sys_dept_code`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '组织机构表 - 存储系统的部门/组织架构信息';

CREATE TABLE IF NOT EXISTS `sys_role` (
    `sys_role_id` INT NOT NULL AUTO_INCREMENT COMMENT '角色ID - 主键自增',
    `sys_role_name` varchar(255)  NULL DEFAULT NULL COMMENT '角色名称 - 角色的显示名称',
    `sys_role_code` varchar(255)  NULL DEFAULT NULL COMMENT '角色编码 - 角色的唯一标识码，如 ADMIN',
    `sys_role_in_system` INT NULL DEFAULT NULL COMMENT '是否系统角色 - 0:非系统角色, 1:系统内置角色(不可删除)',
    `sys_role_status` INT NULL DEFAULT NULL COMMENT '是否启用 - 0:禁用, 1:启用',
    `sys_role_sort` INT NULL DEFAULT NULL COMMENT '排序优先级 - 数值越小越靠前',
    `sys_role_remark` varchar(255)  NULL DEFAULT NULL COMMENT '备注 - 角色的说明描述',
    `sys_role_hidden` INT NULL DEFAULT 0 COMMENT '是否隐藏 - 0:显示, 1:隐藏(前端不展示)',
    `sys_role_readable` INT NULL DEFAULT NULL COMMENT '角色可读权限位 - 二进制位表示的读权限',
    `sys_role_writeable` INT NULL DEFAULT NULL COMMENT '角色可写权限位 - 二进制位表示的写权限',
    `sys_role_executable` INT NULL DEFAULT NULL COMMENT '角色可执行权限位 - 二进制位表示的执行权限',
    `sys_role_board_card` INT NULL DEFAULT NULL COMMENT '角色可看板类型 - 该角色可查看的看板类型',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    `sys_role_data_scope` int NULL DEFAULT 1 COMMENT '数据权限范围: 1-全部数据 2-本部门数据 3-本部门及以下 4-仅本人数据 5-自定义部门数据',
    `sys_role_data_scope_dept_ids` varchar(512) NULL DEFAULT NULL COMMENT '自定义数据权限部门ID列表(逗号分隔)',
    `sys_role_readonly` int NULL DEFAULT 0 COMMENT '是否只读角色: 0-否 1-是',
    PRIMARY KEY (`sys_role_id`),
    UNIQUE INDEX `sys_role_uk_role_code` (`sys_role_code`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '角色表 - 存储系统角色信息，用于RBAC权限控制';

CREATE TABLE IF NOT EXISTS `sys_user` (
    `sys_user_id` INT NOT NULL AUTO_INCREMENT COMMENT '用户ID - 主键自增',
    `sys_user_username` varchar(255)  NULL DEFAULT NULL COMMENT '用户账号 - 登录使用的唯一账号名',
    `sys_user_nickname` varchar(255)  NULL DEFAULT NULL COMMENT '用户昵称 - 显示名称',
    `sys_user_password` varchar(255)  NULL DEFAULT NULL COMMENT '用户密码 - 加密后的密码',
    `sys_user_salt` varchar(255)  NULL DEFAULT NULL COMMENT '密码盐值 - 用于密码加密的随机字符串',
    `sys_user_delete` INT NOT NULL DEFAULT 0 COMMENT '是否删除 - 0:未删除, 非0:已删除(逻辑删除,值为本行主键,墓碑行互不冲突)',
    `sys_user_status` INT NULL DEFAULT NULL COMMENT '用户状态 - 0:禁用, 1:启用',
    `sys_user_phone` varchar(255)  NULL DEFAULT NULL COMMENT '手机号码 - 用户的手机号',
    `sys_user_email` varchar(255)  NULL DEFAULT NULL COMMENT '电子邮箱 - 用户的邮箱地址',
    `sys_user_sex` INT NULL DEFAULT NULL COMMENT '用户性别 - 0:女, 1:男, 2:其他',
    `sys_user_full_address` varchar(400)  NULL DEFAULT NULL COMMENT '居住地址 - 用户的详细地址',
    `sys_user_in_system` INT NULL DEFAULT NULL COMMENT '是否系统账号 - 0:普通账号, 1:系统内置账号(不可删除)',
    `sys_user_avatar` text  NULL COMMENT '用户头像 - 头像图片的URL或Base64',
    `sys_user_card` varchar(255)  NULL DEFAULT NULL COMMENT '身份证号 - 用户的身份证号码',
    `sys_dept_id` INT NULL DEFAULT NULL COMMENT '所属部门ID - 关联组织机构表',
    `sys_user_remark` varchar(255)  NULL DEFAULT NULL COMMENT '用户备注 - 附加说明信息',
    `sys_user_last_address` varchar(255)  NULL DEFAULT NULL COMMENT '最后登录地点 - 最近一次登录的地理位置',
    `sys_user_register_address` varchar(255)  NULL DEFAULT NULL COMMENT '注册地点 - 用户注册时的地理位置',
    `sys_user_last_ip` varchar(255)  NULL DEFAULT NULL COMMENT '最后登录IP - 最近一次登录的IP地址',
    `sys_user_last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间 - 最近一次登录的时间',
    `sys_user_register_ip` varchar(255)  NULL DEFAULT NULL COMMENT '注册IP - 用户注册时的IP地址',
    `sys_user_login_count` INT NULL DEFAULT NULL COMMENT '登录次数 - 累计登录次数',
    `sys_client_id` varchar(255)  NULL DEFAULT NULL COMMENT '客户端ID - 绑定的客户端标识',
    `sys_user_totp_code` varchar(600)  NULL DEFAULT NULL COMMENT 'TOTP密钥 - 两步验证的加密密钥(Base32编码)',
    `sys_user_birthday` varchar(20)  NULL DEFAULT NULL COMMENT '生日 - 用户出生日期，用于生日头像框等个性化功能',
    `sys_user_avatar_frame` INT NULL DEFAULT NULL COMMENT '头像框ID - 用户选择的头像框样式ID，0为默认',
    `sys_user_avatar_frame_show` INT NULL DEFAULT 0 COMMENT '是否显示头像框 - 0:不显示 1:显示',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    `sys_user_password_update_time` datetime NULL DEFAULT NULL COMMENT '密码修改时间',
    `sys_user_must_change_password` int NULL DEFAULT 0 COMMENT '是否强制修改密码: 0-否 1-是',
    `sys_user_email_verified` INT NULL DEFAULT 0 COMMENT '邮箱是否已验证: 0-未验证 1-已验证',
    `sys_user_email_verify_time` datetime NULL DEFAULT NULL COMMENT '邮箱验证通过时间',
    `sys_user_second_factor_method` varchar(16) NULL DEFAULT NULL COMMENT '二次验证方式 NONE/SMS/EMAIL/TOTP（用户自选）',
    PRIMARY KEY (`sys_user_id`),
    UNIQUE INDEX `sys_user_uk_username` (`sys_user_username`, `sys_user_delete`),
    UNIQUE INDEX `sys_user_uk_email` (`sys_user_email`, `sys_user_delete`),
    INDEX `sys_user_idx_dept_id` (`sys_dept_id`),
    INDEX `sys_user_idx_phone` (`sys_user_phone`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '用户表 - 存储系统用户账号基本信息';

-- 存量库补列：二次验证方式（信息架构守卫，幂等）
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'sys_user_second_factor_method');
SET @ddl := IF(@col_exists = 0,
  'ALTER TABLE sys_user ADD COLUMN sys_user_second_factor_method varchar(16) NULL DEFAULT NULL COMMENT ''二次验证方式 NONE/SMS/EMAIL/TOTP（用户自选）''',
  'SELECT ''skip: sys_user_second_factor_method exists'' AS note');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- =====================================================
-- 角色-菜单关系表 (sys_role_menu)
-- 说明: 归属 spring-api-support-common-system-starter，与 SysRoleMenuMapper 同模块；
--       V1.0__initdata_all_api_system.sql 存在 sys_role_menu 种子数据，
--       缺表会导致启动期 "Table SYS_ROLE_MENU not found" 而整轮初始化中断
-- =====================================================

CREATE TABLE IF NOT EXISTS `sys_role_menu` (
    `sys_role_menu_id` INT NOT NULL AUTO_INCREMENT COMMENT '关联ID - 自增主键',
    `sys_role_id` INT NULL DEFAULT NULL COMMENT '角色ID - 关联角色表',
    `sys_menu_id` INT NULL DEFAULT NULL COMMENT '菜单ID - 关联菜单表',
    PRIMARY KEY (`sys_role_menu_id`),
    INDEX `sys_role_menu_idx_role_id` (`sys_role_id`),
    INDEX `sys_role_menu_idx_menu_id` (`sys_menu_id`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COMMENT = '角色-菜单关系表 - 存储角色拥有的菜单权限';

CREATE TABLE IF NOT EXISTS `sys_user_role` (
    `sys_user_role_id` INT NOT NULL AUTO_INCREMENT COMMENT '关系ID - 主键自增',
    `sys_user_id` INT NULL DEFAULT NULL COMMENT '用户ID - 关联用户表',
    `sys_role_id` INT NULL DEFAULT NULL COMMENT '角色ID - 关联角色表',
    PRIMARY KEY (`sys_user_role_id`),
    INDEX `sys_user_role_idx_user_id` (`sys_user_id`),
    INDEX `sys_user_role_idx_role_id` (`sys_role_id`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '用户-角色关系表 - 存储用户与角色的多对多映射关系';

-- =====================================================
-- 用户登录日志表 (sys_user_log)
-- 来源: 建表自 spring-api-support-system-starter 下沉。
-- 本模块承载 SysUserLogMapper 与 SysUserLogServiceImpl（登录/登出审计写入），
-- 建表必须随代码归口；否则只嵌入本模块的宿主（如采集调度平台）每次登录都抛
-- BadSqlGrammarException: Table "SYS_USER_LOG" not found。
-- =====================================================

CREATE TABLE IF NOT EXISTS `sys_user_log` (
    `sys_log_id` INT NOT NULL AUTO_INCREMENT COMMENT '日志ID - 主键自增',
    `sys_log_username` varchar(255)  NULL DEFAULT NULL COMMENT '登录账号 - 用户登录使用的账号',
    `sys_log_address` text  NULL COMMENT '登录地点 - 根据IP解析的地理位置',
    `sys_log_ip` varchar(255)  NULL DEFAULT NULL COMMENT '登录IP - 用户登录时的IP地址',
    `sys_log_isp` varchar(255)  NULL DEFAULT NULL COMMENT '运营商 - 网络运营商信息',
    `sys_log_system` varchar(255)  NULL DEFAULT NULL COMMENT '操作系统 - 用户使用的操作系统',
    `sys_log_ua` text  NULL COMMENT 'User-Agent - 浏览器完整的UA字符串',
    `sys_log_browser` varchar(255)  NULL DEFAULT NULL COMMENT '浏览器 - 浏览器类型和版本',
    `sys_log_url` text  NULL COMMENT '请求地址 - 登录的API地址',
    `sys_log_app_name` varchar(255)  NULL DEFAULT NULL COMMENT '应用名称 - 请求来源应用标识',
    `sys_log_param` text  NULL COMMENT '请求参数 - 登录请求的参数(脱敏)',
    `sys_log_cost` INT NULL DEFAULT NULL COMMENT '耗时(毫秒) - 登录操作耗时',
    `sys_log_from` varchar(255)  NULL DEFAULT NULL COMMENT '操作类型 - LOGIN:登录, LOGOUT:登出',
    `sys_log_status` INT NULL DEFAULT NULL COMMENT '操作状态 - 0:失败, 1:成功',
    `sys_log_message` text  NULL COMMENT '响应消息 - 登录/登出结果描述',
    `sys_log_fingerprint` varchar(255)  NULL DEFAULT NULL COMMENT '浏览器指纹 - 用于设备识别的指纹',
    `sys_log_login_type` varchar(255)  NULL DEFAULT NULL COMMENT '登录方式 - WEB:网页, APP:应用, GITEE:Gitee等',
    `sys_dept_id` INT NULL DEFAULT NULL COMMENT '所属机构ID - 用户所属的部门ID',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID(用户ID)',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_log_id`),
    INDEX `sys_user_log_idx_username` (`sys_log_username`),
    INDEX `sys_user_log_idx_from` (`sys_log_from`),
    INDEX `sys_user_log_idx_create_time` (`create_time`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '用户登录日志表 - 记录用户登录登出操作';

-- =====================================================================
-- 以下表的 Mapper / Service / Controller 位于 spring-api-support-common-system-starter，
-- 建表语句随 Mapper 所在模块归置，避免只引入本模块时缺表。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `sys_announcement_read` (
    `sys_announcement_read_id` bigint NOT NULL AUTO_INCREMENT,
    `sys_announcement_id` int NULL DEFAULT NULL,
    `sys_user_id` int NULL DEFAULT NULL,
    `sys_user_name` varchar(255) NULL DEFAULT NULL COMMENT '阅读人姓名 - 冗余存储，避免列表查询关联用户表',
    `read_time` datetime NULL DEFAULT NULL,
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_announcement_read_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

-- ---------------------------------------------------------------------
-- sys_firewall_config：统一策略配置表（取代 sys_firewall_ip_blackwhite /
-- sys_firewall_rate_limit_rule / sys_firewall_account_blackwhite 三张表）。
-- 一行 = 一条策略配置。
--
-- 命名说明（2026-09-30）：本表改名自策略命名（表名带 policy 前缀，旧列名同前缀 + _id）。
-- 这批表承载的是「IP 名单 / 限流 / 消息头拦截 / 接口管控」这类请求侧准入控制，
-- 实质是应用防火墙，故整体改名到 firewall 命名，列名与三个索引名同步。
-- Java 侧实体类名（SysPolicyConfig 等）与 REST 路径未变，只是表名对齐。
--
-- 存储约定：type 判别列 + 通用宽列 + config JSON 兜底。
--   type      策略类型，取值见 Java 侧 PolicyConfigType 常量
--   biz_key   业务键：IP 值 / 账号 / dimension:target / 灰度键 / 功能键
--   dimension 限流维度 interface/ip/account；其余 type 统一填空串 ''（不可为 NULL，
--             否则 MySQL 唯一索引把 NULL 视为互不相等，唯一约束会失效）
--   list_type 名单方向 1黑名单 2白名单；非名单类统一填 0
--   config    类型特有字段的 JSON 兜底（灰度权重、命中策略、扩展参数等）
--
-- 唯一键取 (type, dimension, list_type, biz_key)：限流靠 dimension 区分同 target 的不同维度，
-- 黑白名单靠 list_type 允许同一 IP/账号同时存在于黑名单与白名单。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_firewall_config` (
    `sys_firewall_config_id` bigint NOT NULL AUTO_INCREMENT COMMENT '统一策略配置ID',
    `type` varchar(32) NOT NULL COMMENT '策略类型: IP/RATE_LIMIT/ACCOUNT/GRAY/FEATURE',
    `dimension` varchar(20) NOT NULL DEFAULT '' COMMENT '限流维度: interface/ip/account; 其它类型填空串',
    `list_type` int NOT NULL DEFAULT 0 COMMENT '名单方向: 1黑名单 2白名单; 其它类型填0',
    `biz_key` varchar(255) NOT NULL COMMENT '业务键: IP值/账号/dimension:target/灰度键/功能键',
    `biz_value` varchar(1000) NULL DEFAULT NULL COMMENT '宽列值: 灰度目标/命中对象等',
    `status` int NOT NULL DEFAULT 1 COMMENT '状态: 1启用 0禁用',
    `qps` int NULL DEFAULT NULL COMMENT 'QPS: 仅 RATE_LIMIT 使用',
    `burst_size` int NULL DEFAULT NULL COMMENT '突发容量: 仅 RATE_LIMIT 使用',
    `weight` int NULL DEFAULT NULL COMMENT '权重/百分比: 仅 GRAY 使用',
    `sort` int NOT NULL DEFAULT 0 COMMENT '排序值, 越小越靠前',
    `config` text NULL COMMENT '类型特有配置(JSON)',
    `remark` varchar(1000) NULL DEFAULT NULL COMMENT '备注',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`sys_firewall_config_id`),
    -- 不写前缀长度 biz_key(191)：H2 的解析器不认识 MySQL 的前缀索引语法，
    -- 会直接抛 parseIndexColumnList 导致整份 init 脚本建表中止。
    -- 前缀长度本是 MySQL 5.6 的索引长度变通，MySQL 8 默认 DYNAMIC 行格式下
    -- 唯一索引上限 3072 字节，本键四列合计约 1232 字节，整列索引足够。
    -- 去掉后 MySQL 8 与 H2 都能建出这张表。
    UNIQUE KEY `sys_firewall_config_uk_biz` (`type`, `dimension`, `list_type`, `biz_key`),
    KEY `sys_firewall_config_idx_type_status` (`type`, `status`),
    KEY `sys_firewall_config_idx_type_sort` (`type`, `sort`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '统一策略配置表';

-- ---------------------------------------------------------------------
-- 【遗留表 · 仅供一次性数据迁移使用】
--
-- 下面三张表已被 sys_firewall_config 取代。之所以仍在此建表，是因为 Flyway 的 init 与
-- initdata 是两个独立通道：init 跑完才开始跑 initdata，而「搬数据」必须发生在
-- 「删表」之前。若 init 不建这三张表，initdata 里的 INSERT..SELECT 会因表不存在而报错，
-- 且无法在纯 SQL 里做条件执行。
--
-- 因此：init 建空表 → initdata 搬数据；旧版在 initdata 末尾销毁这三张遗留表，
-- 该销毁语句已按「initdata 禁止 DDL」口径移除，遗留空表保留。
-- 历史库数据会被完整搬进 sys_firewall_config。
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_firewall_ip_blackwhite` (
    `sys_ip_id` int NOT NULL AUTO_INCREMENT,
    `sys_ip_type` int NULL DEFAULT NULL,
    `sys_ip_ip` varchar(255) NULL DEFAULT NULL,
    `sys_ip_status` int NULL DEFAULT NULL,
    `sys_ip_remark` varchar(1000) NULL DEFAULT NULL,
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_ip_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT = '遗留表, 迁移后删除';

CREATE TABLE IF NOT EXISTS `sys_firewall_rate_limit_rule` (
    `sys_firewall_rate_limit_rule_id` bigint NOT NULL AUTO_INCREMENT COMMENT '限流规则ID',
    `dimension` varchar(20) NOT NULL COMMENT '限流维度: interface/ip/account',
    `target` varchar(500) NOT NULL COMMENT '匹配目标: 接口路径/IP/账号',
    `qps` int NULL DEFAULT 100 COMMENT '每秒允许请求数(QPS)',
    `burst_size` int NULL DEFAULT 200 COMMENT '突发容量',
    `enabled` tinyint NULL DEFAULT 1 COMMENT '是否启用: 1启用 0禁用',
    `remark` varchar(255) NULL DEFAULT NULL COMMENT '备注',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`sys_firewall_rate_limit_rule_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '遗留表, 迁移后删除';

CREATE TABLE IF NOT EXISTS `sys_firewall_account_blackwhite` (
    `sys_account_bw_id` bigint NOT NULL AUTO_INCREMENT COMMENT '账号黑白名单ID',
    `account` varchar(100) NOT NULL COMMENT '账号',
    `type` int NOT NULL COMMENT '类型: 1黑名单 2白名单',
    `status` int NULL DEFAULT 1 COMMENT '状态: 1启用 0禁用',
    `remark` varchar(255) NULL DEFAULT NULL COMMENT '备注',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`sys_account_bw_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '遗留表, 迁移后删除';

CREATE TABLE IF NOT EXISTS `sys_message` (
    `sys_message_id` int NOT NULL AUTO_INCREMENT,
    `sys_message_title` varchar(255) NULL DEFAULT NULL,
    `sys_message_content` varchar(1000) NULL DEFAULT NULL,
    `sys_message_type` varchar(255) NULL DEFAULT NULL,
    `sys_message_level` varchar(255) NULL DEFAULT NULL,
    `sys_message_channel` varchar(32) NULL DEFAULT 'PLATFORM' COMMENT '渠道类型: PLATFORM/EMAIL/SMS',
    `sys_message_sender_id` int NULL DEFAULT NULL,
    `sys_message_sender_name` varchar(255) NULL DEFAULT NULL,
    `sys_message_receiver_id` int NULL DEFAULT NULL,
    `sys_message_receiver_name` varchar(255) NULL DEFAULT NULL,
    `sys_message_read` int NULL DEFAULT NULL,
    `sys_message_read_time` datetime NULL DEFAULT NULL,
    `sys_message_send_time` datetime NULL DEFAULT NULL,
    `sys_message_expire_time` datetime NULL DEFAULT NULL,
    `sys_message_biz_type` varchar(255) NULL DEFAULT NULL,
    `sys_message_biz_id` varchar(255) NULL DEFAULT NULL,
    `sys_message_url` varchar(255) NULL DEFAULT NULL,
    `sys_message_extra` varchar(1000) NULL DEFAULT NULL,
    `sys_message_status` int NULL DEFAULT NULL,
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS `sys_message_recipient` (
    `sys_message_recipient_id` bigint NOT NULL AUTO_INCREMENT,
    `sys_message_id` bigint NULL DEFAULT NULL COMMENT '关联站内消息ID',
    `recipient_type` varchar(16) NULL DEFAULT NULL COMMENT '接收人类型: USER/EMAIL/PHONE',
    `recipient_address` varchar(255) NULL DEFAULT NULL COMMENT '接收人地址',
    `delivery_status` varchar(16) NULL DEFAULT NULL COMMENT '送达状态: SENT/FAILED',
    `read_status` varchar(16) NULL DEFAULT 'UNREAD' COMMENT '已读状态: READ/UNREAD',
    `read_time` datetime NULL DEFAULT NULL COMMENT '阅读时间',
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_message_recipient_id`),
    KEY `idx_message_recipient_msg` (`sys_message_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS `sys_post` (
    `sys_post_id` bigint NOT NULL AUTO_INCREMENT,
    `sys_post_name` varchar(255) NULL DEFAULT NULL,
    `sys_post_code` varchar(255) NULL DEFAULT NULL,
    `sys_post_sort` int NULL DEFAULT NULL,
    `sys_post_status` int NULL DEFAULT NULL,
    `remark` varchar(1000) NULL DEFAULT NULL,
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_post_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

CREATE TABLE IF NOT EXISTS `sys_user_post` (
    `sys_user_post_id` bigint NOT NULL AUTO_INCREMENT,
    `sys_user_id` int NULL DEFAULT NULL,
    `sys_post_id` bigint NULL DEFAULT NULL,
    PRIMARY KEY (`sys_user_post_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

-- =====================================================================
-- 以下表的 Mapper 位于本模块，建表语句随 Mapper 归置。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `sys_user_account` (
    `sys_account_id` int NOT NULL AUTO_INCREMENT,
    `sys_account_type` varchar(255) NULL DEFAULT NULL,
    `sys_account_openid` varchar(255) NULL DEFAULT NULL,
    `sys_account_unionid` varchar(255) NULL DEFAULT NULL,
    `sys_account_name` varchar(255) NULL DEFAULT NULL,
    `sys_account_avatar` varchar(255) NULL DEFAULT NULL,
    `sys_account_phone` varchar(255) NULL DEFAULT NULL,
    `sys_account_email` varchar(255) NULL DEFAULT NULL,
    `sys_account_forbidden` tinyint NULL DEFAULT NULL,
    `sys_account_login_count` int NULL DEFAULT NULL,
    `sys_account_last_ip` varchar(255) NULL DEFAULT NULL,
    `sys_account_last_ip_address` varchar(255) NULL DEFAULT NULL,
    `sys_account_user_id` int NULL DEFAULT NULL,
    `create_name` varchar(255) NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_account_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci;

-- =====================================================================
-- 以下表的 Mapper / Service / 定时任务位于 spring-api-support-common-system-starter，
-- 建表语句随代码归置；否则只嵌入本模块的宿主会因缺表直接失败。
-- =====================================================================

CREATE TABLE IF NOT EXISTS `sys_menu` (
    `sys_menu_id` INT NOT NULL AUTO_INCREMENT COMMENT '菜单ID - 主键自增',
    `sys_menu_name` varchar(255)  NULL DEFAULT NULL COMMENT '菜单名称(路由名) - 用于路由匹配的唯一名称',
    `sys_menu_path` varchar(255)  NULL DEFAULT NULL COMMENT '菜单路径 - 前端路由路径，如"/manage/user"',
    `sys_menu_i18n` varchar(255)  NULL DEFAULT NULL COMMENT '国际化key - 用于多语言显示',
    `sys_menu_title` varchar(255)  NULL DEFAULT NULL COMMENT '菜单标题 - 显示在界面上的名称',
    `sys_menu_perm` varchar(255)  NULL DEFAULT NULL COMMENT '权限标识 - 如"sys:user:add"',
    `sys_menu_pid` INT NULL DEFAULT NULL COMMENT '父菜单ID - 上级菜单的ID，顶级为0',
    `sys_menu_tree_id` varchar(255)  NULL DEFAULT NULL COMMENT '菜单路径链 - 从根节点到当前节点的ID路径',
    `sys_menu_component` varchar(255)  NULL DEFAULT NULL COMMENT '菜单组件路径 - Vue组件的路径，如"/manage/user/index"',
    `sys_menu_icon` varchar(255)  NULL DEFAULT NULL COMMENT '菜单图标 - 图标名称，如"ep:user"',
    `sys_menu_extra_icon` varchar(255)  NULL DEFAULT NULL COMMENT '右侧额外图标 - 菜单右侧显示的图标',
    `sys_menu_type` INT NULL DEFAULT NULL COMMENT '菜单类型 - 0:菜单, 1:iframe, 2:外链, 3:按钮',
    `sys_menu_sort` INT NULL DEFAULT NULL COMMENT '排序优先级 - 数值越小越靠前',
    `sys_menu_hidden` INT NULL DEFAULT NULL COMMENT '是否隐藏 - 0:显示, 1:隐藏',
    `sys_menu_show_parent` INT NULL DEFAULT NULL COMMENT '是否显示父级菜单 - 0:显示, 1:隐藏父级',
    `sys_menu_hidden_tag` INT NULL DEFAULT NULL COMMENT '是否在标签栏隐藏 - 0:显示, 1:隐藏',
`sys_menu_fixed_tag` INT NULL DEFAULT NULL COMMENT '是否固定标签 - 0:不固定, 1:固定在标签栏',
    `sys_menu_is_tag` tinyint NULL DEFAULT 0 COMMENT '是否开启菜单徽标 - 0:否 1:是',
    `sys_menu_tag_type` varchar(20)  NULL DEFAULT NULL COMMENT '徽标类型 - danger/success/info/warning/primary',
    `sys_menu_tag_name` varchar(50)  NULL DEFAULT NULL COMMENT '徽标名称 - 留空则显示圆点徽标',
    `sys_menu_redirect` varchar(255)  NULL DEFAULT NULL COMMENT '路由重定向地址 - 访问该菜单时跳转的地址',
    `sys_menu_enter_transition` varchar(255)  NULL DEFAULT NULL COMMENT '进场动画 - 页面进入时的动画效果',
    `sys_menu_leave_transition` varchar(255)  NULL DEFAULT NULL COMMENT '离场动画 - 页面离开时的动画效果',
    `sys_menu_active_path` varchar(255)  NULL DEFAULT NULL COMMENT '菜单激活路径 - 当匹配该路径时激活此菜单',
    `sys_menu_frame_src` varchar(255)  NULL DEFAULT NULL COMMENT '内嵌链接地址 - iframe或外链的URL',
    `sys_menu_keep_alive` INT NULL DEFAULT NULL COMMENT '是否缓存页面 - 0:不缓存, 1:缓存(keep-alive)',
    `sys_menu_role` varchar(255)  NULL DEFAULT NULL COMMENT '所属角色编码 - 可访问该菜单的角色编码，逗号分隔',
    `sys_menu_home` INT NULL DEFAULT NULL COMMENT '是否只显示在主页 - 0:否, 1:是',
    `sys_menu_engine` INT NULL DEFAULT NULL COMMENT '是否engine布局主页 - 0:否, 1:是',
    -- SysMenu.sysMenuRemind 映射本列；此前只在实体里有、DDL 里漏了，
    -- 导致按实体字段全量 select 时报 Column "SYS_MENU_REMIND" not found，
    -- 菜单接口直接 500。以 init 脚本为唯一建表来源后必须补上。
    `sys_menu_remind` INT NULL DEFAULT 0 COMMENT '是否脱离菜单控制 - 0:作为菜单处理, 1:只注册路由不作菜单',
    `sys_menu_position` varchar(20) NOT NULL DEFAULT 'standard' COMMENT '菜单位置 - standard:标准(侧边栏) top:顶部(顶栏按钮, 强制 remind=1)',
    `sys_menu_show_type` varchar(20) NOT NULL DEFAULT 'ALWAYS' COMMENT '动态显示条件类型: ALWAYS/CLASS/SPEL/SWITCH/PROPERTY/ENDPOINT',
    `sys_menu_show_value` varchar(500) NULL DEFAULT NULL COMMENT '条件值: 类全名/SpEL表达式/配置键/Actuator端点标识',
    `sys_menu_show_switch` INT NULL DEFAULT 1 COMMENT '开关型条件放行值: 0否 1是',
    `sys_menu_show_key` varchar(255) NULL DEFAULT NULL COMMENT '开关型条件联动的功能键(sys_firewall_config type=FEATURE 的 biz_key)',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_menu_id` DESC),
    INDEX `sys_menu_idx_menu_pid` (`sys_menu_pid`),
    INDEX `sys_menu_idx_menu_perm` (`sys_menu_perm`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '菜单表 - 存储系统菜单和按钮权限信息';

-- ---------------------------------------------------------------------
-- 本文件只定义新库结构。存量菜单缺失的六列由本文件末尾的
-- ADD COLUMN IF NOT EXISTS 段在建表后补齐，
-- 不要求清库重建，也不依赖公共日志/设置初始化器代管菜单表。
-- ---------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `sys_mini_menu` (
    `sys_mini_menu_id` INT NOT NULL AUTO_INCREMENT COMMENT '小程序菜单ID - 主键自增',
    `sys_mini_menu_title` varchar(255)  NULL DEFAULT NULL COMMENT '卡片标题',
    `sys_mini_menu_subtitle` varchar(255)  NULL DEFAULT NULL COMMENT '卡片副标题',
    `sys_mini_menu_category` varchar(128)  NULL DEFAULT NULL COMMENT '卡片分组',
    `sys_mini_menu_path` varchar(255)  NULL DEFAULT NULL COMMENT '小程序页面路径',
    `sys_mini_menu_jump_mode` INT NULL DEFAULT 0 COMMENT '跳转模式 - 0:普通页面, 1:tabBar页面, 2:webview',
    `sys_mini_menu_icon` varchar(255)  NULL DEFAULT NULL COMMENT '卡片图标',
    `sys_mini_menu_cover` varchar(255)  NULL DEFAULT NULL COMMENT '卡片封面/背景',
    `sys_mini_menu_badge` varchar(64)  NULL DEFAULT NULL COMMENT '角标文案',
    `sys_mini_menu_badge_type` varchar(64)  NULL DEFAULT NULL COMMENT '角标样式',
    `sys_mini_menu_perm` varchar(255)  NULL DEFAULT NULL COMMENT '权限标识',
    `sys_mini_menu_role` varchar(255)  NULL DEFAULT NULL COMMENT '所属角色编码',
    `sys_mini_menu_sort` INT NULL DEFAULT 1 COMMENT '排序优先级',
    `sys_mini_menu_keep_alive` INT NULL DEFAULT 0 COMMENT '是否缓存 - 0:否, 1:是',
    `sys_mini_menu_hidden` INT NULL DEFAULT 0 COMMENT '是否隐藏 - 0:显示, 1:隐藏',
    `sys_mini_menu_description` varchar(255)  NULL DEFAULT NULL COMMENT '卡片说明',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_mini_menu_id`),
    INDEX `sys_mini_menu_idx_mini_menu_sort` (`sys_mini_menu_sort`),
    INDEX `sys_mini_menu_idx_mini_menu_perm` (`sys_mini_menu_perm`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '小程序菜单卡片表 - 存储小程序首页卡片与权限配置';

CREATE TABLE IF NOT EXISTS `sys_feedback` (
    `sys_feedback_id` INT NOT NULL AUTO_INCREMENT COMMENT '反馈ID - 主键自增',
    `sys_feedback_type` varchar(255)  NULL DEFAULT NULL COMMENT '反馈类型 - 如BUG、SUGGESTION、OTHER',
    `sys_feedback_images` text  NULL COMMENT '反馈图片 - 多个图片地址逗号分隔',
    `sys_feedback_content` text  NULL COMMENT '反馈内容 - 用户提交的问题描述或建议',
    `sys_feedback_status` INT NULL DEFAULT 0 COMMENT '反馈状态 - 0:未处理, 1:已处理',
    `sys_feedback_deal_by` INT NULL DEFAULT NULL COMMENT '处理人ID - 关联系统用户',
    `sys_feedback_deal_name` varchar(255)  NULL DEFAULT NULL COMMENT '处理人名称',
    `sys_feedback_recover_content` text  NULL COMMENT '回复内容 - 管理员处理回复',
    `sys_feedback_recover_time` datetime NULL DEFAULT NULL COMMENT '回复时间 - 处理反馈的时间',
`sys_feedback_recover_images` text  NULL COMMENT '回复图片 - 管理员回复附图',
    `sys_feedback_user_agent` varchar(500)  NULL DEFAULT NULL COMMENT '客户端类型(UserAgent)',
    `sys_feedback_platform` varchar(50)  NULL DEFAULT NULL COMMENT '平台类型(预留)',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    `sys_feedback_priority` int NULL DEFAULT 1 COMMENT '优先级: 0-低 1-中 2-高 3-紧急',
    PRIMARY KEY (`sys_feedback_id`),
    INDEX `sys_feedback_idx_feedback_type` (`sys_feedback_type`),
    INDEX `sys_feedback_idx_feedback_status` (`sys_feedback_status`),
    INDEX `sys_feedback_idx_feedback_create_time` (`create_time`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '系统反馈表 - 存储帮助与反馈和异常上报信息';

CREATE TABLE IF NOT EXISTS `sys_sms_log` (
    `sys_sms_log_id` int NOT NULL AUTO_INCREMENT COMMENT '日志ID - 主键自增',
    `sys_sms_log_target` varchar(255)  NULL DEFAULT NULL COMMENT '接收人 - 手机号码',
    `sys_sms_log_template_id` varchar(255)  NULL DEFAULT NULL COMMENT '模板ID - 使用的模板编码',
    `sys_sms_log_param` varchar(255)  NULL DEFAULT NULL COMMENT '模板参数 - JSON格式的模板变量',
    `sys_sms_log_content` longtext  NULL COMMENT '发送内容 - 最终发送的短信内容',
    `sys_sms_cost` decimal(10, 2) NULL DEFAULT NULL COMMENT '耗时 - 发送耗时(毫秒)',
    `sys_sms_code` varchar(255)  NULL DEFAULT NULL COMMENT '返回码 - 短信平台返回的状态码',
    `sys_sms_message` text  NULL COMMENT '返回消息 - 短信平台返回的消息',
    `sys_sms_app_type` varchar(255)  NULL DEFAULT NULL COMMENT '短信厂家 - 使用的短信服务商',
    `sys_sms_app_id` varchar(255)  NULL DEFAULT NULL COMMENT '短信AppID',
    `sys_sms_app_sign` varchar(255)  NULL DEFAULT NULL COMMENT '短信签名',
    `sys_project_id` int NULL DEFAULT NULL COMMENT '项目ID - 关联sys_project表',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_sms_log_id`),
    INDEX `sys_sms_log_idx_target` (`sys_sms_log_target`),
    INDEX `sys_sms_log_idx_project_id` (`sys_project_id`),
    INDEX `sys_sms_log_idx_create_time` (`create_time`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '短信日志表 - 记录短信发送历史';

CREATE TABLE IF NOT EXISTS `sys_wechat_user` (
    `sys_wechat_user_id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID - 主键自增',
    `sys_wechat_open_id` varchar(255)  NULL DEFAULT NULL COMMENT '微信 openid - 微信登录的OpenID',
    `sys_wechat_union_id` varchar(255)  NULL DEFAULT NULL COMMENT '微信 unionid - 微信开放平台的UnionID',
    `sys_wechat_nickname` varchar(255)  NULL DEFAULT NULL COMMENT '昵称 - 微信用户昵称',
    `sys_wechat_avatar` varchar(4000)  NULL DEFAULT NULL COMMENT '头像 - 微信用户头像URL',
    `sys_user_id` INT NULL DEFAULT NULL COMMENT '绑定的系统用户ID - 关联用户表',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_wechat_user_id`),
    INDEX `sys_wechat_user_idx_user_id` (`sys_user_id`),
    INDEX `sys_wechat_user_idx_open_id` (`sys_wechat_open_id`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '微信用户表 - 存储通过微信体系接入的用户基础信息';

CREATE TABLE IF NOT EXISTS `sys_announcement` (
    `sys_announcement_id` INT NOT NULL AUTO_INCREMENT COMMENT '公告ID - 主键自增',
    `sys_announcement_title` varchar(200)  NOT NULL COMMENT '公告标题',
    `sys_announcement_content` text  NULL COMMENT '公告内容(HTML) - 支持富文本',
    `sys_announcement_level` varchar(20)  NULL DEFAULT 'info' COMMENT '级别 - info:信息 warning:警告 important:重要 emergency:紧急',
    `sys_announcement_position` varchar(20)  NULL DEFAULT 'default' COMMENT '展示位置 - default:Tabs下方 fixed-top:固定顶部',
    `sys_announcement_type` varchar(20)  NULL DEFAULT 'global' COMMENT '类型 - global:全局 role:指定角色',
    `sys_announcement_target_roles` varchar(1000)  NULL DEFAULT NULL COMMENT '目标角色ID列表(JSON数组) - type=role时生效',
    `sys_announcement_status` INT NULL DEFAULT 0 COMMENT '状态 - 0:草稿 1:已发布 2:已下架',
    `sys_announcement_sort` INT NULL DEFAULT 0 COMMENT '排序权重 - 越大越靠前',
    `sys_announcement_publish_time` datetime NULL DEFAULT NULL COMMENT '发布时间',
    `sys_announcement_expire_time` datetime NULL DEFAULT NULL COMMENT '过期时间 - 空=永不过期',
    `sys_announcement_target_url` varchar(500)  NULL DEFAULT NULL COMMENT '跳转链接 - 点击公告跳转',
    `sys_announcement_publisher_name` varchar(100)  NULL DEFAULT NULL COMMENT '发布人',
    `create_name` varchar(255)  NULL DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT NULL DEFAULT NULL COMMENT '创建人ID',
    `create_time` datetime NULL DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime NULL DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255)  NULL DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT NULL DEFAULT NULL COMMENT '更新人ID',
    PRIMARY KEY (`sys_announcement_id`),
    INDEX `sys_announcement_idx_announcement_status` (`sys_announcement_status`),
    INDEX `sys_announcement_idx_announcement_publish_time` (`sys_announcement_publish_time`)
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4  COMMENT = '系统公告表 - 存储系统公告和通知';

CREATE TABLE IF NOT EXISTS `sys_avatar_frame` (
    `sys_avatar_frame_id` INT NOT NULL AUTO_INCREMENT COMMENT '头像框ID',
    `sys_avatar_frame_name` varchar(100) NOT NULL COMMENT '头像框名称',
    `sys_avatar_frame_type` varchar(50) DEFAULT 'base' COMMENT '类型: base-基础 birthday-生日 event-活动',
    `sys_avatar_frame_image` varchar(500) DEFAULT NULL COMMENT '头像框图片URL',
    `sys_avatar_frame_color` varchar(200) DEFAULT NULL COMMENT '渐变背景色(css)',
    `sys_avatar_frame_desc` varchar(500) DEFAULT NULL COMMENT '描述',
    `sys_avatar_frame_acquire` varchar(50) DEFAULT 'default' COMMENT '获取途径: default-默认 birthday-生日 achievement-成就',
    `sys_avatar_frame_sort` INT DEFAULT 0 COMMENT '排序',
    `sys_avatar_frame_status` INT DEFAULT 1 COMMENT '状态: 0-禁用 1-启用',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` INT DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` INT DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_avatar_frame_id`),
    KEY `sys_avatar_frame_idx_type` (`sys_avatar_frame_type`),
    KEY `sys_avatar_frame_idx_status` (`sys_avatar_frame_status`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='头像框定义表';

-- ============================================================
-- V6.2 壁纸：目录 / 用户设置 / 上传记录
--
-- 三张表的分工：
--   sys_wallpaper              → 服务端下发的内置壁纸（管理员维护）
--   sys_user_wallpaper         → 每人当前佩戴的那一张（唯一键 userId，upsert）
--   sys_user_wallpaper_upload  → 用户上传过的图片记录（文件本体在文件存储）
--
-- 文件本体不入库：上传复用 /v2/file/upload（bucket=wallpaper），
-- 这里只存回显地址，避免把二进制塞进业务库。
-- ============================================================

CREATE TABLE IF NOT EXISTS `sys_wallpaper` (
    `sys_wallpaper_id` INT NOT NULL AUTO_INCREMENT COMMENT '壁纸ID',
    `sys_wallpaper_code` varchar(64) NOT NULL COMMENT '壁纸编码（唯一）',
    `sys_wallpaper_name` varchar(64) NOT NULL COMMENT '壁纸名称',
    `sys_wallpaper_group` varchar(32) DEFAULT NULL COMMENT '分组标题',
    `sys_wallpaper_kind` varchar(16) DEFAULT 'css' COMMENT '类型: css-渐变/图案 image-位图',
    `sys_wallpaper_css` text COMMENT 'CSS 背景值（kind=css）',
    `sys_wallpaper_css_dark` text COMMENT '暗色 CSS 背景值（缺省沿用亮色）',
    `sys_wallpaper_url` varchar(512) DEFAULT NULL COMMENT '位图地址（kind=image）',
    `sys_wallpaper_tile` varchar(16) DEFAULT 'none' COMMENT '推荐平铺: none/cover/contain/repeat/repeat-x/repeat-y',
    `sys_wallpaper_opacity` decimal(4,2) DEFAULT 1.00 COMMENT '推荐不透明度 0~1',
    `sys_wallpaper_blur` int DEFAULT 0 COMMENT '推荐模糊半径 0~24',
    `sys_wallpaper_dim` decimal(4,2) DEFAULT 0.00 COMMENT '推荐压暗 0~0.8',
    `sys_wallpaper_sort` int DEFAULT 0 COMMENT '排序',
    `sys_wallpaper_status` int DEFAULT 1 COMMENT '状态: 0-禁用 1-启用',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_wallpaper_id`),
    UNIQUE KEY `uk_sys_wallpaper_code` (`sys_wallpaper_code`),
    KEY `idx_sys_wallpaper_status` (`sys_wallpaper_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='壁纸目录表';

CREATE TABLE IF NOT EXISTS `sys_user_wallpaper` (
    `sys_user_wallpaper_id` INT NOT NULL AUTO_INCREMENT COMMENT '用户壁纸ID',
    `sys_user_id` int NOT NULL COMMENT '用户ID',
    `source` varchar(16) NOT NULL DEFAULT 'default' COMMENT '来源: default-不铺图 builtin-内置 upload-自己上传',
    `preset_id` int DEFAULT NULL COMMENT '内置壁纸ID（source=builtin）',
    `url` varchar(512) DEFAULT NULL COMMENT '位图地址（source=upload）',
    `tile` varchar(16) DEFAULT 'none' COMMENT '平铺方式',
    `opacity` decimal(4,2) DEFAULT 1.00 COMMENT '不透明度 0~1',
    `blur` int DEFAULT 0 COMMENT '模糊半径 0~24',
    `dim` decimal(4,2) DEFAULT 0.00 COMMENT '压暗 0~0.8',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_user_wallpaper_id`),
    UNIQUE KEY `uk_sys_user_wallpaper_user` (`sys_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户壁纸设置表';

CREATE TABLE IF NOT EXISTS `sys_user_wallpaper_upload` (
    `sys_user_wallpaper_upload_id` INT NOT NULL AUTO_INCREMENT COMMENT '上传记录ID',
    `sys_user_id` int NOT NULL COMMENT '用户ID',
    `url` varchar(512) NOT NULL COMMENT '图片地址',
    `name` varchar(64) DEFAULT NULL COMMENT '展示名',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_user_wallpaper_upload_id`),
    KEY `idx_sys_user_wallpaper_upload_user` (`sys_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户上传壁纸记录表';

-- ============================================================
-- V6.3 饰品：目录 / 佩戴记录
--
-- 与头像框同一套思路：目录由服务端下发，用户只存「当前佩戴」。
-- 每个槽位（avatar / nameplate）每人最多一件：佩戴即 upsert，取下即删行。
-- 素材优先用字符（★ / ❀）或 CSS，避免为了几个小件再拉一套图片资源。
-- ============================================================

CREATE TABLE IF NOT EXISTS `sys_ornament` (
    `sys_ornament_id` INT NOT NULL AUTO_INCREMENT COMMENT '饰品ID',
    `sys_ornament_code` varchar(64) NOT NULL COMMENT '饰品编码（唯一）',
    `sys_ornament_name` varchar(64) NOT NULL COMMENT '饰品名称',
    `sys_ornament_slot` varchar(32) NOT NULL COMMENT '槽位: avatar-头像挂件 nameplate-昵称牌',
    `sys_ornament_kind` varchar(16) NOT NULL DEFAULT 'glyph' COMMENT '类型: glyph-字符 css-样式',
    `sys_ornament_glyph` varchar(16) DEFAULT NULL COMMENT '字符（kind=glyph）',
    `sys_ornament_image` varchar(512) DEFAULT NULL COMMENT '位图地址（可选，优先于字符）',
    `sys_ornament_css` varchar(512) DEFAULT NULL COMMENT 'CSS 背景（nameplate）',
    `sys_ornament_color` varchar(64) DEFAULT NULL COMMENT '前景色（字符色 / 昵称文字色）',
    `sys_ornament_acquire` varchar(16) NOT NULL DEFAULT 'default' COMMENT '获取方式: default-人人可戴 limited-需领取',
    `sys_ornament_effect` varchar(16) DEFAULT 'none' COMMENT '动效: none/pulse/spin/glow',
    `sys_ornament_expire` datetime DEFAULT NULL COMMENT '目录级过期时间；到点后不再允许新佩戴',
    `sys_ornament_sort` int DEFAULT 0 COMMENT '排序',
    `sys_ornament_status` int DEFAULT 1 COMMENT '状态: 0-禁用 1-启用',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_ornament_id`),
    UNIQUE KEY `uk_sys_ornament_code` (`sys_ornament_code`),
    KEY `idx_sys_ornament_slot` (`sys_ornament_slot`),
    KEY `idx_sys_ornament_status` (`sys_ornament_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='饰品目录表';

CREATE TABLE IF NOT EXISTS `sys_user_ornament` (
    `sys_user_ornament_id` INT NOT NULL AUTO_INCREMENT COMMENT '佩戴记录ID',
    `sys_user_id` int NOT NULL COMMENT '用户ID',
    `sys_ornament_slot` varchar(32) NOT NULL COMMENT '槽位: avatar / nameplate',
    `sys_ornament_id` int NOT NULL COMMENT '饰品ID',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_user_ornament_id`),
    UNIQUE KEY `uk_sys_user_ornament_slot` (`sys_user_id`, `sys_ornament_slot`),
    KEY `idx_sys_user_ornament_ornament` (`sys_ornament_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户饰品佩戴表';

CREATE TABLE IF NOT EXISTS `sys_user_ornament_grant` (
    `sys_user_ornament_grant_id` INT NOT NULL AUTO_INCREMENT COMMENT '领取记录ID',
    `sys_user_id` int NOT NULL COMMENT '用户ID',
    `sys_ornament_id` int NOT NULL COMMENT '饰品ID',
    `expire_at` datetime DEFAULT NULL COMMENT '领取后的过期时间；为空表示永久',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_user_ornament_grant_id`),
    UNIQUE KEY `uk_sys_user_ornament_grant` (`sys_user_id`, `sys_ornament_id`),
    KEY `idx_sys_user_ornament_grant_expire` (`expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户饰品领取记录表';

-- >>>>>>> merged from V1.2.1__ornament_dynamic_pendants.sql <<<<<<<

-- =====================================================
-- V1.2.1 饰品字典增量：6 款 APNG 动效头像挂件
--
-- 背景：V1.2 的 sys_ornament 种子只含字符挂件与昵称牌；
--       本批为生成器新产的 APNG 动效挂件（蝶影/音弦/炽焰/星核/四叶/灵珠），
--       独立成增量脚本，避免改动存量 initdata。
-- 素材：public/assets/ornaments/orn-*.apng（96×96、8 帧、索引色，实心无孔；
--       由 vue-support apps/vue-support-monitor-starter 的
--       scripts/build-avatar-frames.mjs 生成，与头像框同一生成器）。
-- 幂等：WHERE NOT EXISTS，与 V1.2 / 租户库初始化重复执行均安全。
-- 口径：acquire=default 人人可戴；effect=none（APNG 自带动效，
--       前端不再叠加 CSS 动效，reduced-motion 下浏览器自动停帧）。
-- =====================================================

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-butterfly', '蝶影', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-butterfly.apng', NULL, '#f9a8d4', 'default', 'none', NULL, 70, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-butterfly');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-note', '音弦', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-note.apng', NULL, '#38bdf8', 'default', 'none', NULL, 80, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-note');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-flame', '炽焰', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-flame.apng', NULL, '#fb923c', 'default', 'none', NULL, 90, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-flame');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-starburst', '星核', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-star.apng', NULL, '#facc15', 'default', 'none', NULL, 100, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-starburst');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-clover', '四叶', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-clover.apng', NULL, '#4ade80', 'default', 'none', NULL, 105, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-clover');

INSERT IGNORE INTO `sys_ornament` (`sys_ornament_code`, `sys_ornament_name`, `sys_ornament_slot`, `sys_ornament_kind`, `sys_ornament_glyph`, `sys_ornament_image`, `sys_ornament_css`, `sys_ornament_color`, `sys_ornament_acquire`, `sys_ornament_effect`, `sys_ornament_expire`, `sys_ornament_sort`, `sys_ornament_status`)
SELECT 'avatar-orb', '灵珠', 'avatar', 'glyph', NULL, '/assets/ornaments/orn-orb.apng', NULL, '#a78bfa', 'default', 'none', NULL, 110, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_ornament` WHERE `sys_ornament_code` = 'avatar-orb');
-- >>>>>>> merged from V1.2.2__ornament_anchor_outfit.sql <<<<<<<

-- =====================================================
-- V1.2.2 饰品第三轮增量：锚点列 + 搭配方案云保存表
--
-- 背景：
--   1) sys_ornament 增加 sys_ornament_anchor 列：头像挂件锚点
--      （top-right/top-left/bottom-right/bottom-left，空 = 前端默认右上）；
--   2) 新增 sys_user_avatar_outfit 表：「我的搭配」云保存
--      （一套方案 = 头像框 + 饰品编码集合，随登录态跨设备漫游）。
-- 幂等：MySQL 不支持 ALTER TABLE ADD COLUMN IF NOT EXISTS，
--       改用 information_schema 行计数 + PREPARE/EXECUTE 动态添加
--       （与 tenant-starter 同口径）；建表用 CREATE TABLE IF NOT EXISTS。
-- 口径：上架时间直接读 sys_ornament.create_time，本脚本不新增时间列。
-- =====================================================

-- ---------------------------------------------------------------------
-- 1. sys_ornament.sys_ornament_anchor 头像挂件锚点
-- ---------------------------------------------------------------------
SET @col_count = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_ornament' AND COLUMN_NAME = 'sys_ornament_anchor');
SET @add_anchor = CASE WHEN @col_count = 0 THEN 'ALTER TABLE `sys_ornament` ADD COLUMN `sys_ornament_anchor` VARCHAR(16) DEFAULT NULL COMMENT ''头像挂件锚点: top-right/top-left/bottom-right/bottom-left（空 = 前端默认右上）''' ELSE 'SELECT 1' END;
PREPARE stmt_anchor FROM @add_anchor;
EXECUTE stmt_anchor;
DEALLOCATE PREPARE stmt_anchor;

-- ---------------------------------------------------------------------
-- 2. sys_user_avatar_outfit 用户头像搭配方案表
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user_avatar_outfit` (
    `sys_user_avatar_outfit_id` INT NOT NULL AUTO_INCREMENT COMMENT '搭配方案ID',
    `sys_user_id` int NOT NULL COMMENT '用户ID',
    `outfit_name` varchar(64) NOT NULL COMMENT '方案名称',
    `frame_id` int DEFAULT 0 COMMENT '头像框字典ID；0=不佩戴',
    `ornament_codes` varchar(512) DEFAULT NULL COMMENT '饰品编码集合（逗号分隔，按佩戴顺序）',
    `create_name` varchar(255) DEFAULT NULL COMMENT '创建人姓名',
    `create_by` int DEFAULT NULL COMMENT '创建人',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `update_name` varchar(255) DEFAULT NULL COMMENT '更新人姓名',
    `update_by` int DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (`sys_user_avatar_outfit_id`),
    KEY `idx_sys_user_avatar_outfit_user` (`sys_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户头像搭配方案表';

-- =====================================================================
-- 以下并入原 V1.4__add_api_common_system_menu_columns.sql（sys_menu 动态显示列）
-- 菜单表由 common-system 管理；INIT 建表，本段补齐存量表缺失列。
-- MySQL 的 IF NOT EXISTS 由 MysqlScriptConverter 展开为元数据守卫动态 SQL。
-- =====================================================================
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_remind` INT NULL DEFAULT 0 COMMENT '是否脱离菜单控制 - 0:作为菜单处理, 1:只注册路由不作菜单';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_position` varchar(20) NOT NULL DEFAULT 'standard' COMMENT '菜单位置 - standard:标准(侧边栏) top:顶部(顶栏按钮, 强制 remind=1)';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_type` varchar(20) NOT NULL DEFAULT 'ALWAYS' COMMENT '动态显示条件类型: ALWAYS/CLASS/SPEL/SWITCH/PROPERTY/ENDPOINT';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_value` varchar(500) NULL DEFAULT NULL COMMENT '条件值: 类全名/SpEL表达式/配置键/Actuator端点标识';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_switch` INT NULL DEFAULT 1 COMMENT '开关型条件放行值: 0否 1是';
ALTER TABLE `sys_menu` ADD COLUMN IF NOT EXISTS `sys_menu_show_key` varchar(255) NULL DEFAULT NULL COMMENT '开关型条件联动的功能键(sys_firewall_config type=FEATURE 的 biz_key)';
