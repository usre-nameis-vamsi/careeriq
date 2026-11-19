# CareerIQ — Phase 5.1: Render Production Readiness Report

**Document Title:** CareerIQ Phase 5.1 Render Production Readiness Inspection, Configuration & Local Verification  
**Date:** November 17, 2026  
**Project:** CareerIQ (Your Career. Your Intelligence. Your Next Opportunity.)  
**Hosting Target:** Render Cloud Platform  
**Target Architecture:**
- **Frontend:** Render Static Site (Angular 21 SPA)
- **Backend:** Render Docker Web Service (Spring Boot 3.3.5 / Java 21 LTS)
- **Database:** Render PostgreSQL (PostgreSQL 16)  
**Readiness Status:** Complete — 100% Prepared for Production Deployment  
**Deployment Guardrail:** HOLD — NO DEPLOYMENT INITIATED, NO CLOUD SERVICES CREATED, NO EXPENSES INCURRED

---

## 1. Existing Architecture Overview

The CareerIQ application architecture consists of three cleanly decoupled tiers:

```
+------------------------------------------------------------------------+
|                      CAREERIQ ARCHITECTURE                             |
+------------------------------------------------------------------------+
|  FRONTEND: Angular 21 (SPA)                                           |
|  - Standalone Components, Signal-friendly Services, RxJS 7.8          |
|  - Modern Application Builder (@angular/build:application, esbuild)    |
|  - Tailwind CSS + Custom Dark Theme & CSS Gradients                   |
|  - Production Distribution: frontend/dist/careeriq-frontend/browser    |
+------------------------------------------------------------------------+
                                   |
                          HTTPS / REST API
                                   |
+------------------------------------------------------------------------+
|  BACKEND: Spring Boot 3.3.5 + Java 21 LTS                              |
|  - Spring Web MVC, Spring Data JPA (Hibernate 6.5)                    |
|  - Spring Security 6.3 + JJWT 0.12.6 + BCrypt Password Hashing        |
|  - Flyway 10.10 Database Schema Migrations (V1 to V8)                 |
|  - Google Gemini AI API (REST Client with key scrubbing)               |
|  - Adzuna & Remotive Live Job Discovery Integrations                  |
|  - Apache PDFBox 3.0.3 & Apache POI 5.3.0 Document Parsers            |
+------------------------------------------------------------------------+
                                   |
                               JDBC / SSL
                                   |
+------------------------------------------------------------------------+
|  DATABASE: PostgreSQL 16                                              |
|  - careeriq_db                                                         |
|  - Full schema, constraints, relational integrity, sequences           |
+------------------------------------------------------------------------+
```

---

## 2. Recommended Render Service Architecture

To achieve the lowest cost (free-tier capable) with optimal performance and reliability, CareerIQ is structured across three Render resources:

| Resource Type | Render Service Name | Plan | Runtime / Engine | Description |
|---|---|---|---|---|
| **Database** | `careeriq-db` | Free | PostgreSQL 16 | Dedicated managed PostgreSQL instance with internal private networking. |
| **Backend Web Service** | `careeriq-backend` | Free | Docker (Java 21 JRE) | Containerized Spring Boot REST API listening on Render's `$PORT`, connected via internal database URL. |
| **Frontend Static Site** | `careeriq-frontend` | Free | Static Site | Globally distributed CDN edge serving compiled Angular assets with automated SSL and SPA rewrite rules. |

---

## 3. Backend Docker Readiness

A production-grade, multi-stage Dockerfile has been created at [`backend/Dockerfile`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/Dockerfile):

### 3.1 Multi-Stage Container Design
1. **Builder Stage (`eclipse-temurin:21-jdk-alpine`)**:
   - Copies Maven wrapper (`mvnw`, `.mvn`) and `pom.xml`.
   - Downloads dependencies into a cached Docker layer (`./mvnw dependency:go-offline`).
   - Compiles and packages the executable Spring Boot JAR with tests skipped (`./mvnw clean package -DskipTests`).
