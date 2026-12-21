-- =====================================================================
-- Meta2D IoT 组态：画布工程 / 图元绑定 / 数据源台账
--
-- 可移植子集口径（2026-12-17 定版）：
--   * 建表只用 CREATE TABLE IF NOT EXISTS，不带 ENGINE / CHARSET / 反引号
--   * 索引一律独立 CREATE INDEX IF NOT EXISTS
--   * 唯一约束用标准 CONSTRAINT uk_x UNIQUE (...)，不用 MySQL 内联 KEY
--   * 补列写 ADD COLUMN IF NOT EXISTS
-- 该子集在 MySQL 8 / MariaDB / H2 / PostgreSQL 上均可执行（MySQL 8 的幂等子句
-- 由 DefaultScriptConverter 剥离，重复列/索引报错由语句级 continueOnError 吞掉）。
-- =====================================================================

CREATE TABLE IF NOT EXISTS meta2d_project
(
    meta2d_project_id             VARCHAR(64)  NOT NULL,
    meta2d_project_name           VARCHAR(255) NOT NULL,
    meta2d_project_category       VARCHAR(64),
    meta2d_project_remark         VARCHAR(512),
    meta2d_project_datasource_type VARCHAR(32),
    meta2d_project_datasource_id  VARCHAR(64),
    meta2d_project_data           LONGTEXT,
    meta2d_project_width          INT,
    meta2d_project_height         INT,
    meta2d_project_pen_count      INT,
    meta2d_project_status         INT          DEFAULT 0,
    meta2d_project_published_data LONGTEXT,
    meta2d_project_publish_version INT         DEFAULT 0,
    create_name                   VARCHAR(64),
    create_by                     INT,
    create_time                   DATETIME,
    update_name                   VARCHAR(64),
    update_by                     INT,
    update_time                   DATETIME,
    CONSTRAINT pk_meta2d_project PRIMARY KEY (meta2d_project_id)
);

CREATE INDEX IF NOT EXISTS idx_meta2d_project_datasource ON meta2d_project (meta2d_project_datasource_id);
CREATE INDEX IF NOT EXISTS idx_meta2d_project_status ON meta2d_project (meta2d_project_status);

CREATE TABLE IF NOT EXISTS meta2d_binding
(
    meta2d_binding_id        VARCHAR(64) NOT NULL,
    meta2d_binding_project_id VARCHAR(64) NOT NULL,
    meta2d_binding_pen_id    VARCHAR(64) NOT NULL,
    meta2d_binding_pen_name  VARCHAR(255),
    meta2d_binding_mode      VARCHAR(16) NOT NULL,
    meta2d_binding_key       VARCHAR(128) NOT NULL,
    meta2d_binding_property  VARCHAR(32),
    meta2d_binding_unit      VARCHAR(32),
    meta2d_binding_mapping   VARCHAR(512),
    meta2d_binding_rpc_method VARCHAR(128),
    meta2d_binding_payload   VARCHAR(2048),
    meta2d_binding_sort      INT DEFAULT 0,
    create_name              VARCHAR(64),
    create_by                INT,
    create_time              DATETIME,
    update_name              VARCHAR(64),
    update_by                INT,
    update_time              DATETIME,
    CONSTRAINT pk_meta2d_binding PRIMARY KEY (meta2d_binding_id)
);

CREATE INDEX IF NOT EXISTS idx_meta2d_binding_project ON meta2d_binding (meta2d_binding_project_id);
CREATE INDEX IF NOT EXISTS idx_meta2d_binding_pen ON meta2d_binding (meta2d_binding_project_id, meta2d_binding_pen_id);

CREATE TABLE IF NOT EXISTS meta2d_datasource
(
    meta2d_datasource_id        VARCHAR(64)  NOT NULL,
    meta2d_datasource_name      VARCHAR(255) NOT NULL,
    meta2d_datasource_type      VARCHAR(32)  NOT NULL,
    meta2d_datasource_base_url  VARCHAR(512),
    meta2d_datasource_device_id VARCHAR(128),
    meta2d_datasource_token     VARCHAR(1024),
    meta2d_datasource_remark    VARCHAR(512),
    meta2d_datasource_status    INT DEFAULT 1,
    create_name                 VARCHAR(64),
    create_by                   INT,
    create_time                 DATETIME,
    update_name                 VARCHAR(64),
    update_by                   INT,
    update_time                 DATETIME,
    CONSTRAINT pk_meta2d_datasource PRIMARY KEY (meta2d_datasource_id)
);

CREATE INDEX IF NOT EXISTS idx_meta2d_datasource_type ON meta2d_datasource (meta2d_datasource_type);
