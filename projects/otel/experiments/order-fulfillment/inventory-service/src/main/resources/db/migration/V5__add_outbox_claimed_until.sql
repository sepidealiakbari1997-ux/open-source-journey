ALTER TABLE reservation_outbox
    ADD COLUMN claimed_until TIMESTAMP WITH TIME ZONE;
