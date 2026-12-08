-- 运营日报历史：保存确定性统计事实与 Agent 生成正文，支持按车库和日期幂等更新。
CREATE TABLE IF NOT EXISTS `ops_daily_report` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '日报主键',
  `garage_id` bigint(20) NOT NULL COMMENT '车库ID',
  `statistic_date` date NOT NULL COMMENT '统计日期',
  `garage_name` varchar(128) DEFAULT NULL COMMENT '车库名称快照',
  `facts_json` mediumtext NOT NULL COMMENT '统计事实JSON',
  `report_content` mediumtext NOT NULL COMMENT '日报正文',
  `observed_at` datetime DEFAULT NULL COMMENT '事实观察时间',
  `generated_by` varchar(64) DEFAULT 'agent' COMMENT '生成来源',
  `create_by` varchar(64) DEFAULT '',
  `create_time` datetime DEFAULT NULL,
  `update_by` varchar(64) DEFAULT '',
  `update_time` datetime DEFAULT NULL,
  `remark` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ops_daily_report_garage_date` (`garage_id`,`statistic_date`),
  KEY `idx_ops_daily_report_date` (`statistic_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='车库运营日报历史';
