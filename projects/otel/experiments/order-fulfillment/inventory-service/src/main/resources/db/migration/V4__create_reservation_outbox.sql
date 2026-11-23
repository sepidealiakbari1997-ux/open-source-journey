CREATE TABLE reservation_outbox (
    order_id UUID PRIMARY KEY,
    CONSTRAINT reservation_outbox_decision_fk
        FOREIGN KEY (order_id) REFERENCES reservation_decision (order_id)
);
