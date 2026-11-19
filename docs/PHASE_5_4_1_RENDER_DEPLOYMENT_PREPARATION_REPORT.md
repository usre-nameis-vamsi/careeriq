# CareerIQ — Phase 5.4.1: Render Deployment Preparation & Infrastructure Audit Report

**Date:** 2026-11-19
**Project:** CareerIQ
**Target Repository:** [https://github.com/usre-nameis-vamsi/careeriq.git](https://github.com/usre-nameis-vamsi/careeriq.git)
**Target Cloud Platform:** Render ([https://render.com](https://render.com))
**Deployment Tooling:** Infrastructure-as-Code via Blueprint ([render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml))
**Status:** Audit Complete — Pre-Deployment Verified (Strictly Zero Cloud Operations Executed)

---

## 1. Executive Summary & Architecture Verification

CareerIQ has undergone an exhaustive infrastructure-as-code and pre-deployment readiness audit to prepare for its first live deployment on Render. In accordance with strict safety directives, **no cloud services, databases, or object storage buckets were created, no charges were incurred, and no real credentials or production data were manipulated**.

### Preserved Technology Stack & Architecture

| Tier / Component | Technology Specification | Verification Status |
| :--- | :--- | :--- |
| **Backend Framework** | Java 21 LTS + Spring Boot 3.3.5 | `VERIFIED` |
| **Build & Tooling** | Maven Wrapper (`./mvnw`), Multi-stage Docker | `VERIFIED` |
| **Database** | PostgreSQL 16 (Render Managed) | `VERIFIED` |
| **Schema Migration** | Flyway 10.x (Migrations V1 through V8) | `VERIFIED` |
| **ORM & Validation** | Hibernate 6.5 (`ddl-auto: validate`) | `VERIFIED` |
| **Frontend Framework** | Angular 21 (Application Builder, Standalone) | `VERIFIED` |
| **Authentication** | Stateless JWT (HMAC-SHA256, BCrypt, 24h expiry) | `VERIFIED` |
| **AI Engine** | Google Gemini API (`gemini-1.5-flash`) | `VERIFIED` |
| **Job Providers** | Adzuna REST API + Remotive Public API | `VERIFIED` |
| **Resume Storage** | Cloudflare R2 (S3-Compatible Object Storage) | `VERIFIED` |
| **Notification Engine** | Spring Mail (SMTP with graceful offline fallback) | `VERIFIED` |

---

## 2. Blueprint Validation (`render.yaml`)

The root Render Blueprint specification ([render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml)) was audited against official Render Blueprint schema standards.

### Service & Database Declarations

```mermaid
graph TD
    Client["User Browser / Mobile Device"] --> Static["Static Frontend (careeriq-frontend)<br/>Angular 21 SPA CDN"]
    Static -->|"REST / HTTPS (CORS)"| Backend["Backend Web Service (careeriq-backend)<br/>Spring Boot 3.3.5 (Java 21)"]
    Backend -->|"Internal VPC (5432)"| DB[("Managed Database (careeriq-db)<br/>PostgreSQL 16")]
    Backend -->|"AWS SDK v2 (S3 API)"| R2["Cloudflare R2 Object Storage<br/>(careeriq-resumes)"]
    Backend -->|"HTTPS REST"| Gemini["Google Gemini API<br/>(AI Intelligence)"]
    Backend -->|"HTTPS REST"| Adzuna["Adzuna Job API<br/>(Live Opportunities)"]
    Backend -->|"SMTP (587 / TLS)"| Mail["External SMTP Relay<br/>(Password Reset)"]
```

### Detailed Component Analysis

#### 1. PostgreSQL Database (`careeriq-db`)
- **Name:** `careeriq-db`
- **Database Name:** `careeriq_db`
- **User:** `careeriq_user`
- **Plan:** `free` (`FIX REQUIRED` for production persistence)
  > [!WARNING]
  > Render Free PostgreSQL databases automatically expire and are permanently wiped after 30 days. For production, the plan must be set to `starter` ($7/mo) to ensure data persistence and automated daily backups.
- **Region:** `oregon` (`VERIFIED` — co-located with backend web service).
- **IP Allow List:** `[]` (`VERIFIED` — restricts database access exclusively to internal Render services on the private network).

#### 2. Backend Web Service (`careeriq-backend`)
- **Type:** `web`, Runtime: `docker`
- **Docker Context & Path:** `dockerContext: ./backend`, `dockerfilePath: ./backend/Dockerfile` (`VERIFIED` — valid relative paths).
- **Plan:** `free` (512 MB RAM limit, idle spin-down) / Recommended: `starter` ($7/mo).
- **Region:** `oregon` (`VERIFIED` — matches database region for ultra-low latency internal traffic).
- **Auto Deploy:** `autoDeploy: false` (`VERIFIED` — prevents inadvertent automatic rebuilds).
- **Health Check Path:** `/api/health` (`VERIFIED` — maps to `HealthCheckController.java`, returning unauthenticated `UP` status).
- **Database Connection Injection:** Uses `fromDatabase` for properties `host`, `port`, `database`, `user`, and `password`. Render resolves these dynamically during container instantiation (`VERIFIED`).
- **Connection Pooling:** `DB_POOL_MAX_SIZE: "5"`, `DB_POOL_MIN_IDLE: "1"` (`VERIFIED` — conservatively sized to avoid exhausting database connection limits).

#### 3. Frontend Static Site (`careeriq-frontend`)
- **Type:** `web`, Runtime: `static`
- **Root Directory:** `rootDir: frontend` (`VERIFIED`).
- **Build Command:** `npm install && npm run build` (`VERIFIED`).
- **Publish Path:** `staticPublishPath: ./dist/careeriq-frontend/browser` (`VERIFIED` — correctly resolves relative to `rootDir`).
- **Auto Deploy:** `autoDeploy: false` (`VERIFIED`).
- **Security Headers:** `X-Frame-Options: SAMEORIGIN`, `X-Content-Type-Options: nosniff` (`VERIFIED`).
- **Client-Side SPA Routing Rewrite:** `routes: [{ type: rewrite, source: /*, destination: /index.html }]` (`VERIFIED` — prevents 404s on browser reloads).

---

## 3. Production Environment Variables Checklist

Below is the verified checklist of backend and frontend environment variables required for deployment.

### Backend Environment Variables (`careeriq-backend`)

| Variable Name | Required | Default / Blueprint Value | Description & Classification |
| :--- | :---: | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | **YES** | `prod` | `VERIFIED` — Enforces strict production security, disables local `.env` and Windows registry fallbacks. |
| `PORT` | **YES** | `8080` (Dynamic) | `VERIFIED` — Injected dynamically by Render runtime; Dockerfile entrypoint binds to `${PORT:-8080}`. |
| `SERVER_ADDRESS` | **YES** | `0.0.0.0` | `VERIFIED` — Binds server to all container network interfaces. |
| `DB_HOST` | **YES** | `fromDatabase: host` | `VERIFIED` — Render internal PostgreSQL private hostname (`dpg-...`). |
| `DB_PORT` | **YES** | `fromDatabase: port` | `VERIFIED` — Render internal PostgreSQL port (`5432`). |
| `DB_NAME` | **YES** | `fromDatabase: database` | `VERIFIED` — Target database name (`careeriq_db`). |
| `DB_USERNAME` | **YES** | `fromDatabase: user` | `VERIFIED` — Target database user (`careeriq_user`). |
| `DB_PASSWORD` | **YES** | `fromDatabase: password` | `VERIFIED` — Target database password generated by Render. |
| `DB_POOL_MAX_SIZE` | **YES** | `5` | `VERIFIED` — Maximum HikariCP pool size. |
| `DB_POOL_MIN_IDLE` | **YES** | `1` | `VERIFIED` — Minimum idle connections. |
| `JWT_SECRET` | **YES** | `generateValue: true` | `VERIFIED` — High-entropy 256-bit signing key generated automatically by Render or set manually. |
| `JWT_EXPIRATION_MS` | **YES** | `86400000` | `VERIFIED` — JWT validity duration in milliseconds (24 hours). |
| `CORS_ALLOWED_ORIGINS` | **YES** | `https://careeriq-frontend.onrender.com` | `VERIFIED` — Explicit HTTPS frontend origin; wildcard and localhost are forbidden in production. |
| `FRONTEND_URL` | **YES** | *(MISSING IN BLUEPRINT)* | `FIX REQUIRED` — Base URL for password reset links; defaults to `localhost:4200` if omitted. Must be set to `https://careeriq-frontend.onrender.com`. |
| `GEMINI_API_KEY` | **YES** | `sync: false` | `MANUAL SETUP REQUIRED` — Google Gemini API key entered securely via Render Dashboard. |
| `GEMINI_MODEL` | NO | `gemini-1.5-flash` | `VERIFIED` — Default high-performance, cost-effective Gemini model. |
| `ADZUNA_APP_ID` | **YES** | `sync: false` | `MANUAL SETUP REQUIRED` — Adzuna Developer Application ID entered via Render Dashboard. |
| `ADZUNA_APP_KEY` | **YES** | `sync: false` | `MANUAL SETUP REQUIRED` — Adzuna Developer Application Key entered via Render Dashboard. |
| `ADZUNA_COUNTRY` | NO | `in` | `VERIFIED` — Primary job market query country code. |
| `REMOTIVE_ENABLED` | NO | `true` | `VERIFIED` — Enables free remote job listings provider. |
| `R2_ENABLED` | **YES** | `true` | `VERIFIED` — Strictly activates Cloudflare R2 object storage. |
| `R2_ACCOUNT_ID` | **YES** | `sync: false` | `MANUAL SETUP REQUIRED` — Cloudflare Account ID (32-hex string). |
| `R2_ACCESS_KEY_ID` | **YES** | `sync: false` | `MANUAL SETUP REQUIRED` — Cloudflare R2 API Token Access Key ID. |
| `R2_SECRET_ACCESS_KEY` | **YES** | `sync: false` | `MANUAL SETUP REQUIRED` — Cloudflare R2 API Token Secret Access Key. |
| `R2_BUCKET_NAME` | **YES** | `careeriq-resumes` | `VERIFIED` — Target Cloudflare R2 private bucket name. |
| `R2_ENDPOINT` | NO | `sync: false` | `VERIFIED` — Optional; auto-derived as `https://<account-id>.r2.cloudflarestorage.com` if omitted. |
| `UPLOAD_DIR` | NO | `uploads/resumes` | `VERIFIED` — Ephemeral container fallback directory (blocked in production). |
| `SPRING_MAIL_HOST` | NO* | *(Not defined)* | `MANUAL SETUP REQUIRED` — SMTP host (e.g., `smtp.sendgrid.net`). If absent, simulated mode logs dispatch. |
| `SPRING_MAIL_PORT` | NO* | `587` | `MANUAL SETUP REQUIRED` — SMTP submission port. |
| `SPRING_MAIL_USERNAME` | NO* | *(Not defined)* | `MANUAL SETUP REQUIRED` — SMTP account username / API user. |
| `SPRING_MAIL_PASSWORD` | NO* | *(Not defined)* | `MANUAL SETUP REQUIRED` — SMTP account password / API key. |
| `APP_MAIL_FROM` | NO* | `noreply@careeriq.com` | `MANUAL SETUP REQUIRED` — Verified sender email address. |

*\*Note: Spring Mail variables are optional for startup, but required for live password reset emails.*

---

## 4. Database Preparation

### 1. Connection Architecture
The Spring Boot datasource configuration in [application.yml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/application.yml) dynamically resolves Render's database properties:
```yaml
url: ${DB_URL:${SPRING_DATASOURCE_URL:jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:careeriq_db}${DB_SSL_QUERY:}}}
username: ${DB_USERNAME:${SPRING_DATASOURCE_USERNAME:${POSTGRES_USER:postgres}}}
password: ${DB_PASSWORD:${SPRING_DATASOURCE_PASSWORD:${POSTGRES_PASSWORD:}}}
```
- **Internal Private Networking:** Render web services and PostgreSQL instances in the same region communicate across an internal private network using the hostname `dpg-<id>-a` on port `5432`.
- **SSL Behavior:** Internal traffic does not require SSL; external database connections enforce `sslmode=require`.

### 2. Migration Pipeline (Flyway V1 - V8)
The migration pipeline executes on container startup before Hibernate entity validation:
1. `V1__initial_schema.sql`: Core users and roles schema.
2. `V2__resume_management.sql`: Resumes metadata and versioning.
3. `V3__phase3_core_schema.sql`: Job applications, stages, history, notes, and timeline.
4. `V4__phase3_5_auth_and_user_isolation.sql`: User data isolation and password reset tokens.
5. `V5__resume_intelligence.sql`: ATS scores, keyword matching, and resume intelligence.
6. `V6__job_intelligence.sql`: Job search indexing, salary tracking, and company caching.
7. `V7__interview_quizzes_profile_personalization.sql`: Quizzes, questions, results, curriculum tracking.
8. `V8__interview_difficulty_progress.sql`: Category difficulty progression.

### 3. Hibernate Schema Validation
- `spring.jpa.hibernate.ddl-auto: validate` is strictly enforced.
- Hibernate verifies entity mapping against existing tables; it is strictly prohibited from executing DDL statements (`CREATE`, `ALTER`, `DROP`).

### 4. Backup & Disaster Recovery
- **Render Starter PostgreSQL Plan ($7/mo):** Provides automated daily snapshots retained for 7 days with point-in-time recovery.
- **Render Free Plan:** Zero automated backups.
- **Disaster Recovery Proof:** In Phase 5.2.3, local verification proved that `pg_dump -F c` dumps (144 KB) restore cleanly into disposable databases with exit code 0 and 100% schema integrity.

---

## 5. Cloudflare R2 Persistent Storage Preparation

### 1. Private Bucket Design
- Resumes contain personally identifiable information (PII). Cloudflare R2 buckets must **never** have public read access enabled.
- All resume operations (upload, metadata inspection, parsing, and download) are authenticated and proxied through Spring Boot REST endpoints:
  - `POST /api/resumes/upload`
  - `GET /api/resumes/{id}/download`
- User Isolation: Object keys are partitioned strictly by user ID:
  `resumes/users/{userId}/{uuid}.{ext}`

### 2. Zero-Fallback Enforcement in Production
In [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java#L164-L169), production local storage fallback is strictly forbidden:
```java
if (isProduction()) {
    throw new FileStorageException(
        "Production environment strictly requires configured Cloudflare R2 persistent storage. " +
        "Local filesystem storage fallback is disabled in production to prevent data loss on ephemeral containers."
    );
}
```
If R2 credentials are missing or invalid in production, the backend refuses to store files on the ephemeral container disk and throws an immediate, descriptive error.

### 3. Restricted API Token Generation Procedure
To generate least-privilege credentials in Cloudflare:
1. Log into the Cloudflare Dashboard and navigate to **R2**.
2. Select **Manage R2 API Tokens** -> **Create API Token**.
3. **Token Name:** `careeriq-backend-prod`.
4. **Permissions:** `Object Read & Write` (Admin / Bucket creation permission not required).
5. **Bucket Scope:** `Apply to specific bucket only` -> Select `careeriq-resumes`.
6. **TTL:** Set appropriate rotation expiration or leave permanent according to organizational policy.
7. Copy the generated **Access Key ID** and **Secret Access Key**.
8. Input these values directly into the Render Dashboard under `R2_ACCESS_KEY_ID` and `R2_SECRET_ACCESS_KEY`.

---

## 6. SMTP Email Relay Preparation

### 1. Operational Mode
In [SmtpEmailService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/security/service/SmtpEmailService.java#L46-L70), email delivery is managed through Spring's `ObjectProvider<JavaMailSender>`:
- **Configured Mode:** When `SPRING_MAIL_HOST` is populated, real transactional emails are sent via TLS/STARTTLS over port 587.
- **Simulated Mode:** When `SPRING_MAIL_HOST` is omitted, the application starts up normally without error and logs a simulated dispatch notice. This prevents startup failures during initial testing.

### 2. Production SMTP Provider Setup
For real user password resets, configure an external SMTP service (SendGrid, Mailgun, AWS SES, or Gmail App Password):
- `SPRING_MAIL_HOST`: `smtp.sendgrid.net`
- `SPRING_MAIL_PORT`: `587`
- `SPRING_MAIL_USERNAME`: `apikey`
- `SPRING_MAIL_PASSWORD`: `<your-sendgrid-api-key>`
- `APP_MAIL_FROM`: `support@careeriq.com` (Must match a verified sender identity)
- `FRONTEND_URL`: `https://careeriq-frontend.onrender.com`

---

## 7. Frontend Static Site Preparation

### 1. Angular Production Build
- [angular.json](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/angular.json) default configuration is set to `production`.
- The build command `npm run build` runs `@angular/build:application` with script optimization, CSS minification, and full content hashing.
- Output Directory: `frontend/dist/careeriq-frontend/browser`.

### 2. Production API Base URL
- Currently, [environment.prod.ts](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/environments/environment.prod.ts) contains the placeholder:
  `apiBaseUrl: 'https://<your-render-backend-service>.onrender.com/api'`
- `FIX REQUIRED`: Before executing the frontend build on Render, this placeholder must be updated to the actual Render backend URL:
  `apiBaseUrl: 'https://careeriq-backend.onrender.com/api'`
  `backendUrl: 'https://careeriq-backend.onrender.com'`

### 3. SPA Routing & Fallback
- Dual-layer SPA rewrite protection is active:
  1. `render.yaml` route rewrite: `/* -> /index.html`
  2. `frontend/public/_redirects`: `/* /index.html 200`
- Guarantees that refreshing routes such as `/dashboard`, `/applications`, `/jobs`, and `/interview-prep` correctly render client-side without HTTP 404 errors.

### 4. Static Bundle Secret Audit
- Statically generated JavaScript bundles contain zero secrets, API keys, database credentials, or signing tokens.

---

## 8. Cost Estimate & Plan Assessment

### Tier Comparison for Production

| Service | Free Tier Limitations | Starter / Production Tier | Monthly Cost | Recommendation |
| :--- | :--- | :--- | :---: | :--- |
| **Backend Web Service** | • 512 MB RAM limit<br/>• Inactivity spin-down after 15m<br/>• ~50s cold-start delay<br/>• Shared 750 free hours/mo | • 512 MB RAM, 0.5 vCPU<br/>• Always-on (Zero spin-down)<br/>• Fast automated restarts | $7 / mo | **Starter Tier** ($7/mo)<br/>*(Upgrade to Standard $25/mo if concurrent PDF parsing exceeds 512 MB)* |
| **PostgreSQL Database** | • **DELETED after 30 days**<br/>• Zero automated backups<br/>• 1 GB storage, 256 MB RAM | • Persistent (Non-expiring)<br/>• Automated daily backups<br/>• 7-day retention & PITR | $7 / mo | **Starter Tier** ($7/mo)<br/>*(Critical: Never use Free DB for real user data)* |
| **Frontend Static Site** | • 100 GB monthly bandwidth<br/>• Free SSL, custom domains<br/>• Global CDN distribution | Same high performance | $0 / mo | **Free Tier** ($0/mo) |
| **Cloudflare R2** | • 10 GB storage free/mo<br/>• 1M Class A ops, 10M Class B ops<br/>• **$0 egress bandwidth fees** | Pay-as-you-go above 10 GB | $0 / mo | **Free Tier** ($0/mo) |
| **TOTAL** | *Unstable (Data loss after 30d, cold starts)* | **Stable Production Environment** | **$14 / mo** | **Starter Web + Starter DB** |

> [!IMPORTANT]
> The empirical local memory measurement of ~358 MB under moderate load demonstrates that CareerIQ boots and operates within 512 MB. However, Java Metaspace and Apache Tika document parsing spikes under high concurrency can consume additional native memory. Running on the Starter plan ($7/mo) guarantees no spin-downs, but monitoring memory in the Render Metrics dashboard is required.

---

## 9. Findings & Action Items

| Component | Item | Classification | Action Required |
| :--- | :--- | :---: | :--- |
| **Backend Service** | Add `FRONTEND_URL` to `render.yaml` | `FIX REQUIRED` | Add `FRONTEND_URL` pointing to `https://careeriq-frontend.onrender.com` in `render.yaml` envVars. |
| **Frontend Config** | Update `environment.prod.ts` | `FIX REQUIRED` | Replace `<your-render-backend-service>` placeholder with `careeriq-backend`. |
| **Database Plan** | Change PostgreSQL plan in `render.yaml` | `FIX REQUIRED` | Update `databases[0].plan` from `free` to `starter` ($7/mo) to prevent 30-day deletion. |
| **Cloudflare R2** | Create bucket `careeriq-resumes` | `MANUAL SETUP REQUIRED` | Create private bucket in Cloudflare dashboard; ensure public access is disabled. |
| **Cloudflare R2** | Generate restricted API token | `MANUAL SETUP REQUIRED` | Generate Object Read/Write token scoped to `careeriq-resumes`; copy Access Key and Secret. |
| **Render Dashboard** | Input AI & Job API keys | `MANUAL SETUP REQUIRED` | Enter `GEMINI_API_KEY`, `ADZUNA_APP_ID`, and `ADZUNA_APP_KEY` in Render backend envVars. |
| **Render Dashboard** | Input R2 credentials | `MANUAL SETUP REQUIRED` | Enter `R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, and `R2_SECRET_ACCESS_KEY` in Render backend envVars. |
| **Render Dashboard** | Optional SMTP credentials | `MANUAL SETUP REQUIRED` | Enter `SPRING_MAIL_*` credentials if live password reset emails are required. |
| **Git Deployment** | Auto-Deploy safety | `VERIFIED` | `autoDeploy: false` is configured across all services in `render.yaml`. |

---

## 10. Step-by-Step Manual Deployment Guide (Future Go-Live)

When authorized to deploy CareerIQ, follow these exact steps:

### Phase A: Prerequisites & External Cloud Setup
1. **Cloudflare R2 Setup:**
   - Log into Cloudflare Dashboard -> **R2** -> **Create bucket** named `careeriq-resumes`.
   - Ensure bucket permissions are **Private** (do not enable public domain).
   - Go to **Manage R2 API Tokens** -> **Create API Token**:
     - Name: `careeriq-render-prod`
     - Permissions: `Object Read & Write`
     - Scope: Specific bucket `careeriq-resumes`
   - Securely record: `Account ID`, `Access Key ID`, and `Secret Access Key`.
2. **AI & Job API Credentials:**
   - Obtain Google Gemini API Key from Google AI Studio.
   - Obtain Adzuna Developer Application ID and Application Key from Adzuna Developer Portal.

### Phase B: Code Configuration Alignment
1. In [frontend/src/environments/environment.prod.ts](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/frontend/src/environments/environment.prod.ts):
   - Set `apiBaseUrl: 'https://careeriq-backend.onrender.com/api'`
   - Set `backendUrl: 'https://careeriq-backend.onrender.com'`
2. In [render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml):
   - Set database plan to `starter`: `plan: starter`
   - Add `FRONTEND_URL: https://careeriq-frontend.onrender.com` to backend `envVars`.
3. Commit and push changes to GitHub repository:
   ```bash
   git commit -m "chore: align production environment URLs and Render Blueprint"
   git push origin main
   ```

### Phase C: Render Blueprint Deployment
1. Log into **Render Dashboard** ([dashboard.render.com](https://dashboard.render.com)).
2. Click **New +** -> **Blueprint**.
3. Connect repository: `https://github.com/usre-nameis-vamsi/careeriq`.
4. Branch: `main`.
5. Render will detect and parse [render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml), displaying the plan:
   - Database: `careeriq-db` (PostgreSQL 16)
   - Web Service: `careeriq-backend` (Docker)
   - Static Site: `careeriq-frontend` (Static)
6. Click **Apply**.
7. Render will automatically sequence resource creation:
   - First: PostgreSQL database is provisioned and connection parameters are generated.
   - Second: Web service and Static Site are created.

### Phase D: Populate Secrets in Render Dashboard
Navigate to the `careeriq-backend` service in the Render Dashboard -> **Environment**:
- Fill in the values flagged with `sync: false`:
  - `GEMINI_API_KEY`: `<your-gemini-key>`
  - `ADZUNA_APP_ID`: `<your-adzuna-id>`
  - `ADZUNA_APP_KEY`: `<your-adzuna-key>`
  - `R2_ACCOUNT_ID`: `<your-cloudflare-account-id>`
  - `R2_ACCESS_KEY_ID`: `<your-r2-access-key-id>`
  - `R2_SECRET_ACCESS_KEY`: `<your-r2-secret-access-key>`
  - *(Optional)* `SPRING_MAIL_*` SMTP credentials.
- Click **Save Changes**.

### Phase E: Trigger Initial Deployment & Health Verification
1. In `careeriq-backend`, click **Manual Deploy** -> **Deploy latest commit**.
2. Monitor backend build logs:
   - Temurin 21 JDK builder compiles JAR.
   - JRE 21 runtime image starts with non-root user `careeriq`.
   - Flyway executes migrations `V1` through `V8`.
   - Health check probe `/api/health` succeeds.
3. In `careeriq-frontend`, click **Manual Deploy** -> **Deploy latest commit**.
   - Angular build completes and assets publish to CDN.
4. Verify end-to-end functionality in browser:
   - Open `https://careeriq-frontend.onrender.com`.
   - Verify health indicator is green (`CONNECTED`).
   - Register a new user, log in, upload a sample resume, search jobs, and test an interview quiz.
