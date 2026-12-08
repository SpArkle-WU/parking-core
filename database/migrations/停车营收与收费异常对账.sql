-- P2 停车营收与收费异常对账。
-- 仅创建异常事实与菜单；不会退款、免单、改价或自动修改计费规则。
CREATE TABLE IF NOT EXISTS `ops_reconciliation_case` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `garage_id` bigint(20) NOT NULL,
  `order_id` bigint(20) NOT NULL,
  `order_no` varchar(32) NOT NULL,
  `anomaly_type` varchar(32) NOT NULL COMMENT 'EXIT_UNSETTLED/EXPECTED_AMOUNT_MISMATCH/PAID_AMOUNT_MISMATCH',
  `expected_amount` decimal(12,2) DEFAULT NULL,
  `actual_amount` decimal(12,2) DEFAULT NULL,
  `difference_amount` decimal(12,2) DEFAULT NULL,
  `evidence_json` mediumtext,
  `status` varchar(24) NOT NULL DEFAULT 'OPEN' COMMENT 'OPEN/INCIDENT_CREATED/RESOLVED/IGNORED',
  `incident_id` bigint(20) DEFAULT NULL,
  `reviewed_by` bigint(20) DEFAULT NULL,
  `reviewed_at` datetime(3) DEFAULT NULL,
  `review_note` varchar(500) DEFAULT NULL,
  `create_by` varchar(64) DEFAULT '',
  `create_time` datetime(3) NOT NULL,
  `update_by` varchar(64) DEFAULT '',
  `update_time` datetime(3) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_reconciliation_order_type` (`order_id`,`anomaly_type`),
  KEY `idx_reconciliation_garage_status` (`garage_id`,`status`,`create_time`),
  KEY `idx_reconciliation_incident` (`incident_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='停车收费异常对账记录';

INSERT IGNORE INTO `sys_menu` VALUES
(3340,'营收运营',3000,14,'revenue','business/revenue/index','','',1,0,'C','0','0','business:revenue:list','money','admin',NOW(),'',NULL,'停车营收、趋势预测与收费异常对账'),
(3341,'营收查询',3340,1,'','','','',1,0,'F','0','0','business:revenue:query','#','admin',NOW(),'',NULL,'查询授权车库营收'),
(3342,'收费对账',3340,2,'','','','',1,0,'F','0','0','business:revenue:reconcile','#','admin',NOW(),'',NULL,'执行确定性收费异常对账'),
(3343,'异常建单',3340,3,'','','','',1,0,'F','0','0','business:revenue:createIncident','#','admin',NOW(),'',NULL,'将收费异常转为运营事件');

INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES
(1,3340),(1,3341),(1,3342),(1,3343);
