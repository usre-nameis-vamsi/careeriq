-- CareerIQ Database Phase 4.2 Migration: Resume Intelligence & ATS Scoring
-- Migration: V5__resume_intelligence.sql
-- Target Database: careeriq_db (PostgreSQL)

-- 1. Resume Analyses Table
CREATE TABLE IF NOT EXISTS resume_analyses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    target_role VARCHAR(255),
    job_title VARCHAR(255),
    job_description TEXT,
    analysis_mode VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    overall_ats_score INT NOT NULL DEFAULT 0,
    structure_score INT NOT NULL DEFAULT 0,
    skills_score INT NOT NULL DEFAULT 0,
    keyword_score INT NOT NULL DEFAULT 0,
    experience_score INT NOT NULL DEFAULT 0,
    education_score INT NOT NULL DEFAULT 0,
    content_clarity_score INT NOT NULL DEFAULT 0,
    scoring_version VARCHAR(20) NOT NULL DEFAULT '1.0.0',
    structured_data TEXT,
    findings_json TEXT,
    skills_breakdown_json TEXT,
    skill_gaps_json TEXT,
    strengths TEXT,
    improvements TEXT,
    ats_summary TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_resume_analyses_user_resume ON resume_analyses(user_id, resume_id);
CREATE INDEX IF NOT EXISTS idx_resume_analyses_resume_created ON resume_analyses(resume_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_resume_analyses_created_at ON resume_analyses(created_at DESC);

-- 2. Resume Optimization Suggestions Table
CREATE TABLE IF NOT EXISTS resume_optimizations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    analysis_id BIGINT REFERENCES resume_analyses(id) ON DELETE SET NULL,
    section_name VARCHAR(100) NOT NULL,
    original_text TEXT NOT NULL,
    suggested_text TEXT NOT NULL,
    reason_for_change TEXT,
    keywords_improved TEXT,
    evidence_status VARCHAR(50) NOT NULL DEFAULT 'PRESERVED',
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_resume_optimizations_resume_status ON resume_optimizations(resume_id, status);
CREATE INDEX IF NOT EXISTS idx_resume_optimizations_user_id ON resume_optimizations(user_id);
CREATE INDEX IF NOT EXISTS idx_resume_optimizations_analysis_id ON resume_optimizations(analysis_id);
