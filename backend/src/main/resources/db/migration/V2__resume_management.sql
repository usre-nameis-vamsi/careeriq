-- CareerIQ Database Migration
-- Migration: V2__resume_management.sql
-- Target Database: careeriq_db (PostgreSQL)

CREATE TABLE IF NOT EXISTS resumes (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    candidate_name VARCHAR(255) NOT NULL,
    candidate_email VARCHAR(255) NOT NULL,
    candidate_phone VARCHAR(50),
    target_role VARCHAR(255) NOT NULL,
    summary TEXT,
    skills TEXT NOT NULL,
    experience_years INT NOT NULL DEFAULT 0,
    education VARCHAR(255),
    file_storage_name VARCHAR(255),
    file_original_name VARCHAR(255),
    file_content_type VARCHAR(100),
    file_size_bytes BIGINT,
    extraction_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    extracted_text TEXT,
    extraction_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_resumes_candidate_email ON resumes(candidate_email);
CREATE INDEX IF NOT EXISTS idx_resumes_target_role ON resumes(target_role);
CREATE INDEX IF NOT EXISTS idx_resumes_extraction_status ON resumes(extraction_status);
CREATE INDEX IF NOT EXISTS idx_resumes_created_at ON resumes(created_at DESC);
