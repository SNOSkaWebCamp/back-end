CREATE UNIQUE INDEX users_verification_token_uq
    ON users (verification_token)
    WHERE verification_token IS NOT NULL;