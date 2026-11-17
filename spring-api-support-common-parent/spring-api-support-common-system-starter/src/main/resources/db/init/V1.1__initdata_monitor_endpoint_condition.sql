-- ---------------------------------------------------------------------
-- V1.1__initdata_monitor_endpoint_condition.sql
--
-- 监控大盘（sys_menu_id = 103，system/monitor/server/index）改为
-- 「Actuator 端点已装配才显示」：
--   sys_menu_show_type  = ENDPOINT
--   sys_menu_show_value = health（Spring Boot Actuator 的 HealthEndpoint Bean）
--
-- 宿主未引入 actuator 依赖（或 health 端点被显式关闭）时，该菜单从用户
-- 菜单树里隐藏；判定逻辑见本模块 MenuVisibilityEvaluator#visibleByEndpoint
-- （按端点 Bean 名探测并缓存）。
-- Redis监控 / 缓存监控 / 策略任务不依赖 actuator，保持 ALWAYS。
--
-- 放置说明：菜单域（SysMenuController/Service/MenuVisibilityEvaluator）
-- 在 common-system-starter，且本模块在 monitor/system 等宿主的 classpath 上，
-- 迁移放在这里才能被所有宿主的迁移器扫到。
-- ---------------------------------------------------------------------

UPDATE sys_menu
SET sys_menu_show_type  = 'ENDPOINT',
    sys_menu_show_value = 'health'
WHERE sys_menu_id = 103;

-- 列注释补齐新条件类型 ENDPOINT（纯文档对齐：旧库该列已存在，
-- 靠这两条把注释刷新到与代码一致）。
ALTER TABLE sys_menu
    MODIFY COLUMN sys_menu_show_type varchar(20) NOT NULL DEFAULT 'ALWAYS'
        COMMENT '动态显示条件类型: ALWAYS/CLASS/SPEL/SWITCH/PROPERTY/ENDPOINT';

ALTER TABLE sys_menu
    MODIFY COLUMN sys_menu_show_value varchar(500) NULL DEFAULT NULL
        COMMENT '条件值: 类全名/SpEL表达式/配置键/Actuator端点标识';
