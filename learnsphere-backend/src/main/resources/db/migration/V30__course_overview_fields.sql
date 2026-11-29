-- Flyway Migration V30 (M-16): course overview fields and instructor headline (W8-10)
-- Rules: A-29, BR-28, spec v1.1 §11.3. Additive: existing LIVE courses stay valid (all optional).

ALTER TABLE courses ADD COLUMN IF NOT EXISTS subtitle VARCHAR(160);
ALTER TABLE courses ADD COLUMN IF NOT EXISTS level VARCHAR(20);
ALTER TABLE courses ADD CONSTRAINT courses_level_check
    CHECK (level IS NULL OR level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED', 'ALL_LEVELS'));
ALTER TABLE courses ADD COLUMN IF NOT EXISTS language VARCHAR(35) NOT NULL DEFAULT 'en';
ALTER TABLE courses ADD COLUMN IF NOT EXISTS learning_outcomes JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS requirements JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS target_audience JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS preview_content_id BIGINT;
ALTER TABLE courses ADD CONSTRAINT fk_courses_preview_content
    FOREIGN KEY (preview_content_id) REFERENCES course_content(content_id) ON DELETE SET NULL;
ALTER TABLE courses ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP;
UPDATE courses SET updated_at = created_at WHERE updated_at IS NULL;

ALTER TABLE users ADD COLUMN IF NOT EXISTS headline VARCHAR(120);
