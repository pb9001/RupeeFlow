-- Run only after sourcing V12_3_email_role_identity.sql while connected to
-- rupeeflow_phase123_migration_test. All rows and credentials here are synthetic.
USE rupeeflow_phase123_migration_test;

DELIMITER $$
CREATE PROCEDURE phase123_verify_synthetic_results()
BEGIN
 IF DATABASE() <> 'rupeeflow_phase123_migration_test' THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Wrong database: expected disposable Phase 12.3 migration schema';
 END IF;
 IF (SELECT COUNT(*) FROM users WHERE id IN (910001,910002)) <> 2 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Migration changed or removed synthetic account IDs';
 END IF;
 IF (SELECT COUNT(*) FROM transactions WHERE (id=920001 AND user_id=910001) OR (id=920002 AND user_id=910002)) <> 2 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Migration changed synthetic financial ownership';
 END IF;
 IF (SELECT COUNT(*) FROM users WHERE email_normalized=LOWER(TRIM(email))) <> 2 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Normalized backfill did not match source emails';
 END IF;
 IF (SELECT COUNT(*) FROM refresh_tokens WHERE revoked_at IS NOT NULL) <> 2 THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Legacy refresh sessions were not invalidated at cutover';
 END IF;
END$$
DELIMITER ;
CALL phase123_verify_synthetic_results();
DROP PROCEDURE phase123_verify_synthetic_results;

-- Same normalized email can now exist once per role.
INSERT INTO users(full_name,email,email_normalized,password_hash,role,status)
VALUES ('Synthetic Dual User','dual.phase123@example.test','dual.phase123@example.test','synthetic-not-a-real-hash','USER','ACTIVE');
INSERT INTO users(full_name,email,email_normalized,password_hash,role,status)
VALUES ('Synthetic Dual Admin','dual.phase123@example.test','dual.phase123@example.test','synthetic-not-a-real-hash','ADMIN','ACTIVE');

-- Confirm the database itself rejects a second account of an existing role.
DELIMITER $$
CREATE PROCEDURE phase123_assert_duplicate_same_role_rejected()
BEGIN
 DECLARE duplicate_seen BOOLEAN DEFAULT FALSE;
 DECLARE CONTINUE HANDLER FOR 1062 SET duplicate_seen=TRUE;
 INSERT INTO users(full_name,email,email_normalized,password_hash,role,status)
 VALUES ('Synthetic Duplicate','dual.phase123@example.test','dual.phase123@example.test','synthetic-not-a-real-hash','USER','ACTIVE');
 IF duplicate_seen=FALSE THEN
   SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Composite unique constraint accepted duplicate same-role identity';
 END IF;
END$$
DELIMITER ;
CALL phase123_assert_duplicate_same_role_rejected();
DROP PROCEDURE phase123_assert_duplicate_same_role_rejected;

SELECT id,email_normalized,role FROM users WHERE email_normalized='dual.phase123@example.test' ORDER BY role;
SELECT id,user_id,amount FROM transactions ORDER BY id;
SHOW INDEX FROM users;
