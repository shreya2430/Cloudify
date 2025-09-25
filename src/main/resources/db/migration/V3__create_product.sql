CREATE TABLE IF NOT EXISTS products (
                          id BIGSERIAL PRIMARY KEY,
                          name VARCHAR(255) NOT NULL,
                          description TEXT NOT NULL,
                          sku VARCHAR(255) NOT NULL UNIQUE,
                          manufacturer VARCHAR(255) NOT NULL,
                          quantity INTEGER NOT NULL CHECK (quantity >= 0 AND quantity <= 100),
                          date_added TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                          date_last_updated TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                          owner_user_id BIGINT NOT NULL,
                          FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_products_owner_user_id ON products(owner_user_id);
CREATE INDEX IF NOT EXISTS idx_products_sku ON products(sku);
CREATE INDEX IF NOT EXISTS idx_products_name ON products(name);