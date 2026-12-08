-- P0-2 自动建单与确定性派单规则。
-- 依赖先执行：运营事件与闭环时间线.sql。
CREATE TABLE IF NOT EXISTS `ops_incident_dispatch_rule` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `rule_code` varchar(40) NOT NULL,
  `garage_id` bigint(20) NOT NULL,
  `incident_type` varchar(32) NOT NULL,
  `level` varchar(8) NOT NULL DEFAULT '*' COMMENT '*/WARN/MAJOR/CRITICAL',
  `assignee_id` bigint(20) NOT NULL,
  `priority` int(11) NOT NULL DEFAULT 100,
  `enabled` tinyint(1) NOT NULL DEFAULT 1,
  `create_by` varchar(64) DEFAULT '',
  `create_time` datetime NOT NULL,
  `update_by` varchar(64) DEFAULT '',
  `update_time` datetime DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dispatch_rule_code` (`rule_code`),
  UNIQUE KEY `uk_dispatch_scope` (`garage_id`,`incident_type`,`level`),
  KEY `idx_dispatch_match` (`garage_id`,`incident_type`,`enabled`,`level`,`priority`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运营事件自动派单规则';

INSERT IGNORE INTO `sys_menu` VALUES
(3337,'派单规则维护',3330,7,'','','','',1,0,'F','0','0','business:incident:dispatchRule','#','admin',NOW(),'',NULL,'维护确定性自动派单规则');
INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES (1,3337);
