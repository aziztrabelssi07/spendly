-- Sprint 5: budgets and alerts (B-01..B-03), long tickets in several parts (S-03, S-04, E-03),
-- and the reason why an analysis failed (E-07).

-- ---------------------------------------------------------------------------
-- Tickets: a long ticket stays a DRAFT until the user confirms that every part is captured
-- ---------------------------------------------------------------------------
DO $$
DECLARE c record;
BEGIN
    FOR c IN SELECT conname FROM pg_constraint
             WHERE conrelid = 'ticket'::regclass
               AND contype = 'c'
               AND pg_get_constraintdef(oid) LIKE '%extraction_status%'
    LOOP
        EXECUTE format('ALTER TABLE ticket DROP CONSTRAINT %I', c.conname);
    END LOOP;
END $$;

ALTER TABLE ticket ADD CONSTRAINT ticket_extraction_status_check
    CHECK (extraction_status IN ('DRAFT', 'IN_PROGRESS', 'DONE', 'FAILED'));

-- Why the last analysis failed (null when it did not): lets the app show the right message (E-07)
ALTER TABLE ticket ADD COLUMN failure_reason VARCHAR(20)
    CHECK (failure_reason IN ('UNREADABLE', 'AI_UNAVAILABLE', 'ERROR'));

-- Parts can be reordered and deleted: the (ticket, order) pair is only checked at commit,
-- so swapping two parts does not collide in the middle of the update.
ALTER TABLE receipt_image DROP CONSTRAINT uq_receipt_image_part;
ALTER TABLE receipt_image ADD CONSTRAINT uq_receipt_image_part
    UNIQUE (ticket_id, part_order) DEFERRABLE INITIALLY DEFERRED;

-- ---------------------------------------------------------------------------
-- Budgets: a threshold per category and period, in the user's currency at creation time
-- ---------------------------------------------------------------------------
CREATE TABLE budget (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category_id BIGINT         NOT NULL REFERENCES category (id),
    currency_id BIGINT         NOT NULL REFERENCES currency (id),
    period      VARCHAR(10)    NOT NULL CHECK (period IN ('WEEKLY', 'MONTHLY', 'YEARLY')),
    threshold   NUMERIC(13, 3) NOT NULL CHECK (threshold > 0),
    CONSTRAINT uq_budget_user_category_period UNIQUE (user_id, category_id, period)
);
CREATE INDEX idx_budget_user ON budget (user_id);

-- One alert per budget, per level and per period window: no spam when several expenses follow.
CREATE TABLE budget_alert (
    id           BIGSERIAL PRIMARY KEY,
    budget_id    BIGINT         NOT NULL REFERENCES budget (id) ON DELETE CASCADE,
    type         VARCHAR(20)    NOT NULL CHECK (type IN ('NEAR_THRESHOLD', 'EXCEEDED')),
    amount       NUMERIC(13, 3) NOT NULL,
    alert_date   DATE           NOT NULL,
    period_start DATE           NOT NULL,
    is_read      BOOLEAN        NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_budget_alert_window UNIQUE (budget_id, type, period_start)
);
CREATE INDEX idx_budget_alert_budget ON budget_alert (budget_id);
