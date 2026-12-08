-- P0-3 运营事件 SLA 策略与超时升级。
-- 存量数据库升级脚本；先在隔离数据库验证，禁止跳过 P0-1/P0-2 迁移。
CREATE TABLE IF NOT EXISTS `ops_sla_policy` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `policy_code` varchar(40) NOT NULL COMMENT '策略编码',
  `garage_scope_id` bigint(20) NOT NULL DEFAULT 0 COMMENT '0为全局，正数为指定车库',
  `incident_type` varchar(32) NOT NULL,
  `level` varchar(8) NOT NULL COMMENT 'WARN/MAJOR/CRITICAL/*',
  `response_minutes` int(11) NOT NULL,
  `resolve_minutes` int(11) NOT NULL,
  `escalation_plan_json` varchar(1000) DEFAULT NULL,
  `auto_reassign` tinyint(1) NOT NULL DEFAULT 0,
  `enabled` tinyint(1) NOT NULL DEFAULT 1,
  `version` int(11) NOT NULL DEFAULT 1,
  `create_by` varchar(64) DEFAULT '',
  `create_time` datetime(3) NOT NULL,
  `update_by` varchar(64) DEFAULT '',
  `update_time` datetime(3) DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sla_policy_code` (`policy_code`),
  UNIQUE KEY `uk_sla_policy_scope` (`garage_scope_id`,`incident_type`,`level`),
  KEY `idx_sla_policy_match` (`enabled`,`incident_type`,`level`,`garage_scope_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运营事件SLA策略';

INSERT IGNORE INTO `sys_menu` VALUES
(3338,'SLA策略',3330,8,'','','','',1,0,'F','0','0','business:incident:slaPolicy','#','admin',NOW(),'',NULL,'维护运营事件首响与解决时限');

INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES (1,3338);
