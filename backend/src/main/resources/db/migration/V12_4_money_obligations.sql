-- Phase 12.4: separate borrowed/lent records from ordinary income and expense transactions.
-- Review and execute only as part of a planned deployment; never run against production automatically.
CREATE TABLE money_obligations (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 kind VARCHAR(10) NOT NULL CHECK (kind IN ('BORROWED','LENT')),
 person_name VARCHAR(100) NOT NULL,
 amount DECIMAL(15,2) NOT NULL CHECK (amount > 0),
 event_date DATE NOT NULL,
 due_date DATE NOT NULL,
 note VARCHAR(500),
 status VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','SETTLED')),
 settled_at DATETIME(6),
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CONSTRAINT chk_obligation_due_after_event CHECK (due_date >= event_date),
 CONSTRAINT fk_obligation_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
 INDEX idx_obligation_user_status_due (user_id,status,due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
