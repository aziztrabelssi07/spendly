CREATE TABLE expense (
                         id           BIGSERIAL PRIMARY KEY,
                         user_id      BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                         ticket_id    BIGINT        UNIQUE REFERENCES ticket (id) ON DELETE SET NULL,
                         merchant     VARCHAR(255),
                         expense_date DATE,
                         total_amount NUMERIC(13, 3),
                         tax_amount   NUMERIC(13, 3),
                         currency_id  BIGINT        REFERENCES currency (id),
                         status       VARCHAR(20)   NOT NULL CHECK (status IN ('PENDING', 'VALIDATED')),
                         inconsistent BOOLEAN       NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_expense_user_date ON expense (user_id, expense_date DESC);

CREATE TABLE expense_item (
                              id         BIGSERIAL PRIMARY KEY,
                              expense_id BIGINT        NOT NULL REFERENCES expense (id) ON DELETE CASCADE,
                              name       VARCHAR(255)  NOT NULL,
                              quantity   INT           NOT NULL DEFAULT 1 CHECK (quantity > 0),
                              price      NUMERIC(13, 3)
);