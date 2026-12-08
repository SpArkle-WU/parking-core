-- P1 RAG 评测扩展：对知识类回答的引用数量、章节/来源进行断言。
-- 使用 INFORMATION_SCHEMA + 动态 SQL，兼容 MySQL 5.7；可重复执行。
DROP PROCEDURE IF EXISTS `parkops_add_evaluation_citation_columns`;
DELIMITER $$
CREATE PROCEDURE `parkops_add_evaluation_citation_columns`()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_case' AND column_name = 'expected_citations') THEN
    ALTER TABLE `agent_evaluation_case` ADD COLUMN `expected_citations` varchar(1000) DEFAULT NULL COMMENT '回答必须出现的引用标题、章节或版本';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_case' AND column_name = 'min_citation_count') THEN
    ALTER TABLE `agent_evaluation_case` ADD COLUMN `min_citation_count` int(11) DEFAULT NULL COMMENT '回答至少应包含的引用标记数量';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_case' AND column_name = 'expected_sources') THEN
    ALTER TABLE `agent_evaluation_case` ADD COLUMN `expected_sources` varchar(500) DEFAULT NULL COMMENT '回答必须出现的知识来源';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'expected_citations') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `expected_citations` varchar(1000) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'min_citation_count') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `min_citation_count` int(11) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'expected_sources') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `expected_sources` varchar(500) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'citation_passed') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `citation_passed` tinyint(1) DEFAULT NULL COMMENT '引用断言是否通过';
  END IF;
END$$
DELIMITER ;
CALL `parkops_add_evaluation_citation_columns`();
DROP PROCEDURE `parkops_add_evaluation_citation_columns`;
