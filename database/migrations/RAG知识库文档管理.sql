-- RAG 知识库文档管理：元数据、审核状态和后台菜单权限。
-- 文件内容保存到 vehiclecove.profile/knowledge，发布目录为 knowledge/published。
CREATE TABLE IF NOT EXISTS `rag_knowledge_document` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT COMMENT '文档主键',
  `document_name` varchar(255) NOT NULL COMMENT '文档显示名称',
  `original_name` varchar(255) NOT NULL COMMENT '上传时原始文件名',
  `storage_path` varchar(500) NOT NULL COMMENT '相对 knowledge 根目录的文件路径',
  `file_type` varchar(20) NOT NULL COMMENT '文件类型，目前为 md 或 markdown',
  `file_size` bigint(20) NOT NULL DEFAULT '0' COMMENT '文件大小（字节）',
  `title` varchar(255) DEFAULT NULL COMMENT '知识标题',
  `version` int(11) NOT NULL DEFAULT '1' COMMENT '文档版本',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING_REVIEW' COMMENT 'DRAFT/PENDING_REVIEW/PUBLISHED/OFFLINE/FAILED',
  `failure_reason` varchar(1000) DEFAULT NULL COMMENT '审核或文件处理失败原因',
  `create_by` varchar(64) DEFAULT '' COMMENT '创建者',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_by` varchar(64) DEFAULT '' COMMENT '更新者',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  PRIMARY KEY (`id`),
  KEY `idx_rag_knowledge_status` (`status`),
  KEY `idx_rag_knowledge_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='RAG知识库文档元数据';

INSERT IGNORE INTO `sys_menu` (`menu_id`,`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`,`update_by`,`update_time`,`remark`)
VALUES (3200,'RAG知识库',0,4,'knowledge',NULL,NULL,'',1,0,'M','0','0','','documentation','admin',NOW(),'',NULL,'停车运营知识库管理');
INSERT IGNORE INTO `sys_menu` VALUES (3201,'知识库文档',3200,1,'document','business/knowledge/index',NULL,'',1,0,'C','0','0','business:knowledge:list','documentation','admin',NOW(),'',NULL,'Markdown知识文档管理');
INSERT IGNORE INTO `sys_menu` VALUES (3202,'知识库上传',3201,1,'','','','',1,0,'F','0','0','business:knowledge:add','documentation','admin',NOW(),'',NULL,'上传Markdown文档');
INSERT IGNORE INTO `sys_menu` VALUES (3203,'知识库审核',3201,2,'','','','',1,0,'F','0','0','business:knowledge:review','documentation','admin',NOW(),'',NULL,'审核知识文档');
INSERT IGNORE INTO `sys_menu` VALUES (3204,'知识库发布',3201,3,'','','','',1,0,'F','0','0','business:knowledge:publish','documentation','admin',NOW(),'',NULL,'发布知识文档');
INSERT IGNORE INTO `sys_menu` VALUES (3205,'知识库下线',3201,4,'','','','',1,0,'F','0','0','business:knowledge:offline','documentation','admin',NOW(),'',NULL,'下线知识文档');
INSERT IGNORE INTO `sys_menu` VALUES (3206,'知识库删除',3201,5,'','','','',1,0,'F','0','0','business:knowledge:remove','documentation','admin',NOW(),'',NULL,'删除知识文档');
INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES (1,3200),(1,3201),(1,3202),(1,3203),(1,3204),(1,3205),(1,3206);
