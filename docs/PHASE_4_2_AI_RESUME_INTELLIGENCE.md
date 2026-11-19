# CareerIQ — Phase 4.2: Production-Grade AI Resume Intelligence & Real-Time ATS Analysis

## 1. Executive Summary & Purpose

Phase 4.2 elevates CareerIQ from standard resume management and metadata storage to a production-grade, explainable, evidence-based **AI Resume Intelligence & Real-Time ATS Analysis Engine**.

Rather than relying on opaque score generators, hardcoded templates, or fictitious metrics, CareerIQ implements:
- Transparent, weighted ATS compatibility scoring across 6 heuristic dimensions (totaling 100%).
- Full document extraction and structure normalization for PDF and DOCX files.
- Real-time taxonomy parsing (Programming Languages, Frameworks, Databases, Cloud & DevOps, Testing).
- Job-specific skill gap analysis and keyword matching against either database-persisted jobs or ad-hoc job descriptions.
- Google XYZ and STAR method bullet-point optimization with strict human approval workflows.
- Evidence-based citation verification preventing the generative AI from hallucinating metrics, revenue percentages, or false accomplishments.
- Complete PostgreSQL audit history with multi-user isolation.

---

## 2. Technical Stack & Component Architecture

### Backend Stack
- **Runtime**: Java 21 LTS
- **Framework**: Spring Boot 3.3.5
- **Data Access**: Spring Data JPA & Hibernate (`hibernate.ddl-auto=validate`)
- **Database**: PostgreSQL 16 (`careeriq_db`)
- **Database Migrations**: Flyway (`V5__resume_intelligence.sql`)
- **Security**: Spring Security 6 with JWT token authentication and user isolation
- **AI Core**: Official Google Gemini Flash (`gemini-2.5-flash` / `gemini-1.5-flash`) via `GeminiService`

### Frontend Stack
- **Framework**: Angular 21 (Standalone Components)
- **Language**: TypeScript 5.5+
- **HTTP Client**: Angular `HttpClient` with Bearer token interceptor
- **Forms**: Reactive Forms (`FormBuilder`, `FormGroup`, `Validators`)
- **Styling**: Vanilla CSS Design System with glassmorphism, responsive grid, and accessible states

---

## 3. Database Schema (`V5__resume_intelligence.sql`)

The database is migrated via Flyway `V5__resume_intelligence.sql` into PostgreSQL:

```sql
CREATE TABLE IF NOT EXISTS resume_analyses (
    id BIGSERIAL PRIMARY KEY,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_job_id BIGINT REFERENCES jobs(id) ON DELETE SET NULL,
    analysis_mode VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    overall_ats_score INTEGER NOT NULL,
    overall_rating VARCHAR(50) NOT NULL,
    ats_breakdown_json TEXT,
    structured_data_json TEXT,
    findings_json TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_resume_analyses_user ON resume_analyses(user_id);
CREATE INDEX IF NOT EXISTS idx_resume_analyses_resume ON resume_analyses(resume_id);
CREATE INDEX IF NOT EXISTS idx_resume_analyses_created ON resume_analyses(created_at);

CREATE TABLE IF NOT EXISTS resume_optimizations (
    id BIGSERIAL PRIMARY KEY,
    resume_id BIGINT NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    section_name VARCHAR(100) NOT NULL,
    original_text TEXT NOT NULL,
    suggested_text TEXT NOT NULL,
    reason_for_change TEXT,
    keywords_improved TEXT,
    evidence_status VARCHAR(50) NOT NULL DEFAULT 'PRESERVED',
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_resume_opt_user ON resume_optimizations(user_id);
CREATE INDEX IF NOT EXISTS idx_resume_opt_resume ON resume_optimizations(resume_id);
CREATE INDEX IF NOT EXISTS idx_resume_opt_status ON resume_optimizations(status);
```

---

## 4. Transparent ATS Compatibility Scoring Model

The CareerIQ ATS Compatibility Estimate calculates a deterministic score from 0 to 100 based on 6 weighted dimensions:

| Dimension | Weight | Criteria & Measurement Rules |
| :--- | :---: | :--- |
| **Structure & Parsing Compatibility** | **20%** | Standard section headers (`EXPERIENCE`, `EDUCATION`, `SKILLS`), contact clarity (email, phone, location), single-column parsing stability, absence of complex tables/graphics. |
| **Skills Relevance & Coverage** | **25%** | Breadth and depth of technical skills taxonomy matched to candidate's target role. Bonus points for categorized skills. |
| **Keyword Alignment** | **20%** | Density and variety of industry-standard role keywords found in extracted text. |
| **Experience Relevance & Impact** | **15%** | Role title alignment, chronology, presence of action verbs, and quantified metrics in experience bullets. |
| **Education & Certification Relevance** | **10%** | Explicit degree identification (B.S., M.S., Ph.D.), major/field of study, accredited institution, and industry certifications. |
| **Content Quality & Readability** | **10%** | Concise bullet points, active voice, absence of first-person pronouns ("I", "my"), and bullet length consistency. |

