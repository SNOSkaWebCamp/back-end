CREATE TABLE orders (
                        id uuid PRIMARY KEY,
                        equipment_id uuid NOT NULL,
                        renter_id bigint NOT NULL,
                        start_date date NOT NULL,
                        end_date date NOT NULL,
                        total_price numeric NOT NULL,
                        status varchar(255) NOT NULL,
                        dispute_reason text,
                        created_at timestamptz NOT NULL,
                        updated_at timestamptz NOT NULL,

                        CONSTRAINT orders_equipment_fk
                            FOREIGN KEY (equipment_id) REFERENCES equipment (id),
                        CONSTRAINT orders_renter_fk
                            FOREIGN KEY (renter_id) REFERENCES users (id),
                        CONSTRAINT orders_dates_check
                            CHECK (end_date >= start_date),
                        CONSTRAINT orders_total_price_check
                            CHECK (total_price >= 0),
                        CONSTRAINT orders_status_check
                            CHECK (status IN ('PENDING', 'AWAITING_DEPOSIT', 'IN_RENT', 'COMPLETED', 'DISPUTED'))
);