-- Add email verification fields to users table
ALTER TABLE users
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN verification_token VARCHAR(255),
    ADD COLUMN token_expiry TIMESTAMPTZ;

-- Create index on verification token for faster lookups
CREATE INDEX IF NOT EXISTS idx_verification_token ON users(verification_token);

-- Update existing users to have email_verified = false (already default, but explicit)
UPDATE users SET email_verified = FALSE WHERE email_verified IS NULL;