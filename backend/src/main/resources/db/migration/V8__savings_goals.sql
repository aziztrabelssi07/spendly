-- Savings goals: manual tracking only. No bank account or real transfer is involved.
CREATE TABLE savings_goal (
    id            BIGSERIAL PRIMARY KEY,
    user_id       BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name          VARCHAR(120)   NOT NULL,
    currency_id   BIGINT         NOT NULL REFERENCES currency (id),
    target_amount NUMERIC(13, 3) NOT NULL CHECK (target_amount > 0),
    saved_amount  NUMERIC(13, 3) NOT NULL DEFAULT 0 CHECK (saved_amount >= 0),
    created_at    DATE           NOT NULL DEFAULT CURRENT_DATE
);
CREATE INDEX idx_savings_goal_user ON savings_goal (user_id);
