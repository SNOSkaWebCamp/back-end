CREATE TABLE equipment_additional_photos (
    equipment_id uuid NOT NULL REFERENCES equipment(id) ON DELETE CASCADE,
    position integer NOT NULL,
    image_url varchar(255) NOT NULL,
    PRIMARY KEY (equipment_id, position)
);
