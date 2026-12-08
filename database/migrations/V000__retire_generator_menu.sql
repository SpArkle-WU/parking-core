-- Run against the parking business database before deploying the pruned build.
-- Repeatable: only disables generator menus; does not delete business data.
START TRANSACTION;

UPDATE sys_menu
SET visible = '1', status = '1', update_by = 'parkops-migration', update_time = CURRENT_TIMESTAMP
WHERE component = 'tool/gen'
   OR component LIKE 'tool/gen/%'
   OR perms LIKE 'tool:gen:%';

COMMIT;
