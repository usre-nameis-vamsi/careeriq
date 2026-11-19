-- V7: Interview Quizzes, Subsection Progress, User Profile & Personalization Preferences

-- 1. Extend user_profiles with professional overview & social links
ALTER TABLE user_profiles
    ADD COLUMN IF NOT EXISTS headline VARCHAR(255),
    ADD COLUMN IF NOT EXISTS bio TEXT,
    ADD COLUMN IF NOT EXISTS linkedin_url VARCHAR(512),
    ADD COLUMN IF NOT EXISTS github_url VARCHAR(512),
    ADD COLUMN IF NOT EXISTS portfolio_url VARCHAR(512),
    ADD COLUMN IF NOT EXISTS website_url VARCHAR(512);

-- 2. User Personalization Preferences
CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    theme VARCHAR(32) NOT NULL DEFAULT 'DARK',
    accent_color VARCHAR(32) DEFAULT 'PURPLE',
    font_size VARCHAR(16) DEFAULT 'MEDIUM',
    sidebar_collapsed BOOLEAN DEFAULT FALSE,
    reduced_motion BOOLEAN DEFAULT FALSE,
    high_contrast BOOLEAN DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_user_preferences_user ON user_preferences(user_id);

-- 3. User Subsection Learning & Quiz Completion Progress
CREATE TABLE IF NOT EXISTS user_subsection_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category VARCHAR(64) NOT NULL,
    subsection_id VARCHAR(128) NOT NULL,
    subsection_title VARCHAR(255) NOT NULL,
    learning_completed BOOLEAN NOT NULL DEFAULT FALSE,
    learning_completed_at TIMESTAMP WITH TIME ZONE,
    quiz_completed BOOLEAN NOT NULL DEFAULT FALSE,
    quiz_completed_at TIMESTAMP WITH TIME ZONE,
    best_quiz_score INTEGER DEFAULT 0,
    attempts_count INTEGER DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_cat_subsection UNIQUE (user_id, category, subsection_id)
);

CREATE INDEX IF NOT EXISTS idx_user_subsec_prog_user_cat ON user_subsection_progress(user_id, category);

-- 4. Quiz Attempts
CREATE TABLE IF NOT EXISTS quiz_attempts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category VARCHAR(64) NOT NULL,
    subsection_id VARCHAR(128) NOT NULL,
    subsection_title VARCHAR(255) NOT NULL,
    difficulty VARCHAR(32) NOT NULL,
    attempt_number INTEGER NOT NULL DEFAULT 1,
    total_questions INTEGER NOT NULL,
    correct_answers INTEGER NOT NULL DEFAULT 0,
    score_percentage INTEGER NOT NULL DEFAULT 0,
    passed BOOLEAN NOT NULL DEFAULT FALSE,
    time_spent_seconds INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submitted_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_quiz_attempts_user_subsec ON quiz_attempts(user_id, category, subsection_id);
CREATE INDEX IF NOT EXISTS idx_quiz_attempts_user ON quiz_attempts(user_id);

-- 5. Individual Question Answers inside a Quiz Attempt
CREATE TABLE IF NOT EXISTS quiz_attempt_answers (
    id BIGSERIAL PRIMARY KEY,
    attempt_id BIGINT NOT NULL REFERENCES quiz_attempts(id) ON DELETE CASCADE,
    question_index INTEGER NOT NULL,
    question_text TEXT NOT NULL,
    option_a TEXT NOT NULL,
    option_b TEXT NOT NULL,
    option_c TEXT NOT NULL,
    option_d TEXT NOT NULL,
    correct_option VARCHAR(4) NOT NULL,
    selected_option VARCHAR(4),
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    explanation TEXT,
    answered_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_quiz_answers_attempt ON quiz_attempt_answers(attempt_id);