### ATS Formula
$$\text{Overall ATS Score} = \sum_{i=1}^{6} \left(\text{Dimension Score}_i \times \text{Weight}_i\right)$$

### Explanations & Evidence
Each dimension produces:
1. `score` (0–100%)
2. `pointsEarned` ($\text{score} \times \text{weight}$)
3. `explanation` (transparent rationale)
4. `evidenceUsed` (list of citations from the resume)
5. `recommendations` (actionable advice to improve)

---

## 5. Evidence-Based Verification Layer & Hallucination Prevention

A core failure mode of generic LLMs in career tools is the fabrication of candidate achievements (e.g. inventing "increased revenue by 35%" or "managed team of 15").

CareerIQ enforces strict safeguards:
1. **System Prompt Directives**:
   > *"Preserve all candidate facts strictly. NEVER invent metrics, percentages, revenue figures, or awards not found in the original text. If a metric would strengthen the bullet, insert a user placeholder such as: `[insert metric, e.g. % increase]`."*
2. **Deterministic Evidence Verification (`ResumeEvidenceService`)**:
   - Detects when numbers/metrics in suggested rewrites match original text vs newly introduced placeholders.
   - If unverified metrics are detected, the status is flagged as `NEEDS_USER_METRICS` with a warning banner.
3. **Zero Destructive Overwrites**:
   - Suggested rewrites are stored as pending suggestions in `resume_optimizations`.
   - The user must explicitly click **Accept** or **Reject**. The master resume text is never mutated without human intervention.

---

## 6. Job Matching & Skill Gap Analysis

When a user selects a job from their saved database listings or inputs a custom job description:
1. `ResumeKeywordService` analyzes role expectations, required skills, and key phrases from the job description.
2. Identifies:
   - **Matching Requirements**: Skills and credentials present in both resume and job description.
   - **Missing Requirements**: Qualifications expected by the employer not evidenced in the resume.
3. `ResumeIntelligenceService` generates **Prioritized Skill Gaps** categorizing missing items by:
   - `HIGH`: Critical prerequisites (e.g. core language or framework).
   - `MEDIUM`: Secondary tools or practices (e.g. CI/CD, testing framework).
   - `LOW`: Nice-to-have libraries or methodologies.
4. Generates targeted learning recommendations for each gap.

---

## 7. REST API Endpoints

All endpoints require standard JWT authentication header: `Authorization: Bearer <token>`.

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/api/resumes/{resumeId}/analysis` | Trigger complete AI ATS & structure analysis |
| `GET` | `/api/resumes/{resumeId}/analysis/latest` | Retrieve latest analysis with full 6 dimensions |
| `GET` | `/api/resumes/{resumeId}/analysis/history` | List historical analysis runs for this resume |
| `GET` | `/api/resumes/{resumeId}/intelligence-summary`| Lightweight summary with current score & flags |
| `POST` | `/api/resumes/{resumeId}/match-job` | Match resume against saved job or ad-hoc JD |
| `GET` | `/api/resumes/{resumeId}/skill-gaps` | Retrieve prioritized skill gaps and learning actions |
| `POST` | `/api/resumes/{resumeId}/optimize` | Generate STAR/Google XYZ bullet rewrites |
| `GET` | `/api/resumes/{resumeId}/optimizations` | Retrieve pending/accepted bullet suggestions |
| `POST` | `/api/resumes/{resumeId}/optimizations/{id}/accept` | Accept an optimization suggestion |
| `POST` | `/api/resumes/{resumeId}/optimizations/{id}/reject` | Reject an optimization suggestion |

---

## 8. Fallback & Resilience Strategy

If the Google Gemini API is temporarily unavailable, rate-limited, or network connectivity is interrupted:
1. `ResumeIntelligenceService` catches the exception and falls back to **Deterministic Heuristic Analysis** (`buildFallbackAnalysis`).
2. Extracts taxonomy skills and keyword matches using local regex and role dictionary dictionaries.
3. Computes the 6 dimension scores deterministically without failing the user's request.
4. Returns an explainable score with evidence and a note indicating fallback mode.

---

## 9. Limitations & Ethical Notice

CareerIQ provides an **ATS Compatibility Estimate**. Because real-world applicant tracking systems (such as Workday, Greenhouse, Lever, Taleo, and iCIMS) use proprietary parsers, Boolean keyword queries, and recruiter filters that differ widely between organizations, this score is a heuristic benchmark designed to maximize legibility and relevance.
