CREATE TABLE IF NOT EXISTS users(
                       id BIGSERIAL PRIMARY KEY,
                       first_name TEXT NOT NULL,
                       last_name TEXT NOT NULL,
                       password VARCHAR(60) NOT NULL,
                       username TEXT NOT NULL,
                       account_created TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                       account_updated TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_username ON users (username);