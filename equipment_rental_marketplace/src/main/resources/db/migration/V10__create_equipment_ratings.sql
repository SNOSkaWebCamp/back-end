CREATE TABLE equipment_ratings (
    equipment_id uuid NOT NULL REFERENCES equipment(id),
    renter_id bigint NOT NULL REFERENCES users(id),
    score smallint NOT NULL CHECK (score BETWEEN 1 AND 5),
    PRIMARY KEY (equipment_id, renter_id)
);
