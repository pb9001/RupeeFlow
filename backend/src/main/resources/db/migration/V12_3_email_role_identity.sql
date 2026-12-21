-- Phase 12.3 manual migration for MySQL 8.0+/8.4.
-- DO NOT run automatically or against production without owner approval.
-- MySQL DDL auto-commits: execute each section only after its validation passes.
-- Prerequisite: verified backup and tested restore.

-- 1. Preflight is a hard guard, not a diagnostic-only step. Run using a client
-- that supports DELIMITER (for example mysql CLI). The procedure is dropped
-- immediately after successful invocation; a failure stops before any ALTER.
-- Resolve the legacy index from full index metadata before any table DDL.
SET @legacy_email_index = (
 SELECT index_name FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name='users'
 GROUP BY index_name HAVING COUNT(*)=1 AND MAX(non_unique)=0 AND MAX(column_name)='email'
 LIMIT 1
);
SET @legacy_email_index_count = (
 SELECT COUNT(*) FROM (
  SELECT index_name FROM information_schema.statistics
  WHERE table_schema=DATABASE() AND table_name='users'
  GROUP BY index_name HAVING COUNT(*)=1 AND MAX(non_unique)=0 AND MAX(column_name)='email'
 ) candidates
);
SET @legacy_index_columns = (
 SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index)
 FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name='users' AND index_name=@legacy_email_index
);
DELIMITER $$
CREATE PROCEDURE phase123_preflight()
BEGIN
 IF (SELECT COUNT(*) FROM users WHERE email IS NULL OR TRIM(email) = '') > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: blank email';
 END IF;
 IF (SELECT COUNT(*) FROM users WHERE email REGEXP '[^ -~]') > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: non-ASCII/control email needs explicit normalization review';
 END IF;
 IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='email_normalized') > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: email_normalized already exists; inspect partial migration and stop';
 END IF;
 IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='refresh_tokens') <> 1 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: refresh_tokens table missing; cannot safely invalidate legacy sessions';
 END IF;
 IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='refresh_tokens' AND column_name='revoked_at') <> 1 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: refresh_tokens.revoked_at missing';
 END IF;
 IF @legacy_email_index_count <> 1 OR @legacy_email_index IS NULL OR @legacy_index_columns <> 'email' THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: expected exactly one single-column unique index on email';
 END IF;
 IF (SELECT COUNT(*) FROM (SELECT LOWER(TRIM(email)) e, role FROM users GROUP BY LOWER(TRIM(email)), role HAVING COUNT(*) > 1) d) > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 preflight failed: duplicate normalized email and role';
 END IF;
END$$
DELIMITER ;
CALL phase123_preflight();
DROP PROCEDURE phase123_preflight;

-- 2. Add and backfill. The nullable transition is intentional for existing rows.
ALTER TABLE users ADD COLUMN email_normalized VARCHAR(255) NULL;
UPDATE users SET email_normalized = LOWER(TRIM(email)) WHERE email_normalized IS NULL;

-- 3. Hard validation after backfill; any failure stops before NOT NULL/index DDL.
DELIMITER $$
CREATE PROCEDURE phase123_validate_backfill()
BEGIN
 IF (SELECT COUNT(*) FROM users WHERE email_normalized IS NULL OR email_normalized='') > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 backfill failed: empty normalized email';
 END IF;
 IF (SELECT COUNT(*) FROM users WHERE email_normalized <> LOWER(TRIM(email))) > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 backfill failed: normalized email mismatch';
 END IF;
 IF (SELECT COUNT(*) FROM (SELECT email_normalized,role FROM users GROUP BY email_normalized,role HAVING COUNT(*)>1) d) > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 backfill failed: duplicate normalized email and role';
 END IF;
END$$
DELIMITER ;
CALL phase123_validate_backfill();
DROP PROCEDURE phase123_validate_backfill;
ALTER TABLE users MODIFY COLUMN email_normalized VARCHAR(255) NOT NULL;

-- 4. Add the new invariant before removing the legacy invariant.
ALTER TABLE users ADD CONSTRAINT uk_users_email_normalized_role UNIQUE (email_normalized, role);
SHOW CREATE TABLE users;

