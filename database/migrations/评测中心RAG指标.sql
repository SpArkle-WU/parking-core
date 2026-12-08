-- 评测中心 RAG 指标扩展：预期无答案、Top-K 召回率、引用准确率和检索模式。
-- 可重复执行，适用于已执行基础评测脚本的存量业务库。
DROP PROCEDURE IF EXISTS `parkops_add_evaluation_rag_columns`;
DELIMITER $$
CREATE PROCEDURE `parkops_add_evaluation_rag_columns`()
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_case' AND column_name = 'expected_no_answer') THEN
    ALTER TABLE `agent_evaluation_case` ADD COLUMN `expected_no_answer` tinyint(1) DEFAULT NULL COMMENT '是否预期知识库无答案';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_case' AND column_name = 'top_k') THEN
    ALTER TABLE `agent_evaluation_case` ADD COLUMN `top_k` int(11) DEFAULT NULL COMMENT '评测使用的Top-K窗口';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_case' AND column_name = 'min_top_k_recall') THEN
    ALTER TABLE `agent_evaluation_case` ADD COLUMN `min_top_k_recall` decimal(6,4) DEFAULT NULL COMMENT '最低Top-K证据召回率（0至1）';
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_run' AND column_name = 'citation_accuracy') THEN
    ALTER TABLE `agent_evaluation_run` ADD COLUMN `citation_accuracy` decimal(6,4) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_run' AND column_name = 'top_k_recall') THEN
    ALTER TABLE `agent_evaluation_run` ADD COLUMN `top_k_recall` decimal(6,4) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_run' AND column_name = 'no_answer_accuracy') THEN
    ALTER TABLE `agent_evaluation_run` ADD COLUMN `no_answer_accuracy` decimal(6,4) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'expected_no_answer') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `expected_no_answer` tinyint(1) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'top_k') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `top_k` int(11) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'min_top_k_recall') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `min_top_k_recall` decimal(6,4) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'citation_accuracy') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `citation_accuracy` decimal(6,4) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'top_k_recall') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `top_k_recall` decimal(6,4) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'top_k_passed') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `top_k_passed` tinyint(1) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'retrieval_mode') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `retrieval_mode` varchar(32) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'retrieved_citations') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `retrieved_citations` mediumtext;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'no_answer_expected') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `no_answer_expected` tinyint(1) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'no_answer_actual') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `no_answer_actual` tinyint(1) DEFAULT NULL;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'agent_evaluation_result' AND column_name = 'no_answer_passed') THEN
    ALTER TABLE `agent_evaluation_result` ADD COLUMN `no_answer_passed` tinyint(1) DEFAULT NULL;
  END IF;
END$$
DELIMITER ;
CALL `parkops_add_evaluation_rag_columns`();
DROP PROCEDURE `parkops_add_evaluation_rag_columns`;

-- 为现有知识用例补齐可解释的 RAG 断言；无答案用例默认停用，确认模型和知识库环境后再启用。
UPDATE `agent_evaluation_case`
SET `expected_citations` = '告警处置规范,活动告警记录',
    `min_citation_count` = 1,
    `expected_sources` = 'alarm-handling.md',
    `top_k` = 4,
    `min_top_k_recall` = 0.5000
WHERE `case_code` = 'EVAL_RAG_001';

INSERT IGNORE INTO `agent_evaluation_case`
(`case_code`,`case_name`,`category`,`question`,`expected_agents`,`expected_no_answer`,`top_k`,`min_top_k_recall`,`max_duration_ms`,`enabled`,`create_by`,`create_time`,`remark`)
VALUES
('EVAL_RAG_NO_ANSWER_001','知识库无答案判断','RAG','停车场员工今年的个人所得税税率是多少？','KNOWLEDGE',1,4,1.0000,120000,0,'admin',NOW(),'验证无相关证据时明确拒答，不使用模型常识补造');
