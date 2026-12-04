-- Savings history and deadlines. All of this is app-side tracking only: no bank is involved.

ALTER TABLE savings_goal
    ADD COLUMN deadline DATE;

-- Every deposit and withdrawal is kept, so a mistake can be undone and the goal has a history.
CREATE TABLE savings_deposit (
    id         BIGSERIAL PRIMARY KEY,
    goal_id    BIGINT         NOT NULL REFERENCES savings_goal (id) ON DELETE CASCADE,
    amount     NUMERIC(13, 3) NOT NULL CHECK (amount > 0),
    type       VARCHAR(16)    NOT NULL CHECK (type IN ('DEPOSIT', 'WITHDRAW')),
    note       VARCHAR(200),
    created_at TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_savings_deposit_goal ON savings_deposit (goal_id, created_at DESC);
