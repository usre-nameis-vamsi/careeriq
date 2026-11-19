-- ============================================================================
-- CareerIQ Phase 3.5 Migration: Auth Enhancement & Multi-User Data Isolation
-- ============================================================================

-- 1. Extend Users table for mobile authentication and password recovery
ALTER TABLE users ADD COLUMN IF NOT EXISTS mobile_number VARCHAR(30);
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_password_token VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token_expiry TIMESTAMPTZ;

-- Add unique constraint on mobile_number if not already present
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'uk_users_mobile_number'
    ) THEN
        ALTER TABLE users ADD CONSTRAINT uk_users_mobile_number UNIQUE (mobile_number);
    END IF;
END $$;

-- 2. Performance indexes for high-speed authentication and per-user queries
CREATE INDEX IF NOT EXISTS idx_users_email_lower ON users (LOWER(email));
CREATE INDEX IF NOT EXISTS idx_users_mobile_number ON users (mobile_number);
CREATE INDEX IF NOT EXISTS idx_users_reset_token ON users (reset_password_token);

-- 3. Composite and foreign key indexes for data isolation
CREATE INDEX IF NOT EXISTS idx_resumes_user_id ON resumes (user_id);
CREATE INDEX IF NOT EXISTS idx_applications_user_stage ON applications (user_id, current_stage);
CREATE INDEX IF NOT EXISTS idx_applications_user_company ON applications (user_id, company_name);
CREATE INDEX IF NOT EXISTS idx_match_analyses_user_id ON match_analyses (user_id);
CREATE INDEX IF NOT EXISTS idx_saved_jobs_user_id ON saved_jobs (user_id);
CREATE INDEX IF NOT EXISTS idx_jobs_user_id ON jobs (user_id);
