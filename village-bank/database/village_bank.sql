-- =====================================================
--  GRAM BANK  -  MySQL Workbench script
--  Workbench me: File > Open SQL Script > ye file chuno > Ctrl+Shift+Enter (Run All)
--  NOTE: Ye script OPTIONAL hai. Agar aap sirf Spring Boot run karoge
--  to tables apne aap ban jaayenge (ddl-auto=update).
-- =====================================================
CREATE DATABASE IF NOT EXISTS village_bank CHARACTER SET utf8mb4;
USE village_bank;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(255) NOT NULL UNIQUE,      -- customer ka mobile number / staff username
  password_hash VARCHAR(255),                 -- BCrypt hash
  role VARCHAR(255),                          -- ADMIN / EMPLOYEE / CUSTOMER
  full_name VARCHAR(255), mobile VARCHAR(255), aadhaar VARCHAR(255),
  address VARCHAR(255), nominee VARCHAR(255),
  failed_attempts INT NOT NULL DEFAULT 0,
  locked BIT(1) NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS accounts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_number VARCHAR(255) UNIQUE,
  user_id BIGINT,
  account_type VARCHAR(255),                  -- SAVINGS / JANDHAN / SHG
  shg_name VARCHAR(255),
  status VARCHAR(255),                        -- PENDING / ACTIVE / REJECTED / BLOCKED
  balance DECIMAL(15,2),
  created_at DATETIME(6),
  last_interest_month VARCHAR(255),           -- month in which savings interest was last added (e.g. 2026-11)
  FOREIGN KEY (user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS transactions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_number VARCHAR(255),
  txn_type VARCHAR(255),                      -- DEPOSIT, WITHDRAW, SCHEME, TRANSFER_IN/OUT, LOAN_DISBURSE, LOAN_EMI, FD_OPEN, FD_CLOSE
  amount DECIMAL(15,2), balance_after DECIMAL(15,2),
  description VARCHAR(255),
  created_at DATETIME(6)
);

CREATE TABLE IF NOT EXISTS loans (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_number VARCHAR(255),
  loan_type VARCHAR(255),                     -- KCC / GOLD / PERSONAL
  purpose VARCHAR(255), crop_season VARCHAR(255),
  status VARCHAR(255),                        -- PENDING / ACTIVE / REJECTED / CLOSED
  amount DECIMAL(15,2), emi DECIMAL(15,2), outstanding DECIMAL(15,2),
  rate DECIMAL(5,2), months INT NOT NULL,
  acres DECIMAL(8,2), crop VARCHAR(255),      -- KCC loan: land and crop
  created_at DATETIME(6)
);

CREATE TABLE IF NOT EXISTS fixed_deposits (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_number VARCHAR(255), status VARCHAR(255),
  amount DECIMAL(15,2), maturity_amount DECIMAL(15,2), rate DECIMAL(5,2),
  months INT NOT NULL, start_date DATE, maturity_date DATE
);

CREATE TABLE IF NOT EXISTS complaints (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT, username VARCHAR(255), status VARCHAR(255),
  message VARCHAR(1000), reply VARCHAR(1000),
  created_at DATETIME(6)
);

CREATE TABLE IF NOT EXISTS fraud_alerts (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  account_number VARCHAR(255), status VARCHAR(255),   -- OPEN / REVIEWED
  risk_score INT NOT NULL, reason VARCHAR(500),
  amount DECIMAL(15,2),
  created_at DATETIME(6)
);

CREATE TABLE IF NOT EXISTS audit_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(255), action VARCHAR(500),
  created_at DATETIME(6)
);

-- Useful queries (Workbench me test karne ke liye)
-- SELECT * FROM users;
-- SELECT * FROM accounts;
-- SELECT * FROM transactions ORDER BY id DESC;
-- SELECT * FROM loans;
