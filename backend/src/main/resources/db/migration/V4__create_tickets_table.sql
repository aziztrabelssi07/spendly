
CREATE TABLE tickets (
                         id BIGSERIAL PRIMARY KEY,

                         user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,

                         image_path VARCHAR(500) NOT NULL,
                         original_filename VARCHAR(255) NOT NULL,
                         content_type VARCHAR(100) NOT NULL,
                         file_size BIGINT NOT NULL,

                         extracted_text TEXT,

                         extraction_status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS'
                             CHECK (extraction_status IN ('IN_PROGRESS', 'DONE', 'FAILED')),

                         created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_tickets_user_id ON tickets(user_id);
CREATE INDEX idx_tickets_created_at ON tickets(created_at);

