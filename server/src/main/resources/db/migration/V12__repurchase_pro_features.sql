ALTER TABLE food_records
    DROP CONSTRAINT IF EXISTS ck_food_records_verdict;

ALTER TABLE food_records
    ADD CONSTRAINT ck_food_records_verdict
    CHECK (verdict IN ('repurchase', 'neutral', 'avoid', 'wishlist'));

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS recovery_code VARCHAR(16);

CREATE UNIQUE INDEX IF NOT EXISTS uk_users_recovery_code
    ON users (recovery_code)
    WHERE recovery_code IS NOT NULL;
