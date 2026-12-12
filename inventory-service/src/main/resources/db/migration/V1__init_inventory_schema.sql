CREATE TABLE inventory_items (
    sku_id VARCHAR(64) PRIMARY KEY,
    total_quantity INT NOT NULL CHECK (total_quantity >= 0),
    available_quantity INT NOT NULL CHECK (available_quantity >= 0),
    reserved_quantity INT NOT NULL CHECK (reserved_quantity >= 0),
    hold_ttl_seconds INT NOT NULL DEFAULT 300 CHECK (hold_ttl_seconds > 0),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_inventory_balance CHECK (available_quantity + reserved_quantity = total_quantity)
);

CREATE TABLE inventory_reservations (
    reservation_id VARCHAR(64) PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE,
    status VARCHAR(24) NOT NULL, -- RESERVED, COMMITTED, RELEASED, EXPIRED
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE inventory_reservation_items (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64) NOT NULL REFERENCES inventory_reservations(reservation_id) ON DELETE CASCADE,
    sku_id VARCHAR(64) NOT NULL REFERENCES inventory_items(sku_id),
    quantity INT NOT NULL CHECK (quantity > 0)
);

CREATE INDEX idx_reservations_status_expires ON inventory_reservations (status, expires_at);

CREATE TABLE outbox_events (
    event_id UUID PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    topic VARCHAR(128) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_inv_outbox_pending ON outbox_events (created_at) WHERE status = 'PENDING';