-- =============================================================================
-- CareerIQ Database Reference Schema (PostgreSQL)
-- Database Target: careeriq_db
-- Encoding: UTF-8
-- Migration Executable Location: backend/src/main/resources/db/migration/V1__initial_schema.sql
-- Note: Do NOT store database passwords in this file or any source files.
-- =============================================================================

-- Ensure schema public exists
CREATE SCHEMA IF NOT EXISTS public;

-- -----------------------------------------------------------------------------
-- 1. Table: users
-- Description: Core account identity and authentication record
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    full_name VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE users IS 'User account records and access roles';
COMMENT ON COLUMN users.id IS 'Primary key identifier for user account';
COMMENT ON COLUMN users.email IS 'Unique email address used for login and notifications';
COMMENT ON COLUMN users.full_name IS 'Full legal or display name';
COMMENT ON COLUMN users.role IS 'Authorization role: e.g. USER, ADMIN, RECRUITER';
COMMENT ON COLUMN users.created_at IS 'UTC timestamp of account registration';
COMMENT ON COLUMN users.updated_at IS 'UTC timestamp of last account update';

-- -----------------------------------------------------------------------------
-- 2. Table: user_profiles
-- Description: Extended professional profile, target roles, and career data
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    current_job_role VARCHAR(255),
    target_role VARCHAR(255),
    years_of_experience INT DEFAULT 0,
    skills TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_profile_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE
);

COMMENT ON TABLE user_profiles IS 'Candidate career preferences, target roles, and skillset';
COMMENT ON COLUMN user_profiles.user_id IS 'One-to-one foreign key referencing users.id';
COMMENT ON COLUMN user_profiles.current_job_role IS 'Current professional title (renamed from reserved keyword current_role)';
COMMENT ON COLUMN user_profiles.target_role IS 'Desired target job title / seniority';
COMMENT ON COLUMN user_profiles.years_of_experience IS 'Total cumulative years in professional practice';
COMMENT ON COLUMN user_profiles.skills IS 'Comma-separated or structured list of verified candidate skills';

-- -----------------------------------------------------------------------------
-- 3. Table: resumes
-- Description: Saved resumes, candidate metadata, file storage pointers, and ATS extracted text
-- -----------------------------------------------------------------------------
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

COMMENT ON TABLE resumes IS 'Candidate resumes, uploaded documents, and parsed text';
COMMENT ON COLUMN resumes.id IS 'Primary key identifier for resume';
COMMENT ON COLUMN resumes.title IS 'Descriptive title or label for this resume version';
COMMENT ON COLUMN resumes.candidate_name IS 'Full candidate name';
COMMENT ON COLUMN resumes.candidate_email IS 'Contact email address';
COMMENT ON COLUMN resumes.candidate_phone IS 'Optional contact telephone number';
COMMENT ON COLUMN resumes.target_role IS 'Target job title for resume optimization';
COMMENT ON COLUMN resumes.summary IS 'Professional summary or highlights';
COMMENT ON COLUMN resumes.skills IS 'Comma-separated core skills';
COMMENT ON COLUMN resumes.experience_years IS 'Years of professional experience';
COMMENT ON COLUMN resumes.education IS 'Highest degree or educational institution';
COMMENT ON COLUMN resumes.file_storage_name IS 'Unique sanitized file storage identifier on disk';
COMMENT ON COLUMN resumes.file_original_name IS 'Original filename uploaded by candidate';
COMMENT ON COLUMN resumes.file_content_type IS 'MIME type (PDF or DOCX)';
COMMENT ON COLUMN resumes.file_size_bytes IS 'File size in bytes';
COMMENT ON COLUMN resumes.extraction_status IS 'Text extraction status: PENDING, COMPLETED, or FAILED';
COMMENT ON COLUMN resumes.extracted_text IS 'Full text extracted from PDF/DOCX for Phase 3 ATS matching';
COMMENT ON COLUMN resumes.extraction_error IS 'Extraction failure details or OCR recommendation';
COMMENT ON COLUMN resumes.created_at IS 'UTC timestamp when record was registered';
COMMENT ON COLUMN resumes.updated_at IS 'UTC timestamp when record or file was last updated';

