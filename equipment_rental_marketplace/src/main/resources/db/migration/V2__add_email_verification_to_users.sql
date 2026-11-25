ALTER TABLE users
    ADD COLUMN is_email_verified boolean NOT NULL DEFAULT false,
    ADD COLUMN verification_token text,
    ADD COLUMN verification_token_expires_at timestamptz;