# CareerIQ — Phase 4.3: AI Job Intelligence, Live Job Market Integration & Smart Matching

## 1. Executive Summary & Architectural Purpose

Phase 4.3 transforms CareerIQ into a production-grade **AI Job Intelligence, Live Discovery, and Match Analysis Platform**. The system integrates live external job provider feeds, extracts structured requirements using Google Gemini AI, audits candidate resumes against verified vacancy qualifications using a 5-dimension deterministic formula, and analyzes aggregate employer skill demand in real time.

### Core Principles
- **No Mock or Simulated Job Data**: Job listings are retrieved live from verified external job providers. Remotive's official public API is active and verified; Adzuna provides structured diagnostics when API keys are not supplied.
- **Explainable, Evidence-Based Matching**: Match scores are computed using a deterministic 5-dimension formula totaling 100%. Every qualification has supporting evidence cited directly from the candidate's resume.
- **Critical Absence Reporting**: Unmatched qualifications are explicitly classified as `"NOT_FOUND_IN_RESUME"`, never declaring a candidate unconditionally unqualified.
- **Data Freshness & Deduplication**: Positions are evaluated for freshness (`ACTIVE`, `STALE`, `EXPIRED`) with canonical URL normalization to avoid duplicate postings across searches.
- **Transparent Market Analytics**: Employer skill demand displays exact sample sizes and provider attribution with explicit authenticity notices.

---

## 2. Technical Stack & Component Architecture

### Backend (Spring Boot 3.3.5 / Java 21 LTS)
- **Framework**: Spring Boot 3.3.5, Spring Web, Spring Data JPA, Spring Security with JWT
- **Database**: PostgreSQL 16 (`careeriq_db`) with Flyway migration `V6__job_intelligence.sql`
- **AI Core**: Official Google Gemini Flash (`gemini-2.5-flash` / `gemini-1.5-flash`) via `GeminiService` and `AiService`
- **HTTP Clients**: Spring `RestClient` with configured timeouts and caching
- **Taxonomy Engine**: Canonical dictionary with 60+ technologies across 5 categories

### Frontend (Angular 21)
- **Framework**: Standalone Components, TypeScript 5.5+, Reactive Forms
- **UI Architecture**: Tabbed workspace (Live Job Discovery, AI Resume Matching, Smart Recommendations, Live Market Intelligence, Saved Jobs)
- **Visual Design**: Dark glassmorphic theme with responsive grids, score gauges, evidence audit tables, and provider diagnostic modals

---

## 3. Database Schema & Flyway Migration (`V6__job_intelligence.sql`)

Flyway migration `V6__job_intelligence.sql` expands the `jobs` schema and introduces three dedicated audit and tracking tables:

### 1. `jobs` Table Enhancements
```sql
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS provider_name VARCHAR(50) DEFAULT 'MANUAL';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS external_job_id VARCHAR(255);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS canonical_url VARCHAR(1000);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS last_verified_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS job_status VARCHAR(50) DEFAULT 'ACTIVE';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS work_arrangement VARCHAR(50) DEFAULT 'HYBRID';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS salary_min NUMERIC(12, 2);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS salary_max NUMERIC(12, 2);
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS salary_currency VARCHAR(10) DEFAULT 'USD';
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS normalized_description TEXT;
ALTER TABLE jobs ADD COLUMN IF NOT EXISTS employer_logo_url VARCHAR(1000);
```

### 2. `job_search_history` Table
Tracks user search queries, filter criteria, and result counts for fast recall:
```sql
CREATE TABLE IF NOT EXISTS job_search_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    query VARCHAR(255),
    location VARCHAR(255),
    work_arrangement VARCHAR(50),
    experience_level VARCHAR(50),
    provider_used VARCHAR(50),
    results_count INTEGER NOT NULL DEFAULT 0,
    searched_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 3. `job_match_analyses` Table
Persists full dimensional match breakdowns and requirement-by-requirement audit trails:
```sql
CREATE TABLE IF NOT EXISTS job_match_analyses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    job_title VARCHAR(255) NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    overall_match_score INTEGER NOT NULL,
    skills_match_score INTEGER NOT NULL,
    experience_relevance_score INTEGER NOT NULL,
    keyword_alignment_score INTEGER NOT NULL,
    education_alignment_score INTEGER NOT NULL,
    mandatory_coverage_score INTEGER NOT NULL,
    score_explanation TEXT,
    requirements_json JSONB,
    matching_skills_json JSONB,
    missing_skills_json JSONB,
    recommendations_json JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### 4. `job_market_snapshots` Table
