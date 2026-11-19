-- =========================================================================
-- CareerIQ Phase 4.3.10: Interview Difficulty-Based Progress Isolation
-- =========================================================================

-- Add difficulty column to user_subsection_progress to isolate progress across Entry, Mid, and Senior levels
ALTER TABLE user_subsection_progress ADD COLUMN IF NOT EXISTS difficulty VARCHAR(32) NOT NULL DEFAULT 'Mid';

-- Create index on user_id, category, difficulty for high-performance level progress lookups
CREATE INDEX IF NOT EXISTS idx_user_subsec_prog_cat_diff ON user_subsection_progress(user_id, category, difficulty);
