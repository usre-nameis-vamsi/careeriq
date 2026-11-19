-- CareerIQ Database Phase 4.3 Migration: AI Job Intelligence & Market Discovery
-- Migration: V6__job_intelligence.sql
-- Target Database: careeriq_db (PostgreSQL)

-- 1. Extend Jobs table for Live Provider integration and Freshness Management
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS provider_name VARCHAR(100) DEFAULT 'MANUAL';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS external_job_id VARCHAR(255);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS canonical_url VARCHAR(1000);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS last_verified_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS expires_at TIMESTAMPTZ;
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS job_status VARCHAR(50) DEFAULT 'ACTIVE';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS work_arrangement VARCHAR(50) DEFAULT 'REMOTE';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS salary_min NUMERIC(12, 2);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS salary_max NUMERIC(12, 2);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS salary_currency VARCHAR(10) DEFAULT 'USD';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS normalized_description TEXT;
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS employer_logo_url VARCHAR(1000);

CREATE INDEX IF NOT EXISTS idx_jobs_provider_ext_id ON jobs (provider_name, external_job_id);
CREATE INDEX IF NOT EXISTS idx_jobs_last_verified ON jobs (last_verified_at);
CREATE INDEX IF NOT EXISTS idx_jobs_job_status ON jobs (job_status);

-- 2. Job Search History Table
CREATE TABLE IF NOT EXISTS job_search_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    query VARCHAR(255),
    location VARCHAR(255),
    work_arrangement VARCHAR(50),
    experience_level VARCHAR(50),
    provider_used VARCHAR(100),
    results_count INT DEFAULT 0,
    searched_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_job_search_history_user ON job_search_history (user_id, searched_at DESC);

-- 3. AI Job Match Analyses Table (Detailed Requirement-Level Breakdown)
CREATE TABLE IF NOT EXISTS job_match_analyses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    job_title VARCHAR(255) NOT NULL,
    company_name VARCHAR(255),
    overall_match_score INT NOT NULL,
    skills_match_score INT NOT NULL,
    experience_relevance_score INT NOT NULL,
    keyword_alignment_score INT NOT NULL,
    education_alignment_score INT NOT NULL,
    mandatory_coverage_score INT NOT NULL,
    preferred_coverage_score INT NOT NULL,
    score_explanation TEXT,
    requirements_breakdown_json TEXT,
    missing_skills_json TEXT,
    matching_skills_json TEXT,
    learning_recommendations_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_job_match_analyses_user ON job_match_analyses (user_id, resume_id, created_at DESC);

-- 4. Job Market Analytics Snapshots
CREATE TABLE IF NOT EXISTS job_market_snapshots (
    id BIGSERIAL PRIMARY KEY,
    provider_name VARCHAR(100) NOT NULL,
    sample_size INT NOT NULL,
    collection_period VARCHAR(100),
    top_languages_json TEXT,
    top_frameworks_json TEXT,
    top_databases_json TEXT,
    top_cloud_tools_json TEXT,
    top_ai_ml_tools_json TEXT,
    remote_percentage NUMERIC(5, 2),
    last_refreshed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_job_market_snapshots_refreshed ON job_market_snapshots (last_refreshed_at DESC);
