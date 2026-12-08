-- 阶段三：独立保存检查项、执行和复核结果，不复用BPMN审批status。
-- 显式升级：需先应用告警处置记录迁移，本文件不回填历史工单为“已完成”。
CREATE TABLE IF NOT EXISTS `ops_inspection_execution` (
  `order_id` bigint NOT NULL COMMENT '原巡检工单ID',
  `garage_id` bigint NOT NULL,
  `resolution_id` bigint DEFAULT NULL,
  `alarm_id` bigint DEFAULT NULL,
  `inspection_items` mediumtext NOT NULL COMMENT '验证项、判断标准和知识引用JSON',
  `execution_status` varchar(24) NOT NULL DEFAULT 'NOT_STARTED',
  `verification_status` varchar(24) NOT NULL DEFAULT 'PENDING',
  `execution_results` mediumtext DEFAULT NULL,
  `executor_user_id` bigint DEFAULT NULL,
  `verified_by` bigint DEFAULT NULL,
  `verification_content` varchar(1000) DEFAULT NULL,
  `version` int NOT NULL DEFAULT 0,
  `started_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `verified_at` datetime DEFAULT NULL,
  PRIMARY KEY (`order_id`),
  UNIQUE KEY `uk_inspection_execution_resolution` (`resolution_id`),
  KEY `idx_inspection_execution_alarm` (`alarm_id`),
  KEY `idx_inspection_execution_scope` (`garage_id`,`execution_status`,`verification_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='巡检执行及复核扩展';

INSERT IGNORE INTO `sys_menu` VALUES
(3370,'巡检执行',3320,20,'','','','',1,0,'F','0','0','business:inspectionOrder:execute','#','admin',NOW(),'',NULL,'开始巡检及提交现场证据'),
(3371,'巡检人工复核',3320,21,'','','','',1,0,'F','0','0','business:inspectionOrder:verify','#','admin',NOW(),'',NULL,'独立人工复核巡检检查结果');
INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES (1,3370),(1,3371);
