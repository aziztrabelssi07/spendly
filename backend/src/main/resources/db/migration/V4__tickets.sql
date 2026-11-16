CREATE TABLE ticket (
                        id                BIGSERIAL PRIMARY KEY,
                        user_id           BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
                        scan_date         TIMESTAMPTZ NOT NULL DEFAULT now(),
                        ocr_text          TEXT,
                        extraction_status VARCHAR(20) NOT NULL
                            CHECK (extraction_status IN ('IN_PROGRESS', 'DONE', 'FAILED'))
);
CREATE INDEX idx_ticket_user_scan_date ON ticket (user_id, scan_date DESC);

CREATE TABLE receipt_image (
                               id         BIGSERIAL PRIMARY KEY,
                               ticket_id  BIGINT       NOT NULL REFERENCES ticket (id) ON DELETE CASCADE,
                               file_path  VARCHAR(500) NOT NULL,
                               part_order INT          NOT NULL DEFAULT 1,
                               CONSTRAINT uq_receipt_image_part UNIQUE (ticket_id, part_order)
);