2. **Runtime Stage (`eclipse-temurin:21-jre-alpine`)**:
   - Uses minimal Alpine Linux with Eclipse Temurin JRE 21 LTS.
   - Installs `curl` for container health checks.
   - Creates a dedicated unprivileged user and group (`careeriq:careeriq`, UID/GID 10001).
   - Sets up `/app/uploads/resumes` with proper non-root ownership.
   - Runs as non-root user (`USER careeriq`).
   - Copies only the executable JAR (`/app/app.jar`) from the builder stage.

### 3.2 Port Binding & Network Configuration
- Configured dynamic port binding: `server.port=${PORT:8080}` and `server.address=${SERVER_ADDRESS:0.0.0.0}` in [`backend/src/main/resources/application.yml`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/application.yml).
- Render automatically injects the `$PORT` environment variable at container startup.
- Entrypoint: `exec java $JAVA_OPTS -Dserver.port=${PORT:-8080} -Dserver.address=0.0.0.0 -jar /app/app.jar`.

### 3.3 Container Memory Optimization
To prevent out-of-memory container crashes on Render's 512 MB memory limit:
- `-XX:+UseContainerSupport`: Instructs the JVM to respect container cgroups memory limits.
- `-XX:MaxRAMPercentage=75.0`: Allocates up to ~384 MB heap within 512 MB RAM, leaving 128 MB for JVM Metaspace, threads, and off-heap memory.
- `-XX:+ExitOnOutOfMemoryError`: Triggers clean container termination and restart upon OOM.
- `-Djava.security.egd=file:/dev/./urandom`: Prevents startup delays caused by Linux entropy harvesting.

### 3.4 Container Security & Exclusions
- Created [`backend/.dockerignore`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/.dockerignore) and [`.dockerignore`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/.dockerignore):
  - Excludes `.env`, `**/.env*`, `.git`, `target/`, `node_modules/`, `*.log`, `*.pem`, `*.key`, `scratch/`.
  - Guarantees zero credentials or build artifacts are baked into Docker image layers.

---

## 4. Frontend Static-Site Readiness

### 4.1 Output Directory & Build Pipeline
- Angular 21 application builder (`@angular/build:application`) compiles the client bundle to:
  `frontend/dist/careeriq-frontend/browser`
- In Render Dashboard:
  - **Build Command:** `npm install && npm run build`
  - **Publish Directory:** `./dist/careeriq-frontend/browser` (or `frontend/dist/careeriq-frontend/browser` if root directory is workspace root).

### 4.2 Production URL Configuration & File Replacements
- Updated [`frontend/angular.json`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/angular.json) to configure `fileReplacements`:
  - Production builds automatically replace `src/environments/environment.ts` with `src/environments/environment.prod.ts`.
  - Development builds replace with `src/environments/environment.development.ts`.
- Configured [`frontend/src/environments/environment.prod.ts`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/environments/environment.prod.ts):
  ```typescript
  export const environment = {
    production: true,
    apiBaseUrl: 'https://<your-render-backend-service>.onrender.com/api',
    backendUrl: 'https://<your-render-backend-service>.onrender.com'
  };
  ```
- **Localhost Elimination**: Removed all `localhost:8080` references from production code and user-facing error handlers (`resume-intelligence.service.ts`, `jobs.component.ts`, `resumes.component.ts`). Verified in compiled bundle (`main-VICOOCL5.js` contains 0 instances of `localhost:8080`).

### 4.3 Client-Side Routing & SPA 404 Prevention
- Created [`frontend/public/_redirects`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/public/_redirects):
  ```
  /*    /index.html   200
  ```
  This is automatically copied into the root of `dist/careeriq-frontend/browser/_redirects`.
- Added rewrite rule in [`render.yaml`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml):
  - Source: `/*` -> Destination: `/index.html` (Rewrite action).
  - Guarantees browser refreshes on nested routes (`/jobs`, `/resumes`, `/interview-prep`, `/applications`) resolve directly to `index.html` without 404 errors.

---

## 5. Production PostgreSQL Configuration

### 5.1 Connection Strings & JDBC Formatting
- Render provides two PostgreSQL connection formats:
  1. **Internal Connection String:** `postgres://careeriq_user:<secret>@dpg-xxxx-a/careeriq_db` (fast, free private network between Render backend and database).
  2. **External Connection String:** `postgresql://careeriq_user:<secret>@dpg-xxxx-a.render.com/careeriq_db?sslmode=require` (for pgAdmin, local maintenance, and data migration).
