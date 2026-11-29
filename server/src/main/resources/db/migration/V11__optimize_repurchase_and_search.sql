ALTER TABLE food_records
    ADD COLUMN IF NOT EXISTS verdict VARCHAR(16) NOT NULL DEFAULT 'neutral',
    ADD COLUMN IF NOT EXISTS quick_tags TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP;

UPDATE food_records
SET verdict = CASE
        WHEN rating >= 4 THEN 'repurchase'
        WHEN rating <= 2 THEN 'avoid'
        ELSE 'neutral'
    END,
    updated_at = COALESCE(deleted_at, created_at, CURRENT_TIMESTAMP);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'ck_food_records_verdict'
    ) THEN
        ALTER TABLE food_records
            ADD CONSTRAINT ck_food_records_verdict
            CHECK (verdict IN ('repurchase', 'neutral', 'avoid'));
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_food_records_user_updated_at
    ON food_records (user_id, updated_at DESC);

CREATE INDEX IF NOT EXISTS idx_food_items_search_blob_trgm
    ON food_items
    USING gin (
        lower(
            name || ' ' || coalesce(brand, '') || ' ' || coalesce(alias, '') || ' ' || coalesce(search_keywords, '')
        ) gin_trgm_ops
    );
