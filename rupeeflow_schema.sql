-- RupeeFlow: initial schema for MySQL 8.0.46. Run on an empty rupeeflow database.
-- DDL auto-commits. Do not rerun blindly after a partial failure.
USE rupeeflow;
SET NAMES utf8mb4;
SET time_zone = '+00:00';
CREATE TABLE users (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, full_name VARCHAR(100) NOT NULL, email VARCHAR(255) NOT NULL, email_normalized VARCHAR(255) NOT NULL, password_hash VARCHAR(255) NOT NULL,
 role VARCHAR(20) NOT NULL DEFAULT 'USER' CHECK(role IN ('USER','ADMIN')), status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','INACTIVE')),
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), CONSTRAINT uk_users_email_normalized_role UNIQUE (email_normalized,role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE email_operation_locks (
 email_normalized VARCHAR(255) PRIMARY KEY, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE financial_profiles (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL UNIQUE, occupation VARCHAR(30) NOT NULL CHECK(occupation IN ('STUDENT','PROFESSIONAL','BUSINESS_OWNER','FREELANCER','OTHER')), custom_occupation VARCHAR(100), currency VARCHAR(3) NOT NULL DEFAULT 'INR' CHECK(currency='INR'), onboarding_completed BOOLEAN NOT NULL DEFAULT FALSE,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE income_sources (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, source_name VARCHAR(100) NOT NULL, expected_amount DECIMAL(15,2) CHECK(expected_amount>=0), frequency VARCHAR(20) NOT NULL CHECK(frequency IN ('DAILY','WEEKLY','MONTHLY','IRREGULAR')), is_primary BOOLEAN NOT NULL DEFAULT FALSE, is_active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE categories (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT, name VARCHAR(100) NOT NULL, type VARCHAR(10) NOT NULL CHECK(type IN ('INCOME','EXPENSE')), icon VARCHAR(50), color VARCHAR(7), is_active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id), UNIQUE(user_id,type,name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE transactions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, category_id BIGINT NOT NULL, income_source_id BIGINT, type VARCHAR(10) NOT NULL CHECK(type IN ('INCOME','EXPENSE')), amount DECIMAL(15,2) NOT NULL CHECK(amount>0), description VARCHAR(255), transaction_date DATE NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(category_id) REFERENCES categories(id), FOREIGN KEY(income_source_id) REFERENCES income_sources(id) ON DELETE SET NULL, INDEX idx_tx_user_date(user_id,transaction_date), INDEX idx_tx_user_category_date(user_id,category_id,transaction_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE money_obligations (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL,
 kind VARCHAR(10) NOT NULL CHECK(kind IN ('BORROWED','LENT')),
 person_name VARCHAR(100) NOT NULL, amount DECIMAL(15,2) NOT NULL CHECK(amount>0),
 event_date DATE NOT NULL, due_date DATE NOT NULL, note VARCHAR(500),
 status VARCHAR(10) NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','SETTLED')),
 settled_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 CHECK(due_date>=event_date), FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE,
 INDEX idx_obligation_user_status_due(user_id,status,due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE refresh_tokens (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, token_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE, expires_at DATETIME(6) NOT NULL, revoked_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE password_reset_tokens (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, token_hash VARCHAR(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE, expires_at DATETIME(6) NOT NULL, used_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE budgets (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, category_id BIGINT, name VARCHAR(100) NOT NULL, limit_amount DECIMAL(15,2) NOT NULL CHECK(limit_amount>0), start_date DATE NOT NULL, end_date DATE NOT NULL, warning_percentage INT NOT NULL DEFAULT 80 CHECK(warning_percentage BETWEEN 1 AND 100),
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), CHECK(end_date>=start_date), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(category_id) REFERENCES categories(id), INDEX idx_budget_period(user_id,start_date,end_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE savings_goals (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, description TEXT, target_amount DECIMAL(15,2) NOT NULL CHECK(target_amount>0), target_date DATE, status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','COMPLETED','CANCELLED')),
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE savings_contributions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, goal_id BIGINT NOT NULL, amount DECIMAL(15,2) NOT NULL CHECK(amount>0), contribution_date DATE NOT NULL, note VARCHAR(255), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(goal_id) REFERENCES savings_goals(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE saving_challenges (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, challenge_type VARCHAR(30) NOT NULL CHECK(challenge_type IN ('INCREASING','REVERSE','FIXED','CUSTOM')), start_date DATE NOT NULL, duration_days INT NOT NULL CHECK(duration_days>0), base_amount DECIMAL(15,2) NOT NULL CHECK(base_amount>=0), step_amount DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK(step_amount>=0), target_amount DECIMAL(15,2) NOT NULL CHECK(target_amount>0), status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK(status IN ('ACTIVE','PAUSED','COMPLETED','CANCELLED')),
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE challenge_entries (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, challenge_id BIGINT NOT NULL, day_number INT NOT NULL CHECK(day_number>0), saving_date DATE NOT NULL, planned_amount DECIMAL(15,2) NOT NULL CHECK(planned_amount>=0), saved_amount DECIMAL(15,2) NOT NULL DEFAULT 0 CHECK(saved_amount>=0), completed_at DATETIME(6), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(challenge_id) REFERENCES saving_challenges(id), UNIQUE(challenge_id,day_number), UNIQUE(challenge_id,saving_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE recurring_bills (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, category_id BIGINT NOT NULL, name VARCHAR(100) NOT NULL, amount DECIMAL(15,2) NOT NULL CHECK(amount>0), frequency VARCHAR(20) NOT NULL CHECK(frequency IN ('WEEKLY','MONTHLY','QUARTERLY','YEARLY')), next_due_date DATE NOT NULL, reminder_days INT NOT NULL DEFAULT 3 CHECK(reminder_days>=0), is_active BOOLEAN NOT NULL DEFAULT TRUE,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(category_id) REFERENCES categories(id), INDEX idx_bill_due(is_active,next_due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE bill_payments (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, bill_id BIGINT NOT NULL, transaction_id BIGINT NOT NULL UNIQUE, due_date DATE NOT NULL, created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(bill_id) REFERENCES recurring_bills(id), FOREIGN KEY(transaction_id) REFERENCES transactions(id), UNIQUE(bill_id,due_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE split_expenses (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, transaction_id BIGINT UNIQUE, title VARCHAR(100) NOT NULL, total_amount DECIMAL(15,2) NOT NULL CHECK(total_amount>0), owner_share DECIMAL(15,2) NOT NULL CHECK(owner_share>=0), split_type VARCHAR(20) NOT NULL CHECK(split_type IN ('EQUAL','CUSTOM')), expense_date DATE NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6), CHECK(owner_share<=total_amount), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN KEY(transaction_id) REFERENCES transactions(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE split_participants (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, split_expense_id BIGINT NOT NULL, participant_name VARCHAR(100) NOT NULL, share_amount DECIMAL(15,2) NOT NULL CHECK(share_amount>0), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(split_expense_id) REFERENCES split_expenses(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE split_settlements (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, participant_id BIGINT NOT NULL, transaction_id BIGINT NOT NULL UNIQUE, amount DECIMAL(15,2) NOT NULL CHECK(amount>0), settlement_date DATE NOT NULL, note VARCHAR(255), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), FOREIGN KEY(participant_id) REFERENCES split_participants(id), FOREIGN KEY(transaction_id) REFERENCES transactions(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE notifications (
 id BIGINT AUTO_INCREMENT PRIMARY KEY, user_id BIGINT NOT NULL, title VARCHAR(150) NOT NULL, message TEXT NOT NULL, type VARCHAR(30) NOT NULL CHECK(type IN ('BUDGET','BILL','SAVINGS','SYSTEM')), is_read BOOLEAN NOT NULL DEFAULT FALSE, deduplication_key VARCHAR(150), created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6), read_at DATETIME(6), FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE, UNIQUE(user_id,deduplication_key), INDEX idx_notification_user_read(user_id,is_read,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO categories(name,type) VALUES ('Pocket Money','INCOME'),('Salary','INCOME'),('Business Income','INCOME'),('Freelance Income','INCOME'),('Other Income','INCOME'),('Reimbursement','INCOME'),('Food','EXPENSE'),('Travel','EXPENSE'),('Education','EXPENSE'),('Rent','EXPENSE'),('Groceries','EXPENSE'),('Utilities','EXPENSE'),('Shopping','EXPENSE'),('Entertainment','EXPENSE'),('Healthcare','EXPENSE'),('Other Expense','EXPENSE');
SELECT COUNT(*) AS table_count FROM information_schema.tables WHERE table_schema='rupeeflow' AND table_type='BASE TABLE';
SELECT COUNT(*) AS foreign_key_count FROM information_schema.referential_constraints WHERE constraint_schema='rupeeflow';
SELECT COUNT(*) AS default_category_count FROM categories WHERE user_id IS NULL;
