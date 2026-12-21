-- MANUAL VERIFICATION ONLY. This creates a NEW, disposable schema with a synthetic legacy layout.
-- Do not run if this schema name already exists. Never substitute rupeeflow, rupeeflow_test,
-- a personal schema, or any hosted database. Run as an owner/operator with local MySQL access.
CREATE DATABASE rupeeflow_phase123_migration_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE rupeeflow_phase123_migration_test;

CREATE TABLE users (
  id BIGINT NOT NULL AUTO_INCREMENT,
  full_name VARCHAR(100) NOT NULL,
  email VARCHAR(255) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(20) NOT NULL,
  status VARCHAR(20) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY legacy_email_unique_idx (email),
  CONSTRAINT ck_phase123_role CHECK (role IN ('USER','ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Synthetic financial rows prove the migration keeps existing IDs and user_id ownership.
CREATE TABLE transactions (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  amount DECIMAL(12,2) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_phase123_synthetic_transaction_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE refresh_tokens (
  id BIGINT NOT NULL AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  token_hash VARCHAR(255) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  revoked_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id), UNIQUE KEY legacy_refresh_token_hash (token_hash),
  CONSTRAINT fk_phase123_synthetic_refresh_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO users(id,full_name,email,password_hash,role,status) VALUES
 (910001,'Synthetic Legacy User','  Legacy.User@Example.test  ','synthetic-not-a-real-hash','USER','ACTIVE'),
 (910002,'Synthetic Legacy Admin','legacy.admin@example.test','synthetic-not-a-real-hash','ADMIN','ACTIVE');
INSERT INTO transactions(id,user_id,amount) VALUES (920001,910001,12.34),(920002,910002,56.78);
INSERT INTO refresh_tokens(id,user_id,token_hash,expires_at) VALUES
 (930001,910001,'synthetic-hash-user',DATE_ADD(CURRENT_TIMESTAMP(6),INTERVAL 1 DAY)),
 (930002,910002,'synthetic-hash-admin',DATE_ADD(CURRENT_TIMESTAMP(6),INTERVAL 1 DAY));

SELECT DATABASE() AS expected_disposable_database;
SELECT id,role,email FROM users ORDER BY id;
SELECT id,user_id FROM transactions ORDER BY id;
