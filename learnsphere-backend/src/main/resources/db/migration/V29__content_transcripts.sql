-- Flyway Migration V29: teacher-provided lecture transcripts (W8-04)
-- Rules: A-05 (CourseContent is canonical), spec §6. One transcript per content item; it replaces
-- the old hard-coded transcript endpoint. Decided with the user 2026-11-29.

CREATE TABLE IF NOT EXISTS content_transcripts (
    content_id BIGINT PRIMARY KEY,
    transcript_text TEXT NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by BIGINT,
    CONSTRAINT fk_content_transcript_content FOREIGN KEY (content_id) REFERENCES course_content(content_id) ON DELETE CASCADE,
    CONSTRAINT fk_content_transcript_user FOREIGN KEY (updated_by) REFERENCES users(user_id) ON DELETE SET NULL
);
