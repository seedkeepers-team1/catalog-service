CREATE TABLE inventory_allocation (
    order_id     UUID PRIMARY KEY,
    lot_id       BIGINT       NOT NULL REFERENCES lot (id),
    member_id    VARCHAR(255) NOT NULL,
    packets      INTEGER      NOT NULL CHECK (packets > 0),
    allocated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);