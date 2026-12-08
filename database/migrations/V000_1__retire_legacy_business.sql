-- Apply after V000__retire_generator_menu.sql to the parking database.
-- Retains legacy business tables and Activiti history. Repeatable DML only.
START TRANSACTION;

UPDATE sys_menu
SET visible = '1', status = '1', update_by = 'parkops-migration', update_time = CURRENT_TIMESTAMP
WHERE component REGEXP '^(business/(appointment|carPackageAudit|customerManager|customer|driveInfo|driverInfo|serviceItem|sickLeave|sickLeaveAudit|leave|leaveAudit|statement|statementItem)|test/(driverInfo|driveInfo))(/|$)'
   OR perms REGEXP '^(business:(appointment|carPackageAudit|customerManager|customer|driveInfo|driverInfo|serviceItem|sickLeave|sickLeaveAudit|leave|leaveAudit|statement|statementItem)|test:(driverInfo|driveInfo)):';

UPDATE sys_dict_data
SET status = '1', update_by = 'parkops-migration', update_time = CURRENT_TIMESTAMP
WHERE dict_type = 'flow_bpmn_type' AND dict_value IN ('0', '1', '2');

INSERT INTO sys_dict_data
    (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time)
SELECT 3, '设备巡检', '3', 'flow_bpmn_type', 'primary', 'N', '0', 'parkops-migration', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'flow_bpmn_type' AND dict_value = '3');

UPDATE sys_dict_data
SET dict_label = '设备巡检', status = '0', update_by = 'parkops-migration', update_time = CURRENT_TIMESTAMP
WHERE dict_type = 'flow_bpmn_type' AND dict_value = '3';

COMMIT;
-- Refresh application dictionary caches through the existing management UI after applying.
