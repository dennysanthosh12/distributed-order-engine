CREATE TABLE IF NOT EXISTS processed_events (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

ALTER TABLE orders
    ADD COLUMN IF NOT EXISTS reservation_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS payment_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS payment_method_token VARCHAR(128);