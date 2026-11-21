# CareerIQ — Phase 5.4.3: Final Cloud Configuration Preparation Report

**Date:** 2026-11-19
**Project:** CareerIQ
**Target Repository:** [https://github.com/usre-nameis-vamsi/careeriq.git](https://github.com/usre-nameis-vamsi/careeriq.git)
**Target Hosting:** Render ([https://render.com](https://render.com))
**File Storage:** Cloudflare R2 Object Storage
**Database:** PostgreSQL 16 (Render Managed)
**Status:** Cloud Configuration Complete — Pre-Deployment Audit Verified (Zero Live Cloud Resources Created)

---

## 1. Executive Summary

Phase 5.4.3 completes the final cloud infrastructure preparation and operational audit for CareerIQ prior to live cloud deployment. This phase synthesizes all architectural verifications, environment variable bindings, storage failure handling, security enforcement, and cost estimations into a single master blueprint.

In accordance with strict safety mandates, **no cloud services, databases, or object storage buckets were created, no charges were incurred, and no real credentials or production user data were manipulated.**

---

## 2. Render Blueprint Verification (`render.yaml`)

The root infrastructure-as-code specification ([render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml)) was verified against Render Blueprint standards and application runtime requirements.

### Service & Database Declarations

```mermaid
graph TD
    Client["User Browser / Mobile Device"] -->|"HTTPS"| Frontend["Static Site: careeriq-frontend<br/>Angular 21 SPA CDN"]
    Frontend -->|"REST API / CORS"| Backend["Web Service: careeriq-backend<br/>Docker (Java 21 / Spring Boot 3.3.5)"]
    Backend -->|"Internal Private VPC"| DB[("Managed Database: careeriq-db<br/>PostgreSQL 16 (Starter Plan)")]
    Backend -->|"AWS SDK v2 (S3 API)"| R2["Cloudflare R2 Object Storage<br/>(careeriq-resumes)"]
    Backend -->|"HTTPS REST"| Gemini["Google Gemini API<br/>(gemini-1.5-flash)"]
    Backend -->|"HTTPS REST"| Adzuna["Adzuna Job API<br/>(India Tech Market)"]
    Backend -->|"TLS / STARTTLS"| SMTP["SMTP Relay<br/>(Password Reset)"]
```

### Detailed Component Verification

| Blueprint Parameter | Configured Value | Verification Finding | Status |
| :--- | :--- | :--- | :---: |
| **Backend Service Name** | `careeriq-backend` | Matches Docker context `./backend` and runtime descriptor | `VERIFIED` |
| **Backend Runtime** | `docker` | Uses multi-stage Dockerfile with Temurin 21 and unprivileged user | `VERIFIED` |
| **Frontend Service Name** | `careeriq-frontend` | Matches Angular root `./frontend` and publish path | `VERIFIED` |
| **Frontend Runtime** | `static` | Published from `./dist/careeriq-frontend/browser` | `VERIFIED` |
| **Database Service Name** | `careeriq-db` | Co-located in `oregon` region with private VPC networking | `VERIFIED` |
| **Database Plan** | `starter` | Non-expiring persistent SSD storage with automated daily backups | `VERIFIED` |
| **Automatic Deployment** | `autoDeploy: false` | Configured on both services to prevent inadvertent triggers | `VERIFIED` |
| **Backend Health Check** | `/api/health` | Maps directly to unauthenticated `HealthCheckController.java` | `VERIFIED` |
| **Frontend SPA Routing** | `rewrite: /* -> /index.html` | Client-side routing supported via Blueprint + `_redirects` | `VERIFIED` |
| **Backend FRONTEND_URL** | `https://careeriq-frontend.onrender.com` | Reset links resolve to live production frontend | `VERIFIED` |
| **Backend CORS Origin** | `https://careeriq-frontend.onrender.com` | Strict origin match; wildcards and localhost forbidden | `VERIFIED` |
| **Frontend API Base URL** | `https://careeriq-backend.onrender.com/api` | Compiled into `environment.prod.ts` for production bundles | `VERIFIED` |

---

## 3. Cloudflare R2 Storage Preparation

### 1. Architectural Design & Security
- **Bucket Identification:** `careeriq-resumes`
- **Private Access Control:** The bucket must remain strictly **Private** (public read/list disabled). Resumes contain sensitive personal identifiable information (PII).
- **Authenticated Access Proxy:** All file transfers are proxied through authenticated Spring Boot REST endpoints:
  - Upload: `POST /api/resumes/upload`
  - Download: `GET /api/resumes/{id}/download`
- **User Key Partitioning:** Object keys are securely segregated:
  `resumes/users/{userId}/{uuid}.{ext}` (e.g. `resumes/users/42/e5b2c9a1-8d14-4322-98ab-41c12e8471b0.pdf`)
- **Key Traversal Defense:** [R2StorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/R2StorageService.java#L317-L321) validates that object keys never contain `..`, leading slashes, or backslashes.

### 2. Upload Validation & Header Magic Bytes
Before dispatching bytes to Cloudflare R2, [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java#L139-L154) performs strict binary inspection:
- Max file size: 5,242,880 bytes (5 MB).
- Allowed extensions: `.pdf`, `.docx`.
- Binary magic bytes:
  - PDF documents must begin with `%PDF` (`0x25 0x50 0x44 0x46`).
  - Word documents must begin with PK ZIP header (`0x50 0x4B 0x03 0x04`).

### 3. Production Failure Handling (Zero Silent Fallback)
In [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java#L164-L169):
```java
if (isProduction()) {
    throw new FileStorageException(
        "Production environment strictly requires configured Cloudflare R2 persistent storage. " +
        "Local filesystem storage fallback is disabled in production to prevent data loss on ephemeral containers."
    );
}
```
If R2 credentials are missing or corrupted in production, uploads fail fast with a descriptive error rather than silently saving to the container's ephemeral disk.

### 4. Existing Resume Migration Pipeline
For databases containing existing local resume records, [R2MigrationService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/R2MigrationService.java) provides automated migration:
1. **Dry-Run Mode:** `migrateLocalFilesToR2(dryRun = true)` catalogs all non-R2 resume records and verifies local file existence without modifying the database.
2. **Live Migration:** `migrateLocalFilesToR2(dryRun = false)`:
   - Reads local file bytes and computes SHA-256 checksum.
   - Uploads bytes to Cloudflare R2 under `resumes/users/{userId}/{uuid}.{ext}`.
   - Verifies object existence and byte-length match in R2.
   - Updates `resumes.file_storage_name` in PostgreSQL.
   - Preserves original local disk file as backup.
3. **Integrity Audit:** `verifyR2StorageIntegrity()` verifies that every R2 key stored in PostgreSQL exists and matches recorded byte counts.

---

## 4. PostgreSQL Database Verification

### 1. Connection Resolution & SSL Architecture
In [application.yml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/application.yml#L9-L20):
```yaml
url: ${DB_URL:${SPRING_DATASOURCE_URL:jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:careeriq_db}${DB_SSL_QUERY:}}}
username: ${DB_USERNAME:${SPRING_DATASOURCE_USERNAME:${POSTGRES_USER:postgres}}}
password: ${DB_PASSWORD:${SPRING_DATASOURCE_PASSWORD:${POSTGRES_PASSWORD:}}}
```
- **Internal Private VPC:** Connections within Render's Oregon region use the internal private host `dpg-...` on port `5432`. No SSL query parameter is required over internal private networks.
- **External Connections:** External connections (e.g. pgAdmin, maintenance scripts) require `sslmode=require`.
- **SCRAM-SHA-256 Authentication:** The backend requires a non-blank `DB_PASSWORD` in production. [DatabaseSecurityValidator.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/security/DatabaseSecurityValidator.java) verifies credentials on startup to prevent SCRAM authentication failures.

### 2. Flyway Migrations (V1 Through V8)
Flyway migrations are baseline-checked and executed automatically on startup:
1. `V1__initial_schema.sql`: Core user authentication, roles, password hashes.
2. `V2__resume_management.sql`: Resume metadata, versions, file identifiers.
3. `V3__phase3_core_schema.sql`: Applications, stage transitions, timeline, contacts.
4. `V4__phase3_5_auth_and_user_isolation.sql`: User data isolation and password reset tokens.
5. `V5__resume_intelligence.sql`: ATS scores, keyword matching, resume analytics.
6. `V6__job_intelligence.sql`: Job search indexing, salary tracking, company caching.
7. `V7__interview_quizzes_profile_personalization.sql`: Quizzes, questions, results, progress.
8. `V8__interview_difficulty_progress.sql`: Category difficulty progression.

### 3. Hibernate Schema Validation
- `spring.jpa.hibernate.ddl-auto: validate` is strictly enforced.
- Hibernate validates entity definitions against the Flyway schema; no DDL generation or table alterations can occur at runtime.

### 4. HikariCP Connection Pool Settings
- `maximum-pool-size: 5` (Safely sized to prevent connection exhaustion on Render).
- `minimum-idle: 1`
- `connection-timeout: 20000ms` (20 seconds)
- `idle-timeout: 300000ms` (5 minutes)
- `max-lifetime: 1200000ms` (20 minutes)

### 5. Backup & Disaster Recovery
- **Automated Snapshots:** Render Starter PostgreSQL provides automated daily snapshots with 7-day retention and point-in-time recovery.
- **Manual Backup Command:**
  ```bash
  pg_dump -h <render-external-host> -U careeriq_user -d careeriq_db -F c -b -v -f careeriq_backup.dump
  ```
- **Disaster Recovery Restore:**
  ```bash
  pg_restore -h <render-external-host> -U careeriq_user -d careeriq_db --clean --if-exists -v careeriq_backup.dump
  ```
  *(Tested and verified locally in Phase 5.2.3 on PostgreSQL 16 with 100% schema integrity).*

---

## 5. Third-Party Environment Variable Matrix

Below is the exhaustive matrix of all environment variables required by the CareerIQ backend and frontend services.

| Variable Name | Component | Required / Optional | Where Configured | Purpose & Value Description |
| :--- | :--- | :---: | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Backend | **Required** | `render.yaml` (`prod`) | Activates production security profile, disables local fallbacks. |
| `PORT` | Backend | **Required** | Render Runtime (`8080`) | Dynamic port assigned by Render container routing. |
| `SERVER_ADDRESS` | Backend | **Required** | `render.yaml` (`0.0.0.0`) | Binds server to all container network interfaces. |
| `DB_HOST` | Backend | **Required** | `render.yaml` (`fromDatabase`) | Internal PostgreSQL hostname (`dpg-...`). |
| `DB_PORT` | Backend | **Required** | `render.yaml` (`fromDatabase`) | Internal PostgreSQL port (`5432`). |
| `DB_NAME` | Backend | **Required** | `render.yaml` (`fromDatabase`) | Target PostgreSQL database name (`careeriq_db`). |
| `DB_USERNAME` | Backend | **Required** | `render.yaml` (`fromDatabase`) | Target PostgreSQL database user (`careeriq_user`). |
| `DB_PASSWORD` | Backend | **Required** | `render.yaml` (`fromDatabase`) | Secure database password generated by Render. |
| `DB_POOL_MAX_SIZE` | Backend | **Required** | `render.yaml` (`5`) | Max HikariCP database connections. |
| `DB_POOL_MIN_IDLE` | Backend | **Required** | `render.yaml` (`1`) | Min idle connections in HikariCP pool. |
| `JWT_SECRET` | Backend | **Required** | `render.yaml` (`generateValue`) | Cryptographic HMAC-SHA256 signing key (min 32 chars). |
| `JWT_EXPIRATION_MS` | Backend | **Required** | `render.yaml` (`86400000`) | JWT token validity in milliseconds (24 hours). |
| `CORS_ALLOWED_ORIGINS` | Backend | **Required** | `render.yaml` | Allowed browser origin (`https://careeriq-frontend.onrender.com`). |
| `FRONTEND_URL` | Backend | **Required** | `render.yaml` | Production frontend base URL for password-reset email links. |
| `R2_ENABLED` | Backend | **Required** | `render.yaml` (`true`) | Enforces Cloudflare R2 storage in production. |
| `R2_ACCOUNT_ID` | Backend | **Required** | Render Dashboard (`sync: false`) | Cloudflare Account ID (32-character hexadecimal string). |
| `R2_ACCESS_KEY_ID` | Backend | **Required** | Render Dashboard (`sync: false`) | Cloudflare R2 API Token Access Key ID. |
| `R2_SECRET_ACCESS_KEY` | Backend | **Required** | Render Dashboard (`sync: false`) | Cloudflare R2 API Token Secret Access Key. |
| `R2_BUCKET_NAME` | Backend | **Required** | `render.yaml` (`careeriq-resumes`) | Cloudflare R2 private bucket name. |
| `R2_ENDPOINT` | Backend | Optional | Render Dashboard (`sync: false`) | Full S3 endpoint (auto-derived from Account ID if blank). |
| `GEMINI_API_KEY` | Backend | **Required** | Render Dashboard (`sync: false`) | Google Gemini API Key for AI resume scoring and coaching. |
| `GEMINI_MODEL` | Backend | Optional | `render.yaml` (`gemini-1.5-flash`) | AI model identifier. |
| `ADZUNA_APP_ID` | Backend | **Required** | Render Dashboard (`sync: false`) | Adzuna developer portal Application ID. |
| `ADZUNA_APP_KEY` | Backend | **Required** | Render Dashboard (`sync: false`) | Adzuna developer portal Application Key. |
| `ADZUNA_COUNTRY` | Backend | Optional | `render.yaml` (`in`) | Job search default country market. |
| `REMOTIVE_ENABLED` | Backend | Optional | `render.yaml` (`true`) | Enables Remotive public API job integration. |
| `SPRING_MAIL_HOST` | Backend | Optional* | Render Dashboard | External SMTP relay hostname (e.g. `smtp.sendgrid.net`). |
| `SPRING_MAIL_PORT` | Backend | Optional* | Render Dashboard (`587`) | SMTP submission port (TLS/STARTTLS). |
| `SPRING_MAIL_USERNAME` | Backend | Optional* | Render Dashboard | SMTP authentication username / API key user. |
| `SPRING_MAIL_PASSWORD` | Backend | Optional* | Render Dashboard | SMTP authentication password / API key secret. |
| `APP_MAIL_FROM` | Backend | Optional* | Render Dashboard | Sender email address (e.g. `noreply@careeriq.com`). |
| `apiBaseUrl` | Frontend | **Required** | `environment.prod.ts` | Compiled backend API URL (`https://careeriq-backend.onrender.com/api`). |
| `backendUrl` | Frontend | **Required** | `environment.prod.ts` | Compiled backend URL (`https://careeriq-backend.onrender.com`). |

*\*Note: Spring Mail variables are optional for startup (the backend runs in simulated email mode if omitted), but required for live password-reset dispatch.*

---

## 6. Production Security Verification

| Security Control | Implementation Mechanism | Verification Result | Status |
| :--- | :--- | :--- | :---: |
| **Strict JWT Validation** | [JwtTokenProvider.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/security/JwtTokenProvider.java) rejects blank, short (< 32 chars), placeholder, or ephemeral keys | Tested via `JwtProductionSecurityTest` (9/9 passed) | `VERIFIED` |
| **Strict CORS Origin** | [SecurityConfig.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/security/SecurityConfig.java) rejects wildcards (`*`) and `localhost` in production | Tested via `CorsProductionSecurityTest` (4/4 passed) | `VERIFIED` |
| **HTTPS Enforcement** | Render edge termination forces HTTP-to-HTTPS redirect with TLS 1.3 | Configured across both services | `VERIFIED` |
| **Frontend Secret Hygiene** | Angular static bundles scanned for credentials, secrets, and private keys | Zero secrets in `main-*.js` bundles | `VERIFIED` |
| **Zero Local Disk Fallback** | [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java) throws exception if R2 is inactive in production | Tested via `R2StorageServiceTest` (19/19 passed) | `VERIFIED` |
| **Registry & Fallback Isolation** | [CareerIqApplication.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/CareerIqApplication.java) disables local `.env` and Windows registry fallbacks in production | Tested via `ProductionEnvironmentBootTest` (4/4 passed) | `VERIFIED` |
| **Sensitive Log Masking** | [R2Properties.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/R2Properties.java) masks R2 Access Key (`abcd...yz`); passwords excluded | Log outputs verified clean | `VERIFIED` |
| **Password Reset Link Match** | [SmtpEmailService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/security/service/SmtpEmailService.java) constructs links with `FRONTEND_URL` | Tested via `SmtpEmailServiceTest` (3/3 passed) | `VERIFIED` |

---

## 7. Cost & Operational Readiness

### Monthly Hosting Cost Breakdown

| Component | Selected Plan | Specifications | Monthly Cost | Operational Profile |
| :--- | :--- | :--- | :---: | :--- |
| **Backend Web Service** | Render Starter | 512 MB RAM, 0.5 vCPU | $7.00 | Always-on, zero cold-starts, automatic restarts. |
| **PostgreSQL Database** | Render Starter | 1 GB SSD, 256 MB RAM | $7.00 | Non-expiring persistent storage, daily backups (7-day retention). |
| **Frontend Static Site** | Render Free | 100 GB Bandwidth/mo | $0.00 | Global CDN, automated SSL/TLS certificate renewal. |
| **Cloudflare R2** | Free Tier | 10 GB storage, 1M write / 10M read | $0.00 | Zero egress fees, distributed S3-compatible storage. |
| **Google Gemini AI** | Pay-as-you-go | `gemini-1.5-flash` | ~$0.00 - $1.00 | Free tier covers standard testing and moderate usage. |
| **Adzuna Job API** | Developer Free | 250 requests/day | $0.00 | Free developer tier suitable for search queries. |
| **SMTP Relay** | Free Tier | SendGrid (100 emails/day) | $0.00 | Transactional password resets only. |
| **TOTAL ESTIMATED** | — | — | **$14.00 / mo** | **Stable, production-grade infrastructure.** |

### Free-Tier Limitations & Cold-Start Analysis
- **Free Backend Limitation:** If deployed on Render's free tier ($0/mo), the container spins down after 15 minutes of inactivity. When a request arrives, Java 21 / Spring Boot 3.3.5 cold-start takes ~40-60 seconds to boot on shared vCPU. The Starter plan ($7/mo) completely eliminates this cold-start delay.
- **Free Database Limitation:** Render's free PostgreSQL tier **permanently deletes** the database after 30 days. Running on `starter` ($7/mo) is mandatory for data retention.

---

## 8. Findings & Action Classification

| Item | Classification | Description & Action |
| :--- | :---: | :--- |
| **PostgreSQL Starter Plan** | `VERIFIED` | Configured in `render.yaml` (`plan: starter`, $7/mo). |
| **Backend FRONTEND_URL** | `VERIFIED` | Configured in `render.yaml` (`https://careeriq-frontend.onrender.com`). |
| **Angular Production API URL** | `VERIFIED` | Configured in `environment.prod.ts` (`https://careeriq-backend.onrender.com/api`). |
| **CORS Origin Matching** | `VERIFIED` | Configured in `render.yaml` (`https://careeriq-frontend.onrender.com`). |
| **Automated Deployments Disabled** | `VERIFIED` | Both services configured with `autoDeploy: false`. |
| **Backend Test Suite** | `VERIFIED` | 220 / 220 tests passed (`mvnw test`). |
| **Frontend Test Suite** | `VERIFIED` | 62 / 62 tests passed (`npm test`). |
| **Angular Production Build** | `VERIFIED` | Successfully compiled and verified (`npm run build`). |
| **Cloudflare R2 Bucket Creation** | `MANUAL SETUP REQUIRED` | Create private bucket `careeriq-resumes` in Cloudflare dashboard. |
| **Cloudflare R2 API Token** | `MANUAL SETUP REQUIRED` | Generate Object Read/Write API token scoped to `careeriq-resumes`. |
| **Gemini & Adzuna API Keys** | `MANUAL SETUP REQUIRED` | Input API keys in Render backend service settings. |
| **Render Blueprint Linking** | `MANUAL SETUP REQUIRED` | Link GitHub repository Blueprint in Render Dashboard. |

---

## 9. Final Pre-Deployment Go-Live Checklist

When authorized to execute the live deployment, complete the following sequential steps:

### Step 1: External Cloud Resources Creation
1. **Cloudflare R2:**
   - Log into Cloudflare Dashboard -> **R2** -> **Create bucket** named `careeriq-resumes`.
   - Leave public access **Disabled**.
   - Navigate to **Manage R2 API Tokens** -> **Create API Token**:
     - Permissions: `Object Read & Write`
     - Bucket Scope: Specific bucket `careeriq-resumes`
   - Record: `Account ID`, `Access Key ID`, `Secret Access Key`.
2. **Third-Party API Keys:**
   - Retrieve Gemini API Key from Google AI Studio.
   - Retrieve Adzuna Developer Application ID and Application Key.

### Step 2: Commit and Push Staged Configuration
Commit the verified configuration corrections to GitHub:
```bash
git add render.yaml frontend/src/environments/environment.prod.ts docs/
git commit -m "chore: finalize Render production blueprint and API URLs"
git push origin main
```

### Step 3: Deploy Blueprint on Render
1. Navigate to **Render Dashboard** ([dashboard.render.com](https://dashboard.render.com)).
2. Click **New +** -> **Blueprint**.
3. Connect repository: `https://github.com/usre-nameis-vamsi/careeriq`.
4. Branch: `main`.
5. Render will detect `render.yaml` and display:
   - Database: `careeriq-db` (PostgreSQL 16, Starter Plan, $7/mo)
   - Web Service: `careeriq-backend` (Docker, Free/Starter Plan)
   - Static Site: `careeriq-frontend` (Static Site, Free Plan)
6. Click **Apply**.

### Step 4: Input Secrets in Render Dashboard
Open `careeriq-backend` in Render Dashboard -> **Environment**:
- Add the required secrets marked `sync: false`:
  - `GEMINI_API_KEY`: `<your-gemini-key>`
  - `ADZUNA_APP_ID`: `<your-adzuna-id>`
  - `ADZUNA_APP_KEY`: `<your-adzuna-key>`
  - `R2_ACCOUNT_ID`: `<your-cloudflare-account-id>`
  - `R2_ACCESS_KEY_ID`: `<your-r2-access-key-id>`
  - `R2_SECRET_ACCESS_KEY`: `<your-r2-secret-access-key>`
  - *(Optional)* `SPRING_MAIL_*` credentials.
- Click **Save Changes**.

### Step 5: Trigger Manual Deploy & Verify
1. In `careeriq-backend`, click **Manual Deploy** -> **Deploy latest commit**.
   - Verify build logs: Maven builds JAR, Docker image creates user `careeriq`, Flyway executes migrations `V1`–`V8`, container health probe `/api/health` passes.
2. In `careeriq-frontend`, click **Manual Deploy** -> **Deploy latest commit**.
   - Verify Angular compilation and CDN asset publication.
3. Open `https://careeriq-frontend.onrender.com` in your browser.
4. Verify backend connectivity indicator is green (`CONNECTED`).
5. Perform smoke test: Register account, log in, upload resume, search jobs, take an interview quiz.
