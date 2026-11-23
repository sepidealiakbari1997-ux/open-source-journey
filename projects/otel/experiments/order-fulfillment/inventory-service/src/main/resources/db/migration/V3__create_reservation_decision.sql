CREATE TABLE reservation_decision (
    order_id UUID PRIMARY KEY,
    sku VARCHAR(100) NOT NULL,
    quantity BIGINT NOT NULL,
    status VARCHAR(255) NOT NULL,
    rejection_reason VARCHAR(255),
    CONSTRAINT reservation_quantity_positive CHECK (quantity > 0),
    CONSTRAINT reservation_status_valid CHECK (status IN ('RESERVED', 'REJECTED')),
    CONSTRAINT reservation_rejection_reason_valid CHECK (
        rejection_reason IN ('INSUFFICIENT_STOCK', 'UNKNOWN_SKU')
    ),
    CONSTRAINT reservation_rejection_reason_consistent CHECK (
        (status = 'RESERVED' AND rejection_reason IS NULL)
        OR (status = 'REJECTED' AND rejection_reason IS NOT NULL)
    )
);