-- -----------------------------------------------------------------------------
-- 4. Indexes for Performance Optimization
-- -----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);
CREATE INDEX IF NOT EXISTS idx_user_profiles_user_id ON user_profiles(user_id);
CREATE INDEX IF NOT EXISTS idx_resumes_candidate_email ON resumes(candidate_email);
CREATE INDEX IF NOT EXISTS idx_resumes_target_role ON resumes(target_role);
CREATE INDEX IF NOT EXISTS idx_resumes_extraction_status ON resumes(extraction_status);
CREATE INDEX IF NOT EXISTS idx_resumes_created_at ON resumes(created_at DESC);

-- -----------------------------------------------------------------------------
-- 4. Phase 3 Additions: jobs, saved_jobs, match_analyses, applications, interview_questions
-- -----------------------------------------------------------------------------
ALTER TABLE users ADD COLUMN IF NOT EXISTS password VARCHAR(255);
ALTER TABLE resumes ADD COLUMN IF NOT EXISTS user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;

CREATE TABLE IF NOT EXISTS jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    title VARCHAR(255) NOT NULL,
    company VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    required_skills TEXT,
    preferred_skills TEXT,
    location VARCHAR(255),
    employment_type VARCHAR(100) DEFAULT 'Full-time',
    experience_level VARCHAR(100) DEFAULT 'Mid-Senior',
    salary_range VARCHAR(100),
    application_url VARCHAR(500),
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    match_score INT DEFAULT 85,
    posted_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS saved_jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    saved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saved_jobs_user_job UNIQUE (user_id, job_id)
);

CREATE TABLE IF NOT EXISTS match_analyses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    resume_id BIGINT REFERENCES resumes(id) ON DELETE SET NULL,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    job_title VARCHAR(255) NOT NULL,
    company_name VARCHAR(255),
    job_description TEXT NOT NULL,
    resume_content TEXT NOT NULL,
    overall_score INT NOT NULL,
    technical_score INT NOT NULL,
    keyword_score INT NOT NULL,
    experience_score INT NOT NULL,
    matched_skills TEXT,
    missing_skills TEXT,
    missing_keywords TEXT,
    strengths TEXT,
    weaknesses TEXT,
    recommendations TEXT,
    suggested_bullets TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS applications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    resume_id BIGINT REFERENCES resumes(id) ON DELETE SET NULL,
    company_name VARCHAR(255) NOT NULL,
    job_title VARCHAR(255) NOT NULL,
    job_url VARCHAR(500),
    current_stage VARCHAR(50) NOT NULL DEFAULT 'APPLIED',
    application_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expected_salary VARCHAR(100),
    recruiter_contact VARCHAR(255),
    notes TEXT,
    next_follow_up_date DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS application_history (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    from_stage VARCHAR(50),
    to_stage VARCHAR(50) NOT NULL,
    note TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS interview_questions (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(100) NOT NULL,
    difficulty VARCHAR(50) NOT NULL,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    explanation TEXT,
    code_snippet TEXT,
    key_points TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bookmarked_questions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES interview_questions(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_bookmarked_user_question UNIQUE (user_id, question_id)
);

CREATE TABLE IF NOT EXISTS user_interview_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES interview_questions(id) ON DELETE CASCADE,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    last_reviewed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_interview_progress UNIQUE (user_id, question_id)
);

-- -----------------------------------------------------------------------------
-- Phase 3.5: User Authentication Enhancement & Data Isolation Indexes
-- Migration Executable: V4__phase3_5_auth_and_user_isolation.sql
-- -----------------------------------------------------------------------------
ALTER TABLE users ADD COLUMN IF NOT EXISTS mobile_number VARCHAR(30) UNIQUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_password_token VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token_expiry TIMESTAMPTZ;

CREATE INDEX IF NOT EXISTS idx_users_email_lower ON users (LOWER(email));
CREATE INDEX IF NOT EXISTS idx_users_mobile_number ON users (mobile_number);
CREATE INDEX IF NOT EXISTS idx_users_reset_token ON users (reset_password_token);
CREATE INDEX IF NOT EXISTS idx_resumes_user_id ON resumes (user_id);
CREATE INDEX IF NOT EXISTS idx_applications_user_stage ON applications (user_id, current_stage);
CREATE INDEX IF NOT EXISTS idx_applications_user_company ON applications (user_id, company_name);
CREATE INDEX IF NOT EXISTS idx_match_analyses_user_id ON match_analyses (user_id);
CREATE INDEX IF NOT EXISTS idx_saved_jobs_user_id ON saved_jobs (user_id);
CREATE INDEX IF NOT EXISTS idx_jobs_user_id ON jobs (user_id);