Caches periodic market demand rollups to ensure fast page loads and avoid provider rate limits:
```sql
CREATE TABLE IF NOT EXISTS job_market_snapshots (
    id BIGSERIAL PRIMARY KEY,
    sample_size INTEGER NOT NULL,
    provider_sources VARCHAR(255),
    collection_period VARCHAR(100),
    remote_percentage INTEGER NOT NULL DEFAULT 0,
    top_languages_json JSONB,
    top_frameworks_json JSONB,
    top_databases_json JSONB,
    top_cloud_tools_json JSONB,
    top_ai_ml_tools_json JSONB,
    disclaimer TEXT,
    captured_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

---

## 4. Live Job Provider Architecture

CareerIQ employs a provider-agnostic strategy pattern managed by `JobProviderRegistry`:

```
                       ┌──────────────────────┐
                       │  JobProviderRegistry │
                       └──────────┬───────────┘
            ┌─────────────────────┼─────────────────────┐
            │                     │                     │
            ▼                     ▼                     ▼
┌───────────────────────┐ ┌───────────────┐ ┌──────────────────────┐
│  RemotiveJobProvider  │ │ AdzunaJob...  │ │ LocalDatabaseJob...  │
│ (Live REST API Feed)  │ │ (Diagnostics) │ │ (PostgreSQL Cache)   │
└───────────────────────┘ └───────────────┘ └──────────────────────┘
```

### 1. Remotive Provider (`RemotiveJobProvider`)
- **API Endpoint**: `https://remotive.com/api/remote-jobs`
- **Authentication**: None required (public official feed).
- **Features**: Live developer, DevOps, data, and QA listings from verified global companies.
- **Optimization**: Cached in-memory with a 15-minute TTL to reduce outbound bandwidth and protect provider rate limits.
- **Normalization**: Strips HTML tags, standardizes salary currencies, categorizes work arrangements, and maps skills into CareerIQ taxonomy.

### 2. Adzuna Provider (`AdzunaJobProvider`)
- **API Endpoint**: `https://api.adzuna.com/v1/api/jobs/{country}/search/{page}`
- **Authentication**: `ADZUNA_APP_ID` and `ADZUNA_APP_KEY`.
- **Diagnostics**: When credentials are not supplied, cleanly reports `NOT_CONFIGURED` via the `/providers/status` endpoint with links to register at `https://developer.adzuna.com/`. Never generates fabricated results.

### 3. Local Database Provider (`LocalDatabaseJobProvider`)
- Queries user-created and saved postings within PostgreSQL with case-insensitive ILIKE filters across title, company, and description.

### 4. Freshness and Deduplication Engine (`JobFreshnessService`)
- Evaluates vacancy staleness based on configurable thresholds (`app.jobs.freshness.stale-after-days=14`, `expired-after-days=30`).
- Generates canonical URLs to prevent duplication across different search queries.

---

## 5. AI Job Description Intelligence (`JobDescriptionParserService`)

When an external job posting is selected or a user pastes an ad-hoc job description:
1. **Prompt Injection Defense**: Sanitizes inputs by rejecting meta-prompt injection vectors and truncating excessively long texts.
2. **Gemini AI Structured Extraction**: Uses Google Gemini Flash to parse the raw text into structured JSON containing:
   - `jobTitle`, `company`, `location`, `workArrangement`, `employmentType`
   - `experienceMinYears`, `experiencePreferredYears`
   - `requiredSkills` (Mandatory qualifications)
   - `preferredSkills` (Nice-to-have qualifications)
   - `responsibilities` (Core day-to-day duties)
   - `educationRequirements`, `certifications`, `toolsAndPlatforms`
3. **Deterministic Fallback**: If Gemini is offline or rate-limited, a regex and keyword-based taxonomy extractor parses the description without interrupting the user workflow.

---

## 6. Intelligent 5-Dimension Resume-to-Job Matching Formula

The overall match score is computed as a deterministic weighted sum of 5 distinct dimensions:

$$\text{Overall Match Score} = (\text{Skills} \times 0.35) + (\text{Experience} \times 0.25) + (\text{Keywords} \times 0.20) + (\text{Education} \times 0.10) + (\text{Mandatory} \times 0.10)$$

