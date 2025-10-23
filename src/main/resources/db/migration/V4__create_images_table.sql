CREATE TABLE images (
                        id BIGSERIAL PRIMARY KEY,
                        product_id BIGINT NOT NULL,
                        user_id BIGINT NOT NULL,
                        file_name VARCHAR(255) NOT NULL,
                        s3_key VARCHAR(500) NOT NULL UNIQUE,
                        content_type VARCHAR(100) NOT NULL,
                        file_size BIGINT NOT NULL,
                        upload_date TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_images_product_id ON images(product_id);
CREATE INDEX idx_images_user_id ON images(user_id);