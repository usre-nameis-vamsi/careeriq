# CareerIQ

> **Your Career. Your Intelligence. Your Next Opportunity.**  
> AI-Powered Career Intelligence & Job Optimization Platform.

[![Live Application](https://img.shields.io/badge/Live%20Application-Open%20CareerIQ-0A8F5B?style=for-the-badge&logo=googlechrome&logoColor=white)](https://careeriq-frontend-a984.onrender.com)

**Live site:** https://careeriq-frontend-a984.onrender.com

---

## 1. Technology Stack

### Backend
- **Language / Runtime**: Java 21 LTS
- **Framework**: Spring Boot 3.3.5
- **Data & Persistence**: Spring Data JPA, Hibernate (`ddl-auto=validate`), Flyway Migrations
- **Security**: Spring Security, JWT (HMAC-SHA256), BCrypt (10 rounds), Multi-User Data Isolation
- **Build Tool**: Apache Maven (`mvnw.cmd`)
- **Job Market Providers**: Remotive (Active Public Feed), Adzuna (Credential Diagnostics), Local PostgreSQL Provider

### Database
- **Engine**: PostgreSQL 16+
- **Database Name**: `careeriq_db`
- **Management**: pgAdmin 4 / `psql`

### AI Intelligence (Phase 4.1)
- **Provider**: Google Gemini API (`v1beta`)
- **Active Model**: `gemini-3.5-flash` (also compatible with `gemini-3.8-flash`)
- **Client**: Spring Boot `RestClient` with `JdkClientHttpRequestFactory` and retry policies

### Frontend
- **Framework**: Angular 21 (Standalone Components)
- **Language**: TypeScript 5.9
- **HTTP & State**: Angular HttpClient, RxJS 7.8, Reactive Forms
- **Test Runner**: Vitest 4.0

---

## 2. Project Structure

```
CareerIQ/
├── backend/          # Spring Boot 3.3.5 Java 21 backend application
│   ├── src/main/java/com/careeriq/
│   │   ├── ai/               # Gemini AI integration (Controller, Service, DTOs, Config)
│   │   ├── application/      # Job application tracker
│   │   ├── interview/        # Interview preparation module
│   │   ├── job/              # Job opportunity explorer
│   │   ├── match/            # ATS match analysis engine
│   │   ├── resume/           # Resume management & file storage
│   │   ├── security/         # JWT authentication, guards & user isolation
│   │   └── user/             # User domain entities & profile
│   └── src/main/resources/
│       ├── application.yml   # Spring Boot & Gemini configuration
│       └── db/migration/     # Flyway database migration scripts
├── frontend/         # Angular 21 single-page application
│   ├── src/app/
│   │   ├── core/             # AI service, Auth service, guards, models
│   │   ├── pages/            # Dashboard, Resumes, Jobs, Match, Applications, Interview, Settings
│   │   └── shared/           # Navigation, status indicators, glass panels
├── database/         # PostgreSQL documentation and schema definitions
├── docs/             # Technical specifications & Phase documentation
│   ├── PHASE_4_1_GEMINI_INTEGRATION.md
│   ├── PHASE_4_2_AI_RESUME_INTELLIGENCE.md
│   └── PHASE_4_3_AI_JOB_INTELLIGENCE.md
└── .env.example      # Environment variables template
```

---

## 3. Quick Start Guide (Windows)

### 3.1 Database Setup (pgAdmin 4)
1. Open **pgAdmin 4** and connect to your local PostgreSQL server (port `5432`).
2. Create database: `careeriq_db`.
3. Migrations will run automatically via Flyway on backend startup.

### 3.2 Environment Setup
Create a `.env` file or export your system environment variables (see `.env.example`):
```powershell
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "your_database_password_here"
$env:GEMINI_API_KEY = "your_google_gemini_api_key_here"
```

### 3.3 Start the Backend (Spring Boot)
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```
Backend will start on: `http://localhost:8080/api`

### 3.4 Start the Frontend (Angular)
```powershell
cd frontend
npm start
```
Frontend will be available on: `http://localhost:4200`

---

## 4. Google Gemini AI Intelligence (Phase 4.1)

CareerIQ integrates directly with the official Google Gemini API to power AI career tools.

### Key Capabilities
- **Model Diagnostics Sandbox**: In the authenticated **Platform Settings** page, users can test live connectivity, observe roundtrip latency, adjust task types, and test prompts with live token metrics.
- **Dedicated Task Personas**: Centralized system instructions tailored for `RESUME_OPTIMIZATION`, `JOB_ANALYSIS`, `INTERVIEW_PREP`, and `ATS_SCORING`.
- **Zero-Crash Resilience**: If `GEMINI_API_KEY` is not provided, the application boots normally with warning logs and returns clean `AI_NOT_CONFIGURED` responses without crashing.
- **Strict Key Protection**: Server-side API key isolation via header injection (`x-goog-api-key`); keys are never exposed in URLs, bundles, or client responses.

For detailed architecture and API reference, see [docs/PHASE_4_1_GEMINI_INTEGRATION.md](docs/PHASE_4_1_GEMINI_INTEGRATION.md).

---

## 5. Production-Grade AI Resume Intelligence & Real-Time ATS Analysis (Phase 4.2)

Phase 4.2 introduces an evidence-based, explainable resume intelligence workspace directly integrated into the Resumes page:

### Key Features
- **Transparent ATS Compatibility Scoring**: 0–100 heuristic scoring model across 6 weighted dimensions:
  - Structure & parsing compatibility (20%)
  - Skills relevance & coverage (25%)
  - Keyword alignment (20%)
  - Experience relevance & impact (15%)
  - Education and certification relevance (10%)
  - Content quality & clarity (10%)
- **Evidence-Based Safeguards**: Strict verification layer ensuring the AI never fabricates metrics, percentages, revenue figures, or candidate accomplishments. Missing metrics are flagged with placeholders like `[insert metric, e.g. % increase]`.
- **Job-Specific Matching & Skill Gap Analysis**: Evaluates candidate resumes against database job postings or pasted job descriptions, generating prioritized gap recommendations (`HIGH`, `MEDIUM`, `LOW`).
- **STAR & Google XYZ Bullet Optimization Sandbox**: Rewrites passive responsibility statements into active, achievement-oriented bullets with full human Accept/Reject controls.
- **Audit History**: Complete historical runs persisted in PostgreSQL (`resume_analyses`, `resume_optimizations`) with strict multi-user isolation.

For full implementation details, see [docs/PHASE_4_2_AI_RESUME_INTELLIGENCE.md](docs/PHASE_4_2_AI_RESUME_INTELLIGENCE.md).

---

## 6. AI Job Intelligence, Live Job Market Integration & Smart Matching (Phase 4.3)

Phase 4.3 turns CareerIQ into a live career intelligence platform by streaming verified opportunities directly from external provider feeds and evaluating candidate alignment with transparent heuristics:

### Key Features
- **Live Job Provider Integration**: Multi-provider registry (`RemotiveJobProvider`, `AdzunaJobProvider`, `LocalDatabaseJobProvider`). Uses genuine live positions from Remotive's REST API and provides connection diagnostics for unconfigured services.
- **AI Structured Job Parsing**: Gemini AI extracts structured vacancy specifications (mandatory qualifications, nice-to-have skills, core responsibilities, and experience requirements) with prompt injection defenses.
- **Deterministic 5-Dimension Fit Score**:
  $$\text{Match Score} = (\text{Skills} \times 0.35) + (\text{Experience} \times 0.25) + (\text{Keywords} \times 0.20) + (\text{Education} \times 0.10) + (\text{Mandatory} \times 0.10)$$
- **Strict Evidence Transparency**: Unmatched qualifications are marked as `"NOT_FOUND_IN_RESUME"` rather than declaring candidates unqualified.
- **Personalized Recommendations**: Tiers opportunities (`STRONG_MATCH`, `GOOD_MATCH`, `POTENTIAL_MATCH`, `LOW_MATCH`) with transparent reasons.
- **Live Market Intelligence**: Aggregates employer skill demand across open vacancies with explicit sample size disclosures.
- **Application & Saved Pipeline**: Integrated bookmarking and application tracking linked with candidate resumes.

For full implementation details, see [docs/PHASE_4_3_AI_JOB_INTELLIGENCE.md](docs/PHASE_4_3_AI_JOB_INTELLIGENCE.md).
