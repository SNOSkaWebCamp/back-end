ALTER TABLE orders
    DROP CONSTRAINT orders_status_check,
    ADD CONSTRAINT orders_status_check CHECK (
        status IN (
                   'PENDING', 'AWAITING_DEPOSIT', 'IN_RENT', 'COMPLETED',
                   'DISPUTED', 'REJECTED', 'CANCELLED'
            )
        );