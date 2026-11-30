CREATE TABLE equipment (
                           id uuid PRIMARY KEY,
                           user_id bigint NOT NULL,
                           title varchar(255) NOT NULL,
                           description varchar(255) NOT NULL,
                           price_per_day numeric NOT NULL,
                           category varchar(255) NOT NULL,
                           image_url varchar(255) NOT NULL,
                           status varchar(255) NOT NULL,
                           created_at timestamptz NOT NULL,
                           CONSTRAINT equipment_user_fk FOREIGN KEY (user_id) REFERENCES users (id)
);