-- =========================================================================
-- CareerIQ Phase 5.5: OTP-Based Password Recovery & OAuth2 Social Identity
-- Migration: V9__otp_and_oauth.sql
-- =========================================================================

-- 1. Extend Users table for OTP-based password recovery
ALTER TABLE users ADD COLUMN IF NOT EXISTS otp_hash VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS otp_expiry TIMESTAMPTZ;
ALTER TABLE users ADD COLUMN IF NOT EXISTS otp_attempts INT DEFAULT 0;
ALTER TABLE users ADD COLUMN IF NOT EXISTS otp_last_sent_at TIMESTAMPTZ;

-- 2. Extend Users table for OAuth2 social identity (Google, GitHub)
ALTER TABLE users ADD COLUMN IF NOT EXISTS auth_provider VARCHAR(50) DEFAULT 'LOCAL';
ALTER TABLE users ADD COLUMN IF NOT EXISTS provider_id VARCHAR(255);

-- 3. High-performance composite indexes for OAuth identity and OTP queries
CREATE INDEX IF NOT EXISTS idx_users_auth_provider ON users(auth_provider, provider_id);
CREATE INDEX IF NOT EXISTS idx_users_email_auth_provider ON users(email, auth_provider);