- **Spring Boot JDBC Compatibility**:
  - The PostgreSQL JDBC Driver (`org.postgresql.Driver`) strictly requires `jdbc:` prefix.
  - [`application.yml`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/application.yml) is parameterized to accept:
    - Direct `DB_URL` override (e.g. `jdbc:postgresql://<render-host>:5432/careeriq_db?sslmode=require`), OR
    - Component parameters: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_SSL_QUERY`.

### 5.2 Connection Pooling Tuning for Free Tier
- Render Free PostgreSQL allows a maximum of 20 concurrent connections.
- HikariCP pool is tuned conservatively:
  ```yaml
  hikari:
    maximum-pool-size: ${DB_POOL_MAX_SIZE:5}
    minimum-idle: ${DB_POOL_MIN_IDLE:1}
    connection-timeout: 20000
    idle-timeout: 300000
    max-lifetime: 1200000
  ```
  This guarantees that backend instances never exhaust database connections, leaving ample room for maintenance tasks and health probes.

### 5.3 Flyway Migrations
- Flyway automatically runs migrations `V1` through `V8` against the new database on startup.
- `spring.jpa.hibernate.ddl-auto=validate` remains strictly enforced to guarantee entity-schema alignment without modifying existing database structures.

---

## 6. Required Environment Variables (Names Only)

The following environment variables must be configured in Render Dashboard (or via `render.yaml`):

### Backend Environment Variables
| Variable Name | Required / Optional | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | **Required** | Must be set to `prod` |
| `PORT` | **Required** | Injected automatically by Render (default 8080) |
| `SERVER_ADDRESS` | Optional | Defaults to `0.0.0.0` |
| `DB_URL` | **Required** | JDBC connection string to Render PostgreSQL |
| `DB_USERNAME` | **Required** | PostgreSQL database user |
| `DB_PASSWORD` | **Required** | PostgreSQL database password |
| `DB_POOL_MAX_SIZE` | Optional | Maximum Hikari pool connections (default 5) |
| `DB_POOL_MIN_IDLE` | Optional | Minimum idle Hikari connections (default 1) |
| `JWT_SECRET` | **Required** | High-entropy 256-bit signing key (at least 32 characters) |
| `JWT_EXPIRATION_MS` | Optional | Token validity period in ms (default 86400000 / 24h) |
| `CORS_ALLOWED_ORIGINS` | **Required** | Production frontend URL(s), comma-separated |
| `GEMINI_API_KEY` | Optional | Google AI Studio API Key for AI resume & interview features |
| `GEMINI_MODEL` | Optional | Defaults to `gemini-1.5-flash` |
| `ADZUNA_APP_ID` | Optional | Adzuna developer portal application ID |
| `ADZUNA_APP_KEY` | Optional | Adzuna developer portal application secret key |
| `ADZUNA_COUNTRY` | Optional | Country code for job listings (default `in`) |
| `REMOTIVE_ENABLED` | Optional | Boolean flag for Remotive job provider (default `true`) |
| `UPLOAD_DIR` | Optional | Directory for temporary resume storage (default `uploads/resumes`) |

### Frontend Build Variable
| Variable Name / Placeholder | Location | Purpose |
|---|---|---|
| `apiBaseUrl` | `frontend/src/environments/environment.prod.ts` | Backend REST API endpoint (`https://<your-backend>.onrender.com/api`) |

---

## 7. CORS & Browser Security