-- 5. Re-read full metadata before dropping the index identified in preflight.
SET @legacy_email_index_current = (
 SELECT index_name FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name='users'
 GROUP BY index_name HAVING COUNT(*)=1 AND MAX(non_unique)=0 AND MAX(column_name)='email'
 LIMIT 1
);
SET @legacy_email_index_current_count = (
 SELECT COUNT(*) FROM (
  SELECT index_name FROM information_schema.statistics
  WHERE table_schema=DATABASE() AND table_name='users'
  GROUP BY index_name HAVING COUNT(*)=1 AND MAX(non_unique)=0 AND MAX(column_name)='email'
 ) candidates
);
SET @legacy_index_columns_current = (
 SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index)
 FROM information_schema.statistics
 WHERE table_schema=DATABASE() AND table_name='users' AND index_name=@legacy_email_index_current
);
SELECT @legacy_email_index_current AS identified_index, @legacy_index_columns_current AS indexed_columns;
DELIMITER $$
CREATE PROCEDURE phase123_validate_legacy_index()
BEGIN
 IF @legacy_email_index_current_count <> 1 OR @legacy_email_index_current IS NULL
    OR @legacy_email_index_current <> @legacy_email_index OR @legacy_index_columns_current <> 'email' THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Expected exactly one single-column unique index on email; inspect metadata and stop';
 END IF;
END$$
DELIMITER ;
CALL phase123_validate_legacy_index();
DROP PROCEDURE phase123_validate_legacy_index;
SET @drop_legacy_sql = CONCAT('ALTER TABLE users DROP INDEX `', REPLACE(@legacy_email_index_current,'`','``'), '`');
PREPARE drop_legacy_email_index FROM @drop_legacy_sql;
EXECUTE drop_legacy_email_index;
DEALLOCATE PREPARE drop_legacy_email_index;

-- 6. Post-migration validation.
DELIMITER $$
CREATE PROCEDURE phase123_postflight()
BEGIN
 IF (SELECT COUNT(*) FROM users WHERE email_normalized <> LOWER(TRIM(email))) > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 postflight failed: normalized emails differ';
 END IF;
 IF (SELECT COUNT(*) FROM (SELECT email_normalized,role FROM users GROUP BY email_normalized,role HAVING COUNT(*)>1) d) > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 postflight failed: duplicate normalized email and role';
 END IF;
 IF (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='users' AND index_name='uk_users_email_normalized_role' AND non_unique=0) <> 2 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 postflight failed: composite unique index missing';
 END IF;
 IF (SELECT COUNT(*) FROM (
  SELECT index_name FROM information_schema.statistics
  WHERE table_schema=DATABASE() AND table_name='users'
  GROUP BY index_name HAVING COUNT(*)=1 AND MAX(non_unique)=0 AND MAX(column_name)='email'
 ) legacy_indexes) > 0 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 postflight failed: legacy email-only unique index remains';
 END IF;
END$$
DELIMITER ;
CALL phase123_postflight();
DROP PROCEDURE phase123_postflight;
SHOW INDEX FROM users;

-- 7. Cross-instance password-operation serialization.
CREATE TABLE email_operation_locks (
 email_normalized VARCHAR(255) PRIMARY KEY,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
DELIMITER $$
CREATE PROCEDURE phase123_validate_lock_table()
BEGIN
 IF (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND engine='InnoDB') <> 1 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 postflight failed: email operation lock table missing or not InnoDB';
 END IF;
 IF (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='email_operation_locks' AND column_name='email_normalized') <> 1 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Phase 12.3 postflight failed: lock key missing';
 END IF;
END$$
DELIMITER ;
CALL phase123_validate_lock_table();
DROP PROCEDURE phase123_validate_lock_table;

-- 8. Cutover invalidation. Run with the application stopped, after schema
-- postflight succeeds. Legacy access JWTs are rejected by the new filter
-- (they lack the account-ID subject/uid/session binding); this revokes every
-- pre-cutover refresh session so it cannot mint a new-format JWT. Users sign in
-- again after deployment. This is intentionally account-wide session invalidation.
UPDATE refresh_tokens SET revoked_at=CURRENT_TIMESTAMP(6) WHERE revoked_at IS NULL;

-- Rollback limitation: dropping the new column/constraint is safe only if no
-- duplicate email rows were introduced. Restore the verified backup for full
-- rollback. DDL is not transactionally reversible. The session revocation is
-- also not undone by restoring only schema DDL; plan for user reauthentication.
