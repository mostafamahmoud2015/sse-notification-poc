-- PostgreSQL is the source of truth for notifications. event_key identifies one logical
-- notification per recipient so concurrent app servers cannot persist duplicates.
-- Pattern examples: REQUEST_APPROVED_{requestId}_{recipientId}, CASE_REJECTED_{caseId}_{recipientId}

CREATE TABLE IF NOT EXISTS notification (
    id              BIGSERIAL PRIMARY KEY,
    -- Idempotency / business key: one row per (logical event, recipient).
    event_key       VARCHAR(255) NOT NULL,
    recipient_id    BIGINT       NOT NULL,
    title           VARCHAR(512) NOT NULL,
    message         TEXT         NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    reference_type  VARCHAR(64),
    reference_id    BIGINT,
    is_read         BOOLEAN      NOT NULL DEFAULT FALSE
);

-- Enforces DB-level deduplication across instances (INSERT ... ON CONFLICT DO NOTHING).
CREATE UNIQUE INDEX IF NOT EXISTS uq_notification_event_key ON notification (event_key);

-- Typical inbox queries: by recipient, filter unread, sort by newest first.
CREATE INDEX IF NOT EXISTS idx_notification_recipient_read_created
    ON notification (recipient_id, is_read, created_at DESC);

COMMENT ON COLUMN notification.event_key IS 'Unique per recipient business event; prevents duplicate rows under multi-instance load';