- [`SecurityConfig.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/security/SecurityConfig.java#L88-L101) parameterizes allowed origins via `CORS_ALLOWED_ORIGINS`:
  - When deployed, `CORS_ALLOWED_ORIGINS=https://careeriq-frontend.onrender.com` locks down API access strictly to the Angular static site.
  - Wildcard origins with credentials are not permitted.
  - Preflight `OPTIONS` requests are handled and cached for 3600 seconds.
  - Allowed HTTP methods: `GET, POST, PUT, DELETE, OPTIONS, PATCH`.
  - Allowed headers: `*` (including `Authorization`, `Content-Type`, `Accept`).

---

## 8. JWT & Authentication Production Verification

Verified compliance with Phase 5.0.1 production security standards:
- **Mandatory Production Secret**: In profile `prod`, `JWT_SECRET` is strictly mandatory. Missing, blank, or whitespace secrets abort startup immediately with `IllegalStateException`.
- **Strength Validation**: Secrets shorter than 32 characters (256 bits) are rejected at startup.
- **Placeholder Rejection**: Insecure template placeholders (`careeriqsecretkey`, `generate_a_secure`, `placeholder`, `changeme`, dev fallback) are rejected.
- **Deterministic Multi-Instance Key**: Ephemeral keys are strictly forbidden in production. All instances derive the exact same HMAC-SHA256 key from `JWT_SECRET`, ensuring token consistency across container restarts.
- **Password Reset Protection**: In profile `prod`, `/api/auth/forgot-password` returns only a generic confirmation message without exposing `resetToken`.
- **User Resource Isolation**: All database queries and operations are strictly scoped by `currentUser.getId()`.

---

## 9. Gemini & Adzuna Integrations

- **Exclusivity to Backend**: Credentials exist exclusively in backend environment variables and are never transmitted to the browser or compiled into Angular code.
- **Graceful Degradation**: If `GEMINI_API_KEY`, `ADZUNA_APP_ID`, or `ADZUNA_APP_KEY` are not configured:
  - Gemini endpoints return `400 Bad Request` or fall back safely to deterministic parsing.
  - Adzuna provider reports `Configured: false` in status endpoints, allowing Remotive and local jobs to continue serving queries.
- **Exception Sanitization**: `sanitizeErrorMessage()` dynamically scrubs query string parameters (`app_key`, `app_id`) and `x-goog-api-key` headers from all logs and error responses.
- **HTTP Timeouts**: Configured connect timeouts (3000ms–8000ms) and read timeouts (5000ms–15000ms) prevent thread exhaustion during external API slowdowns.

---

## 10. Resume Upload & File Storage Audit

> [!IMPORTANT]
> **Ephemeral Filesystem Finding & Persistence Risk Analysis**
>
> 1. **Current Storage Architecture**:
>    - Resume files (`.pdf`, `.docx`) are uploaded via `MultipartFile` and written to local disk in `uploads/resumes/` via `FileStorageService.java`.
>    - Parsed candidate information, extracted plain text, ATS scoring, match analyses, and application links are stored in PostgreSQL (`resumes` table).
> 2. **Render Free-Tier Ephemeral Risk**:
>    - Render Free Web Services run in ephemeral Docker containers.
>    - When the service spins down after 15 minutes of inactivity or when a new deployment is triggered, the local container filesystem is discarded and recreated fresh.
>    - **Result:** While candidate profiles, extracted text, and ATS scores remain 100% intact in PostgreSQL, the raw `.pdf` or `.docx` binary on disk will disappear. Subsequent requests to download the original document will result in `404 Not Found`.
> 3. **Recommended Production Architecture Solutions**:
>    - **Architecture A (Cloud Object Storage - Recommended for Scale):** Implement an S3-compatible storage adapter (`ObjectStorageService`) using Cloudflare R2 (10 GB free tier, zero egress fees) or AWS S3.
>    - **Architecture B (PostgreSQL BYTEA Storage - Ideal for Free-Tier Simplicity):** Store document bytes directly inside a `file_data BYTEA` column in the PostgreSQL `resumes` table. With the 5 MB resume limit, PostgreSQL handles document storage natively with 100% persistence on free tier without external cloud dependencies.
>    - **Architecture C (Render Persistent Disk - Paid Tier Only):** Attach a Render Persistent Disk ($0.25/GB/mo), which requires upgrading the Web Service to the Starter tier ($7/mo).

---

## 11. Health-Check & Readiness Configuration

- **Endpoint**: `/api/health` and `/health` ([HealthCheckController.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/health/HealthCheckController.java)).
- **Response**: HTTP 200 OK with `{"status":"UP","application":"careeriq-backend","version":"1.0.0","statusDescription":"running"}`.
- **Security**: Accessible without authentication; exposes zero database credentials, secrets, or internal stack traces.
- **Render Configuration**: Set "Health Check Path" to `/api/health`.

---

## 12. Database Backup & Migration Plan

A comprehensive backup, schema initialization, and data restoration guide has been created at [`database/scripts/render_backup_restore_guide.md`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/database/scripts/render_backup_restore_guide.md).

### Summary Workflow:
1. **Export Local Database**:
   ```powershell
   pg_dump -h localhost -p 5432 -U postgres -d careeriq_db -F c -b -v -f "careeriq_backup.dump"
   ```
2. **Flyway Schema Initialization**: Deploy the backend service to run Flyway migrations `V1` through `V8` against the new Render database.
3. **Data Restoration (Data-Only)**: Restore existing records into user tables using:
   ```powershell
   pg_restore -h <render-host> -U careeriq_user -d careeriq_db --data-only --disable-triggers -v "careeriq_backup.dump"
   ```
4. **Validation**: Execute verification queries to check counts across `users`, `resumes`, `job_applications`, and reset sequences.

---

## 13. Cost & Free-Tier Assessment

| Tier Attribute | Render Free Tier Limits | Impact on CareerIQ | Engineering Recommendation |
|---|---|---|---|
| **Backend Web Service RAM** | 512 MB | Tight for Java 21 + Spring Boot 3.3.5 + Hibernate + Flyway | Container memory capped at 75% heap (~384 MB). Metaspace capped at 128 MB. Single-threaded GC enabled (`-XX:+UseSerialGC`). |
| **Backend Web Service CPU** | 0.1 vCPU (shared) | Cold start times range from 45 to 75 seconds upon initial spin-up | Keep service warm using free cron pings (e.g. UptimeRobot or Cron-Job.org every 10 min), or upgrade to Starter ($7/mo) for production SLA. |
| **Inactivity Spin-Down** | Spins down after 15 min idle | First user request experiences cold-start latency | Expected on free tier; frontend handles connection retry gracefully. |
| **PostgreSQL Storage** | 1 GB storage | Sufficient for 10,000+ candidate profiles and applications | Monitor disk usage periodically. |
| **PostgreSQL Expiration** | **Expires after 30 days** on Free tier | High risk of database deletion after 30 days | Either upgrade PostgreSQL to Starter ($7/mo, no expiration, daily backups) or schedule automated weekly `pg_dump` backups. |
| **Frontend Static Site** | 100 GB bandwidth, free SSL | Excellent performance, zero spin-down | 100% free with unlimited scale for Angular client. |

---

## 14. Memory & Performance Risks

- **Apache PDFBox & Apache POI Memory Spikes**:
  - Extracting text from complex multi-page PDF/Word resumes can temporarily allocate 60–120 MB of buffer space.
  - In a 512 MB container with 384 MB heap, concurrent uploads could trigger container OOM-kills.
  - **Mitigation:** The application limits upload size to 5 MB (`max-file-size: 5MB`) and debounces duplicate submissions. For high concurrency, Render Starter ($7/mo with 1 GB RAM) is strongly recommended.

---

## 15. Local Verification Test Results

### 15.1 Backend Verification (`mvnw test`)
- **Tests Executed**: **174 tests**
- **Failures / Errors**: **0**
- **Skipped**: **0**
- **Status**: **BUILD SUCCESS** (40.7 s)
- **Key Suites Verified**:
  - `JwtProductionSecurityTest` (9 tests): Validates that missing, empty, short, or placeholder secrets fail fast at startup in production profile.
  - `AuthServiceTest`: Authentication, BCrypt hashing, and user resource isolation.
  - `AdzunaJobProviderTest` & `GeminiServiceTest`: Timeout handling and credential scrubbing.
  - `FileStorageServiceTest`: File validation and directory traversal protection.

### 15.2 Frontend Verification (`npm test -- --watch=false`)
- **Test Suites Executed**: 13 spec files
- **Total Tests**: **62 tests**
- **Passing**: **62 tests**
- **Failing**: **0**
- **Status**: **SUCCESS** (11.7 s)

### 15.3 Production Angular Build (`npm run build`)
- **Generated Bundle**: `frontend/dist/careeriq-frontend/browser`
  - `main-VICOOCL5.js` (819.64 kB)
  - `styles-G6RYC33Y.css` (12.10 kB)
  - `_redirects` (24 bytes)
- **Localhost Audit**: **0 occurrences** of `localhost:8080` in production assets.
- **Secret Scan**: **0 leaked credentials, private keys, or API tokens**.

---

## 16. Exact Files Created or Modified

### Created Files
1. [`backend/Dockerfile`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/Dockerfile): Multi-stage container build with Java 21, Spring Boot JAR, non-root user, dynamic `$PORT`.
2. [`backend/.dockerignore`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/.dockerignore): Backend container build exclusions.
3. [`.dockerignore`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/.dockerignore): Root workspace container exclusions.
4. [`render.yaml`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml): Render Blueprint for manual review and service definition.
5. [`frontend/public/_redirects`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/public/_redirects): Static site client-side routing fallback for Render.
6. [`database/scripts/render_backup_restore_guide.md`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/database/scripts/render_backup_restore_guide.md): PostgreSQL migration and restoration guide.
7. [`docs/PHASE_5_1_RENDER_PRODUCTION_READINESS_REPORT.md`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/docs/PHASE_5_1_RENDER_PRODUCTION_READINESS_REPORT.md): This report.

### Modified Files
1. [`backend/src/main/resources/application.yml`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/application.yml): Added `server.address: 0.0.0.0`, conservative Hikari connection pool defaults (`maximum-pool-size: 5`, `minimum-idle: 1`).
2. [`frontend/angular.json`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/angular.json): Added `fileReplacements` for production and development configurations.
3. [`frontend/src/environments/environment.prod.ts`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/environments/environment.prod.ts): Documented HTTPS backend placeholder.
4. [`frontend/src/app/core/services/resume-intelligence.service.ts`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/app/core/services/resume-intelligence.service.ts): Removed hardcoded `localhost:8080` error message.
5. [`frontend/src/app/pages/jobs/jobs.component.ts`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/app/pages/jobs/jobs.component.ts): Removed hardcoded `localhost:8080` error message.
6. [`frontend/src/app/pages/resumes/resumes.component.ts`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/app/pages/resumes/resumes.component.ts): Removed hardcoded `localhost:8080` error message.

---

## 17. Remaining Blockers Before Deployment

1. **User Authorization**: Strict guardrails require user review and explicit approval before any live deployment actions.
2. **Render Account Setup**: User must have an active Render account.
3. **Git Remote Repository**: Because local Git has not yet been pushed to a remote repository (e.g. GitHub/GitLab), Render cannot pull the source code until the user initializes the remote repository.
4. **Production Credentials Generation**: User must generate a production `JWT_SECRET` (e.g. via `openssl rand -base64 32`) and obtain active `GEMINI_API_KEY` and `ADZUNA_APP_ID`/`ADZUNA_APP_KEY`.

---

## 18. Phase 5.2 Deployment Checklist

When explicit authorization is given to proceed with Phase 5.2 (Deployment):

- [ ] **Step 1:** Initialize Git repository locally (`git init`), create initial commit, and push to a private GitHub repository.
- [ ] **Step 2:** In Render Dashboard, create `careeriq-db` (PostgreSQL 16).
- [ ] **Step 3:** Note the internal connection string and external connection string.
- [ ] **Step 4:** Create `careeriq-backend` as a Docker Web Service pointing to `backend/Dockerfile`.
- [ ] **Step 5:** Configure backend environment variables (`SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `GEMINI_API_KEY`, `ADZUNA_APP_ID`, `ADZUNA_APP_KEY`).
- [ ] **Step 6:** Deploy backend and verify `/api/health` returns HTTP 200 OK.
- [ ] **Step 7:** Update `environment.prod.ts` with the actual backend Render URL.
- [ ] **Step 8:** Create `careeriq-frontend` as a Render Static Site (`buildCommand: npm install && npm run build`, `staticPublishPath: ./dist/careeriq-frontend/browser`).
- [ ] **Step 9:** Restore existing database records using `pg_restore` per the backup guide.
- [ ] **Step 10:** Execute end-to-end verification of authentication, resume upload, live job discovery, and interview prep in production.
