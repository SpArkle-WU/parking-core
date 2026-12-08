-- Apply once to an isolated/upgraded parking database before deploying this version.
-- MySQL DDL auto-commits. Record this version after success; do not rerun ALTERs.
ALTER TABLE bus_device ADD COLUMN area_id BIGINT NULL;
ALTER TABLE bus_sensor ADD COLUMN device_id BIGINT NULL;
ALTER TABLE bus_sensor ADD INDEX idx_sensor_device (device_id);

CREATE TABLE sys_user_garage (
  user_id BIGINT NOT NULL,
  garage_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, garage_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ops_alarm_event (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  garage_id BIGINT NOT NULL,
  sensor_id BIGINT NOT NULL,
  device_id BIGINT NULL,
  rule_code VARCHAR(40) NOT NULL,
  alarm_level VARCHAR(8) NOT NULL,
  status VARCHAR(16) NOT NULL,
  first_time DATETIME(3) NOT NULL,
  last_time DATETIME(3) NOT NULL,
  recovered_time DATETIME(3) NULL,
  closed_time DATETIME(3) NULL,
  closed_by BIGINT NULL,
  close_reason VARCHAR(500) NULL,
  last_value VARCHAR(255) NOT NULL,
  sample_count BIGINT NOT NULL DEFAULT 1,
  active_slot TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN 1 ELSE NULL END) STORED,
  UNIQUE KEY uk_active_sensor_rule (sensor_id, rule_code, active_slot),
  KEY idx_alarm_garage_status (garage_id, status, last_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Administrator (user ID 1) retains global access. Other users start with no access.
-- Grant users explicitly via PUT /business/garageAccess/{userId}/{garageId}.
-- Old sensor samples are retained; no historical alarms or bindings are inferred.
