-- FinanceWise Initial Schema (MySQL 8 / TiDB Cloud Starter compatible)
-- No stored procedures, triggers, events, or unsupported TiDB DDL syntax.

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NULL,
    auth_provider VARCHAR(20) NULL DEFAULT 'LOCAL',
    provider_id VARCHAR(100) NULL,
    preferred_currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS budget_plans (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    plan_name VARCHAR(120) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    income DECIMAL(15, 2) NOT NULL,
    rent DECIMAL(15, 2) NOT NULL,
    food DECIMAL(15, 2) NOT NULL,
    transport DECIMAL(15, 2) NOT NULL,
    entertainment DECIMAL(15, 2) NOT NULL,
    other DECIMAL(15, 2) NOT NULL,
    total_expenses DECIMAL(15, 2) NOT NULL,
    remaining_savings DECIMAL(15, 2) NOT NULL,
    savings_percent DECIMAL(7, 2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_budget_plans_user_created (user_id, created_at),
    CONSTRAINT fk_budget_plans_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS savings_goals (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    goal_name VARCHAR(120) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    goal_amount DECIMAL(15, 2) NOT NULL,
    monthly_saving DECIMAL(15, 2) NOT NULL,
    saved_amount DECIMAL(15, 2) NULL DEFAULT 0.00,
    months_required INT NOT NULL,
    estimated_completion_date DATE NOT NULL,
    progress_percent DECIMAL(5, 1) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_savings_goals_user_created (user_id, created_at),
    CONSTRAINT fk_savings_goals_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS contact_messages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    phone VARCHAR(25) NULL,
    subject VARCHAR(150) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
