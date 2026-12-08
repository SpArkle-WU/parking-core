-- ParkOps Agent demo data for local acceptance only.
-- This script is explicit and idempotent for the fixed demo IDs below; it is not run by the application.
-- It assumes parking-core-init.sql has already created the schema.

START TRANSACTION;

INSERT INTO bus_parking_garage
    (id, garage_name, address, total_spots, longitude, latitude, status, is_delete, create_by, create_time, remark)
VALUES
    (1001, '云泊中心示范车库', '示范区云泊路 1 号', 120, 116.3971280, 39.9165270, '0', '0', 'demo', NOW(), 'ParkOps Agent 本地演示数据')
ON DUPLICATE KEY UPDATE
    garage_name = VALUES(garage_name), address = VALUES(address), total_spots = VALUES(total_spots),
    status = VALUES(status), is_delete = VALUES(is_delete), remark = VALUES(remark);

INSERT INTO bus_parking_area
    (id, garage_id, area_name, area_code, total_spots, floor, is_delete, create_by, create_time, remark)
VALUES
    (1101, 1001, 'A 区', 'A', 60, 1, '0', 'demo', NOW(), '演示区域'),
    (1102, 1001, 'B 区', 'B', 60, 1, '0', 'demo', NOW(), '演示区域')
ON DUPLICATE KEY UPDATE
    garage_id = VALUES(garage_id), area_name = VALUES(area_name), total_spots = VALUES(total_spots),
    is_delete = VALUES(is_delete), remark = VALUES(remark);

INSERT INTO bus_parking_spot
    (id, garage_id, area_id, spot_code, spot_type, status, sensor_id, plate_no, entry_time, is_delete, create_by, create_time, remark)
VALUES
    (1201, 1001, 1101, 'A-001', '0', '1', 1401, '京A·P001', DATE_SUB(NOW(), INTERVAL 18 MINUTE), '0', 'demo', NOW(), '演示占用车位'),
    (1202, 1001, 1101, 'A-002', '3', '0', NULL, NULL, NULL, '0', 'demo', NOW(), '演示空闲充电车位'),
    (1203, 1001, 1102, 'B-001', '0', '2', NULL, NULL, NULL, '0', 'demo', NOW(), '演示维修车位')
ON DUPLICATE KEY UPDATE
    garage_id = VALUES(garage_id), area_id = VALUES(area_id), spot_type = VALUES(spot_type),
    status = VALUES(status), sensor_id = VALUES(sensor_id), plate_no = VALUES(plate_no), remark = VALUES(remark);

INSERT INTO bus_device
    (id, garage_id, device_name, device_type, device_code, location, ip_address, status, install_date,
     warranty_date, last_maintenance, next_maintenance, is_delete, create_by, create_time, remark, area_id)
VALUES
    (1301, 1001, 'A 区车位红外网关', '05', 'DEMO-GW-001', 'A 区入口机房', '192.168.10.21', '0',
     DATE_SUB(CURDATE(), INTERVAL 180 DAY), DATE_ADD(CURDATE(), INTERVAL 185 DAY),
     DATE_SUB(CURDATE(), INTERVAL 12 DAY), DATE_ADD(CURDATE(), INTERVAL 78 DAY), '0', 'demo', NOW(), '在线演示设备', 1101),
    (1302, 1001, 'B 区烟感控制器', '01', 'DEMO-SMOKE-001', 'B 区东侧弱电箱', '192.168.10.22', '2',
     DATE_SUB(CURDATE(), INTERVAL 220 DAY), DATE_ADD(CURDATE(), INTERVAL 145 DAY),
     DATE_SUB(CURDATE(), INTERVAL 45 DAY), DATE_ADD(CURDATE(), INTERVAL 45 DAY), '0', 'demo', NOW(), '故障演示设备', 1102)
