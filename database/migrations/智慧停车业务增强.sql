-- P2 智慧停车业务增强：日报查询菜单及 Agent 处置能力说明。
-- 日报统计由 parking-core 实时聚合，不新增日报快照表；告警处置草稿暂存于 Agent 内存，人工确认后才创建巡检工单。
INSERT IGNORE INTO `sys_menu`
(`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`update_by`,`update_time`,`remark`)
VALUES (3320,'智慧运营中心',2,10,'operations-daily','business/operationsDaily/index','','',1,0,'C','0','0','business:operations:daily','chart','admin',NOW(),'',NULL,'告警智能处置与车库运营日报');
INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES (1,3320);
