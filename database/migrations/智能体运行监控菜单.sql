-- 新增“系统监控 / 智能体运行监控”菜单，仅赋予超级管理员角色。
INSERT IGNORE INTO `sys_menu`
(`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`update_by`,`update_time`,`remark`)
VALUES
(118,'智能体运行监控',2,7,'agent','monitor/agent/index','','',1,0,'C','0','0','monitor:agent:list','data-line','admin',NOW(),'',NULL,'查看Agent进程累计运行指标');

INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES (1,118);