ON DUPLICATE KEY UPDATE
    garage_id = VALUES(garage_id), device_name = VALUES(device_name), location = VALUES(location),
    ip_address = VALUES(ip_address), status = VALUES(status), next_maintenance = VALUES(next_maintenance),
    is_delete = VALUES(is_delete), remark = VALUES(remark), area_id = VALUES(area_id);

INSERT INTO bus_sensor
    (id, garage_id, area_id, spot_id, sensor_name, sensor_type, device_code, api_key, location,
     threshold_warn, threshold_alarm, status, last_report_time, is_delete, create_by, create_time, remark, device_id)
VALUES
    (1401, 1001, 1101, 1201, 'A-001 车位红外传感器', '01', 'DEMO-IR-001', 'demo-api-key-ir', 'A 区 A-001',
     NULL, NULL, '0', DATE_SUB(NOW(), INTERVAL 2 MINUTE), '0', 'demo', NOW(), '在线演示传感器', 1301),
    (1402, 1001, 1102, NULL, 'B 区烟雾传感器', '03', 'DEMO-SMOKE-001', 'demo-api-key-smoke', 'B 区东侧弱电箱',
     NULL, NULL, '2', DATE_SUB(NOW(), INTERVAL 28 MINUTE), '0', 'demo', NOW(), '故障及告警演示传感器', 1302)
ON DUPLICATE KEY UPDATE
    garage_id = VALUES(garage_id), area_id = VALUES(area_id), spot_id = VALUES(spot_id),
    sensor_name = VALUES(sensor_name), location = VALUES(location), status = VALUES(status),
    last_report_time = VALUES(last_report_time), is_delete = VALUES(is_delete), remark = VALUES(remark),
    device_id = VALUES(device_id);

UPDATE bus_parking_spot SET sensor_id = 1401 WHERE id = 1201;

INSERT INTO bus_sensor_data
    (id, sensor_id, garage_id, sensor_type, data_value, extra_data, alarm_level, report_time, create_time)
VALUES
    (1501, 1401, 1001, '01', '1', '{"occupancy":"occupied"}', '0', DATE_SUB(NOW(), INTERVAL 2 MINUTE), NOW()),
    (1502, 1402, 1001, '03', '1', '{"smoke":"detected"}', '2', DATE_SUB(NOW(), INTERVAL 3 MINUTE), NOW()),
    (1503, 1402, 1001, '03', '1', '{"smoke":"detected","repeat":true}', '2', DATE_SUB(NOW(), INTERVAL 1 MINUTE), NOW())
ON DUPLICATE KEY UPDATE
    data_value = VALUES(data_value), extra_data = VALUES(extra_data), alarm_level = VALUES(alarm_level),
    report_time = VALUES(report_time), create_time = VALUES(create_time);

INSERT INTO ops_alarm_event
    (id, garage_id, sensor_id, device_id, rule_code, alarm_level, status, first_time, last_time,
     recovered_time, closed_time, closed_by, close_reason, last_value, sample_count)
VALUES
    (1601, 1001, 1402, 1302, 'SMOKE_DETECTED', 'DANGER', 'ACTIVE',
     DATE_SUB(NOW(3), INTERVAL 3 MINUTE), DATE_SUB(NOW(3), INTERVAL 1 MINUTE),
     NULL, NULL, NULL, NULL, '1', 2)
ON DUPLICATE KEY UPDATE
    garage_id = VALUES(garage_id), device_id = VALUES(device_id), alarm_level = VALUES(alarm_level),
    status = VALUES(status), last_time = VALUES(last_time), last_value = VALUES(last_value),
    sample_count = VALUES(sample_count), recovered_time = NULL, closed_time = NULL, closed_by = NULL, close_reason = NULL;

-- Admin user is present in the fresh initialization SQL. This grants only the demo garage to that user.
INSERT INTO sys_user_garage (user_id, garage_id)
VALUES (1, 1001)
ON DUPLICATE KEY UPDATE garage_id = VALUES(garage_id);

COMMIT;