| Dimension | Weight | Heuristic / Formula |
|---|---|---|
| **Technical Skills Match** | **35%** | Percentage of required vacancy skills matched against normalized resume skills from the taxonomy engine. |
| **Experience Relevance** | **25%** | Evaluates total years of verified experience and role alignment against vacancy requirements. |
| **Keyword Alignment** | **20%** | Measures semantic token and terminology overlap across job description and candidate summary/experience. |
| **Education Alignment** | **10%** | Assesses degree level (Bachelor's, Master's, PhD) and field of study against employer criteria. |
| **Mandatory Coverage** | **10%** | Proportional score reflecting complete satisfaction of non-negotiable minimum qualifications. |

### Critical Requirement Accuracy Rule
- When a qualification is not verified in the resume, the audit state is explicitly marked as:
  **`NOT_FOUND_IN_RESUME`**
- The supporting evidence states: `"Requirement not identified in provided resume text"`.
- The system **never** declares a candidate unqualified; instead, it provides actionable advice (e.g., `"If you have Kafka experience, explicitly highlight it in your Work Experience or Projects section"`).

---

## 7. Smart Recommendations Engine (`JobRecommendationService`)

Vacancies are ranked for the candidate profile and categorized into actionable tiers:

- **`STRONG_MATCH` (80% – 100%)**: High skill alignment; priority recommendation for immediate submission.
- **`GOOD_MATCH` (65% – 79%)**: Covers majority of core requirements; minor skill gaps that can be addressed in cover letters.
- **`POTENTIAL_MATCH` (50% – 64%)**: Partial match; good stretch opportunity.
- **`LOW_MATCH` (< 50%)**: Significant skill divergence; recommended for skills benchmarking.

Each recommendation includes a clear `recommendationReason`, verified matching skills, missing skills to address, and priority ranking (`HIGH`, `MEDIUM`, `LOW`).

---

## 8. Live Market Demand Analytics (`JobMarketAnalyticsService`)

Aggregates skill frequencies across all active vacancy feeds to give candidates real-world intelligence on what employers are actively hiring for:

- **Taxonomy Categories**:
  - Top Programming Languages (Java, Python, TypeScript, Go, C#...)
  - Top Frameworks (Spring Boot, Angular, React, Node.js...)
  - Top Cloud & DevOps (AWS, Docker, Kubernetes, Terraform...)
  - Top Databases (PostgreSQL, Redis, MySQL, MongoDB...)
- **Authenticity Disclaimer**: Displays sample size (e.g., `100+ live vacancies analyzed`), primary feed attribution (`Remotive Live Feed`), and date/time of collection.

---

## 9. API Reference Summary

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/jobs/search` | Search verified live vacancies across providers with query and filters |
| `GET` | `/api/jobs/providers/status` | Retrieve connection health and configuration diagnostics for all providers |
| `POST` | `/api/jobs/{id}/analyze` | AI extraction of structured qualifications from a persisted job |
| `POST` | `/api/jobs/parse-description` | AI extraction from raw pasted job description text |
| `POST` | `/api/jobs/{id}/match-resume?resumeId={id}` | Compute 5-dimension match audit between resume and job |
| `POST` | `/api/jobs/match-description` | Compute 5-dimension match audit against an external job description |
| `GET` | `/api/jobs/matches/history` | List previous match analyses for the authenticated user |
| `GET` | `/api/jobs/recommendations?resumeId={id}` | Retrieve personalized recommendations ranked by fit |
| `GET` | `/api/jobs/market/overview` | Retrieve live employer skill demand across tech categories |
| `POST` | `/api/jobs/{id}/save` | Bookmark a job to user's saved collection |
| `DELETE`| `/api/jobs/{id}/save` | Remove bookmark from user's saved collection |
| `POST` | `/api/jobs/{id}/apply` | Track application submission with resume and notes |
| `GET` | `/api/jobs/search/history` | Retrieve user's recent search queries |

---

## 10. Environment Configuration (`.env.example`)

```bash
# Gemini AI Configuration
GEMINI_API_KEY=your_gemini_api_key_here

# Job Market Integration
REMOTIVE_ENABLED=true
ADZUNA_APP_ID=your_adzuna_app_id_here
ADZUNA_APP_KEY=your_adzuna_app_key_here
JOB_FRESHNESS_STALE_DAYS=14
JOB_FRESHNESS_EXPIRED_DAYS=30
```
