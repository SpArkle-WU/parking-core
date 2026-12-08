-- P0-1 运营事件与不可变时间线。
-- 这是存量数据库升级脚本；先在隔离数据库验证，未获授权前不要应用到业务库。
CREATE TABLE IF NOT EXISTS `ops_incident` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '运营事件ID',
  `incident_no` varchar(32) NOT NULL COMMENT '事件编号',
  `garage_id` bigint(20) NOT NULL COMMENT '车库ID',
  `incident_type` varchar(32) NOT NULL COMMENT '事件类型',
  `level` varchar(8) NOT NULL COMMENT 'INFO/WARN/MAJOR/CRITICAL',
  `status` varchar(24) NOT NULL COMMENT 'OPEN/ASSIGNED/IN_PROGRESS/WAITING_VERIFY/RESOLVED/CLOSED/CANCELLED',
  `title` varchar(200) NOT NULL,
  `description` varchar(1000) DEFAULT NULL,
  `source_type` varchar(24) NOT NULL,
  `source_id` bigint(20) NOT NULL,
  `rule_code` varchar(40) NOT NULL DEFAULT '',
  `device_id` bigint(20) DEFAULT NULL,
  `sensor_id` bigint(20) DEFAULT NULL,
  `spot_id` bigint(20) DEFAULT NULL,
  `order_id` bigint(20) DEFAULT NULL,
  `assignee_id` bigint(20) DEFAULT NULL,
  `assignee_name` varchar(64) DEFAULT NULL,
  `response_due_at` datetime(3) DEFAULT NULL,
  `resolve_due_at` datetime(3) DEFAULT NULL,
  `responded_at` datetime(3) DEFAULT NULL,
  `resolved_at` datetime(3) DEFAULT NULL,
  `closed_at` datetime(3) DEFAULT NULL,
  `sla_status` varchar(16) NOT NULL DEFAULT 'NORMAL',
  `version` int(11) NOT NULL DEFAULT 0,
  `create_by` varchar(64) DEFAULT '',
  `create_time` datetime(3) NOT NULL,
  `update_by` varchar(64) DEFAULT '',
  `update_time` datetime(3) DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incident_no` (`incident_no`),
  UNIQUE KEY `uk_incident_source` (`source_type`,`source_id`,`rule_code`),
  KEY `idx_incident_garage_state` (`garage_id`,`status`,`level`,`create_time`),
  KEY `idx_incident_assignee` (`assignee_id`,`status`,`response_due_at`),
  KEY `idx_incident_resolve_due` (`status`,`resolve_due_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='停车运营事件';

CREATE TABLE IF NOT EXISTS `ops_incident_event` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `incident_id` bigint(20) NOT NULL,
  `garage_id` bigint(20) NOT NULL,
  `event_type` varchar(32) NOT NULL,
  `from_status` varchar(24) DEFAULT NULL,
  `to_status` varchar(24) DEFAULT NULL,
  `actor_type` varchar(16) NOT NULL COMMENT 'USER/SYSTEM/AGENT',
  `actor_id` bigint(20) DEFAULT NULL,
  `actor_name` varchar(64) DEFAULT NULL,
  `content` varchar(1000) NOT NULL,
  `payload_json` mediumtext,
  `request_id` varchar(64) NOT NULL,
  `occurred_at` datetime(3) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_incident_request` (`incident_id`,`request_id`),
  KEY `idx_incident_timeline` (`incident_id`,`occurred_at`,`id`),
  KEY `idx_incident_event_garage` (`garage_id`,`occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运营事件不可变时间线';

CREATE TABLE IF NOT EXISTS `ops_incident_relation` (
  `incident_id` bigint(20) NOT NULL,
  `object_type` varchar(24) NOT NULL,
  `object_id` bigint(20) NOT NULL,
  `relation_type` varchar(24) NOT NULL COMMENT 'ROOT_CAUSE/SYMPTOM/IMPACT/WORK_ORDER',
  `create_time` datetime(3) NOT NULL,
  PRIMARY KEY (`incident_id`,`object_type`,`object_id`,`relation_type`),
  KEY `idx_incident_relation_object` (`object_type`,`object_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='运营事件关联对象';

INSERT IGNORE INTO `sys_menu` VALUES
(3330,'运营事件中心',3000,12,'incident','business/incident/index','','',1,0,'C','0','0','business:incident:list','guide','admin',NOW(),'',NULL,'运营事件与闭环时间线'),
(3331,'事件查询',3330,1,'','','','',1,0,'F','0','0','business:incident:query','#','admin',NOW(),'',NULL,'查询运营事件详情'),
(3332,'事件创建',3330,2,'','','','',1,0,'F','0','0','business:incident:add','#','admin',NOW(),'',NULL,'从已授权业务事实创建运营事件'),
(3333,'事件派单',3330,3,'','','','',1,0,'F','0','0','business:incident:assign','#','admin',NOW(),'',NULL,'分派或转派运营事件'),
(3334,'事件处理',3330,4,'','','','',1,0,'F','0','0','business:incident:handle','#','admin',NOW(),'',NULL,'接单、处理并提交复核'),
(3335,'事件复核',3330,5,'','','','',1,0,'F','0','0','business:incident:verify','#','admin',NOW(),'',NULL,'复核处理结果'),
(3336,'事件关闭',3330,6,'','','','',1,0,'F','0','0','business:incident:close','#','admin',NOW(),'',NULL,'关闭或取消运营事件');

INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES
(1,3330),(1,3331),(1,3332),(1,3333),(1,3334),(1,3335),(1,3336);
