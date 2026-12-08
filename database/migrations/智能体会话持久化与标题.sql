-- Agent 会话消息、标题和摘要持久化。由 packing-agent 在 PARKOPS_SESSION_MYSQL_ENABLED=true 时使用。
CREATE TABLE IF NOT EXISTS parkops_agent_session (
  user_id varchar(64) NOT NULL,
  session_id varchar(64) NOT NULL,
  title varchar(30) NOT NULL DEFAULT '未命名会话',
  summary varchar(120) NOT NULL DEFAULT '',
  custom_title tinyint NOT NULL DEFAULT 0,
  updated_at datetime NOT NULL,
  PRIMARY KEY (user_id, session_id),
  KEY idx_parkops_agent_session_updated (user_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS parkops_agent_message (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id varchar(64) NOT NULL,
  session_id varchar(64) NOT NULL,
  role varchar(16) NOT NULL,
  content text NOT NULL,
  status varchar(16) NOT NULL,
  created_at varchar(40) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_parkops_agent_message_session (user_id, session_id, id),
  CONSTRAINT fk_parkops_agent_message_session FOREIGN KEY (user_id, session_id)
    REFERENCES parkops_agent_session (user_id, session_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
