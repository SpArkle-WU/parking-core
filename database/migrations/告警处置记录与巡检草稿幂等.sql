-- P0 告警处置记录持久化：保存告警事实快照、诊断结果、知识引用和人工确认后的巡检工单关联。
CREATE TABLE IF NOT EXISTS `ops_alarm_resolution` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '处置记录ID',
  `alarm_id` bigint(20) NOT NULL COMMENT '告警事件ID',
  `garage_id` bigint(20) NOT NULL COMMENT '车库ID',
  `device_id` bigint(20) DEFAULT NULL COMMENT '关联设备ID',
  `operator_user_id` bigint(20) NOT NULL COMMENT '发起处置的用户ID',
  `alarm_snapshot` mediumtext NOT NULL COMMENT '处置时的告警事实JSON快照',
  `diagnosis_content` mediumtext NOT NULL COMMENT '设备诊断结果',
  `knowledge_references` mediumtext NOT NULL COMMENT '知识检索结果及引用',
  `status` varchar(24) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/ORDER_CREATED',
  `inspection_order_id` bigint(20) DEFAULT NULL COMMENT '人工确认后创建的巡检工单ID',
  `confirmed_by` bigint(20) DEFAULT NULL COMMENT '确认用户ID',
  `confirmed_time` datetime DEFAULT NULL COMMENT '人工确认时间',
  `create_by` varchar(64) DEFAULT '',
  `create_time` datetime NOT NULL,
  `update_by` varchar(64) DEFAULT '',
  `update_time` datetime DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_alarm_resolution_alarm` (`alarm_id`,`create_time`),
  KEY `idx_alarm_resolution_garage` (`garage_id`,`status`,`create_time`),
  UNIQUE KEY `uk_alarm_resolution_order` (`inspection_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='告警智能处置记录';

-- 智慧运营中心的处置记录查询与 Agent 写入权限。
INSERT IGNORE INTO `sys_menu` VALUES
(3321,'处置记录查询',3320,1,'','','','',1,0,'F','0','0','business:alarmResolution:list','#','admin',NOW(),'',NULL,'查询告警智能处置记录'),
(3322,'处置记录详情',3320,2,'','','','',1,0,'F','0','0','business:alarmResolution:query','#','admin',NOW(),'',NULL,'查看诊断与知识引用'),
(3323,'生成处置记录',3320,3,'','','','',1,0,'F','0','0','business:sensorData:alarm','#','admin',NOW(),'',NULL,'Agent保存告警处置证据'),
(3324,'关联巡检工单',3320,4,'','','','',1,0,'F','0','0','business:sensorData:alarm','#','admin',NOW(),'',NULL,'人工确认后关联巡检工单');

INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES
(1,3321),(1,3322),(1,3323),(1,3324);
