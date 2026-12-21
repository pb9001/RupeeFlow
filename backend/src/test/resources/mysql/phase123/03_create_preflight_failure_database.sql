-- Manual negative guard test. Creates a separate NEW disposable schema.
-- Never run if the schema exists or against any RupeeFlow application database.
CREATE DATABASE rupeeflow_phase123_preflight_fail CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE rupeeflow_phase123_preflight_fail;
CREATE TABLE users (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 full_name VARCHAR(100) NOT NULL,
 email VARCHAR(255) NOT NULL,
 password_hash VARCHAR(255) NOT NULL,
 role VARCHAR(20) NOT NULL,
 status VARCHAR(20) NOT NULL,
 UNIQUE KEY old_email_unique (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE refresh_tokens (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 token_hash VARCHAR(255) NOT NULL,
 expires_at DATETIME(6) NOT NULL,
 revoked_at DATETIME(6) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 UNIQUE KEY old_refresh_hash (token_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- Distinct raw strings satisfy the legacy unique key but collide after trim/lower.
INSERT INTO users(full_name,email,password_hash,role,status) VALUES
 ('Synthetic collision A','collision@example.test','synthetic','USER','ACTIVE'),
 ('Synthetic collision B',' COLLISION@example.test ','synthetic','USER','ACTIVE');
SELECT DATABASE() AS expected_preflight_failure_schema;
