INSERT INTO users (name, email, password_hash, role)
VALUES ('Test User', 'test@example.com', 'test-placeholder', 'renter')
RETURNING id, email, role, is_email_verified;