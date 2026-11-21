# CareerIQ — Phase 5.4.8: Strict Zero-Cost Deployment Plan

**Date:** 2026-11-21
**Project:** CareerIQ
**Target Architecture:** Angular 21 + Spring Boot 3.3.5 (Java 21) + PostgreSQL 16 + S3-Compatible Cloud Storage
**Mandate:** **₹0 ($0.00) Total Cost** — Zero paid subscriptions, zero credit/debit card requirement, zero unexpected charge risk
**Status:** Architecture Proposal & Configuration Draft (No cloud resources created, no files modified, awaiting approval)

---

## 1. Executive Summary & Zero-Cost Mandate

Phase 5.4.8 establishes a verified, zero-cost, card-free production deployment strategy for CareerIQ.

Under the previous Phase 5.4.2 plan, a Render Starter PostgreSQL database plan was specified at **$7/month (~₹580/month)** to avoid the 30-day expiration of Render's Free database. The updated requirement mandates that **CareerIQ must run at ₹0 forever without entering a credit or debit card on any platform**.

### Core Architecture Strategy:
1. **Frontend:** **Render Static Site (Free Tier)** — 100% free, no credit card required, served globally via CDN, zero cold starts, zero sleep.
2. **Backend:** **Render Web Service (Free Tier)** — 100% free, no credit card required, 750 free instance hours/month (covers 24/7 for 1 service), 512 MB RAM with container-aware JVM tuning.
3. **Database:** **Supabase Free Tier (Managed PostgreSQL 15/16)** — 100% free, no credit card required, 500 MB persistent database storage, full Flyway migration & Hibernate JPA compatibility. Replaces both the paid Render Starter ($7/mo) and the 30-day expiring Render Free DB.
4. **Persistent Resume Storage:** **Backblaze B2 (10 GB Free Tier)** or **Supabase Storage S3 (1 GB Free Tier)** — 100% free, no credit card required, private buckets, server-side authenticated access. Cloudflare R2 is excluded from activation because it requires a payment card.
5. **AI & Job APIs:** **Google AI Studio (Gemini 1.5 Flash Free Tier)** & **Adzuna API (Free Developer Tier)** — Free developer keys with zero card requirements.

---

## 2. Cloud Services Comparison Matrix

| Component | Service Provider & Tier | Cost | Card Required? | Free Limits & Quotas | Sleep / Pause Behavior | Persistence | Accidental Charge Risk |
| :--- | :--- | :---: | :---: | :--- | :--- | :--- | :---: |
| **Frontend** | **Render Static Site** (Free) | **₹0** | **NO** | 100 GB bandwidth / month; unlimited requests | **Never sleeps** (CDN edge cached) | Permanent (Git deploys) | **Zero** (Cannot incur charges) |
| **Backend** | **Render Web Service** (Free) | **₹0** | **NO** | 512 MB RAM, 0.1 CPU, 750 instance hours / month | **Spins down after 15 min** of inactivity | Ephemeral container disk | **Zero** (Cannot auto-upgrade without card) |
| **Database** | **Render Free PostgreSQL** | ₹0 | NO | 1 GB storage, expires in 30 days | Always active | **DELETED after 30 days** | **REJECTED (Data loss)** |
| **Database** | **Supabase Managed PostgreSQL** (Free) | **₹0** | **NO** | 500 MB storage, 2 GB bandwidth / month, 2 free projects | **Pauses after 7 days** of inactivity (1-click resume) | **Permanent** (No 30-day expiration) | **Zero** (Hard cap; refuses writes instead of billing) |
| **Storage** | **Cloudflare R2** (Free tier) | $0 | **YES (Card Required)** | 10 GB storage free | Never sleeps | Permanent | **REJECTED (Requires card activation)** |
| **Storage** | **Backblaze B2** (Free tier) | **₹0** | **NO** | 10 GB storage, 1 GB/day egress, free ingress | **Never sleeps** | **Permanent** (Private bucket) | **Zero** ($0 spending cap can be locked in dashboard) |
| **Storage** | **Supabase Storage S3** (Free tier) | **₹0** | **NO** | 1 GB file storage, 5 GB egress / month | Pauses with project if inactive 7 days | **Permanent** | **Zero** (Included in free Supabase plan) |

---

## 3. Layer-by-Layer Architecture & Compatibility Analysis

### 3.1 Frontend: Render Static Site (Angular 21)
- **Verified Card Requirement:** None. Render permits deploying static sites from public and private GitHub repositories without entering billing information.
- **Serving Model:** Static HTML, JavaScript chunks (`main-*.js`), CSS, and SVG assets are deployed directly to Render's global CDN.
- **Sleep Behavior:** CDN edge nodes never sleep. The landing page and static UI load instantaneously (< 200ms) regardless of backend state.
- **Routing:** Handled via client-side Angular router with a single rewrite rule (`/* -> /index.html`) in `render.yaml`.

### 3.2 Backend: Render Web Service (Spring Boot 3.3.5 / Java 21)
- **Verified Card Requirement:** None. Render grants 750 free Web Service hours per account per month without credit card verification.
- **Inactivity Sleep:** Render spins down free web services after **15 minutes of zero inbound HTTP traffic**.
  - **Cold Start Impact:** When an inactive backend receives a request, Render spins up the container. Cold start duration is approximately **30 to 50 seconds** for Java 21 / Spring Boot 3.3.5.
  - **Frontend UI Handling:** The Angular frontend already features an asynchronous health indicator pill (`app-navbar`) that displays a pulsing amber indicator (`Connecting...`) and polls `/api/health` until the service reports `UP`.
- **Memory Optimization (512 MB Constraint):**
  - CareerIQ's `Dockerfile` already implements container-aware JVM tuning:
    `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError`
  - Restricts heap allocation to ~384 MB, preserving ~128 MB for OS kernel, Metaspace, and native threads.
  - Hikari connection pool is configured to a conservative `maximum-pool-size: 5` and `minimum-idle: 1`.

### 3.3 Database: Supabase Free Tier Managed PostgreSQL
- **Why Render Free Database is Rejected:** Render's free PostgreSQL tier explicitly expires after 30 days and permanently purges all data.
- **Why Supabase Free PostgreSQL is Selected:**
  - **Verified No-Card Policy:** Account creation via GitHub/Google; zero card entry required.
  - **Persistent Storage:** 500 MB persistent storage on AWS infrastructure.
  - **PostgreSQL 15/16 Compatibility:** Native PostgreSQL dialect. Supports all existing Flyway migrations (`V1__initial_schema.sql` creates users, jobs, resumes, applications, match analyses).
  - **Hibernate Validation:** Compatible with `spring.jpa.hibernate.ddl-auto: validate`.
  - **Connection Mode:** Supabase provides two connection strings:
    1. **Transaction Pooler (Supavisor / pgBouncer) on port 6543:** Recommended for serverless and low-connection microservices.
    2. **Direct Connection / Session Pooler on port 5432:** Standard direct PostgreSQL connection with `sslmode=require`.
- **Inactivity Pausing (7 Days):**
  - Supabase automatically pauses projects after **7 consecutive days of zero database queries**.
  - If paused, the project is **not deleted**; clicking "Restore project" in the Supabase Dashboard reactivates it within ~1-2 minutes with 100% data intact.
  - Normal application usage or periodic health checks keep the project active indefinitely.

### 3.4 Storage: Backblaze B2 vs. Supabase Storage S3
Both storage options satisfy the ₹0 and zero-card mandate:

#### Option A: Backblaze B2 (Recommended — Primary Provider)
- **10 GB Free Storage** (~20,000 standard resumes).
- **100% Card-Free:** Backblaze B2 free tier requires only an email address; no credit card required to create private buckets or generate S3 Application Keys.
- **Zero Charge Protection:** Backblaze provides an explicit **Spending Cap** setting in the dashboard. Users can lock the cap at **$0.00/month**, which physically prevents any billing if free limits are reached.
- **Zero Code Changes:** CareerIQ's Phase 5.4.4 implementation (`B2Properties`, `B2ClientConfig`, `B2StorageService`) is already compiled, tested, and 100% verified against B2.

#### Option B: Supabase Storage S3 (Alternative Zero-Cost Provider)
- **1 GB Free Storage** (~2,000 standard resumes).
- **100% Card-Free:** Hosted inside the same Supabase project as the database.
- **S3 Protocol Compatibility:** Supabase exposes an S3-compatible API (`https://<project-ref>.supabase.co/storage/v1/s3`) with S3 Access Keys.
- **Seamless Portability:** Because CareerIQ's `B2StorageService` uses the standard AWS SDK v2 with configurable endpoints, it can connect to Supabase Storage by simply setting `B2_ENDPOINT=https://<project-ref>.supabase.co/storage/v1/s3` with no code edits.

#### Option C: Cloudflare R2 (Legacy / Fallback Only)
- **Status:** **EXCLUDED FROM NEW PROVISIONING**. Cloudflare R2 mandates adding a credit or debit card to activate an R2 subscription, even though the monthly usage is free.
- **Backward Compatibility Preserved:** In `FileStorageService.java`, R2 fallback code remains dormant (`r2Properties.isConfigured()` returns false if R2 keys are omitted), ensuring existing code never fails when R2 is inactive.

---

## 4. Exact Proposed Configuration Changes (render.yaml)

To eliminate the $7/month Render Starter database and switch to external Supabase PostgreSQL, `render.yaml` will be updated as follows:

### Diff Preview: `render.yaml`
```yaml
# ==============================================================================
# CareerIQ — Render Infrastructure Blueprint (render.yaml)
# STRICT ZERO-COST DEPLOYMENT (₹0 / $0.00) — NO CREDIT CARD REQUIRED
# ==============================================================================

# Note: The 'databases:' section has been REMOVED.
# - Render Starter Database ($7/mo) is eliminated.
# - Render Free Database (30-day auto-delete) is avoided.
# - Production database is hosted on Supabase Free PostgreSQL (500 MB persistent, zero card).

services:
  # ----------------------------------------------------------------------------
  # Backend Web Service (Spring Boot 3.3.5 / Java 21 LTS Container)
  # ----------------------------------------------------------------------------
  - type: web
    name: careeriq-backend
    runtime: docker
    dockerfilePath: ./backend/Dockerfile
    dockerContext: ./backend
    plan: free # Render Free Web Service (512 MB RAM, 750 free hours/mo, zero card)
    region: oregon
    autoDeploy: false # Manual deployment required; prevents accidental triggers
    healthCheckPath: /api/health
    envVars:
      - key: SPRING_PROFILES_ACTIVE
        value: prod
      - key: PORT
        value: 8080
      - key: SERVER_ADDRESS
        value: 0.0.0.0

      # ------------------------------------------------------------------------
      # External PostgreSQL Database (Supabase Free Tier)
      # ------------------------------------------------------------------------
      - key: DB_HOST
        sync: false # e.g., aws-0-ap-south-1.pooler.supabase.com (Enter in Render Dashboard)
      - key: DB_PORT
        value: "6543" # Supabase transaction pooler port (or 5432 direct)
      - key: DB_NAME
        value: "postgres"
      - key: DB_USERNAME
        sync: false # e.g., postgres.<project-ref> (Enter in Render Dashboard)
      - key: DB_PASSWORD
        sync: false # Master database password created during Supabase project setup
      - key: DB_SSL_QUERY
        value: "?sslmode=require" # Enforces TLS encrypted connection to Supabase

      # Connection pool conservative tuning for 512 MB container & pooled DB
      - key: DB_POOL_MAX_SIZE
        value: "5"
      - key: DB_POOL_MIN_IDLE
        value: "1"

      # JWT Production Security
      - key: JWT_SECRET
        generateValue: true # Render securely auto-generates a 256-bit secret for free
      - key: JWT_EXPIRATION_MS
        value: "86400000" # 24 hours

      # Production CORS & Frontend Base URL
      - key: CORS_ALLOWED_ORIGINS
        value: "https://careeriq-frontend.onrender.com"
      - key: FRONTEND_URL
        value: "https://careeriq-frontend.onrender.com"

      # External APIs (Free Developer Tiers — Zero Card Required)
      - key: GEMINI_API_KEY
        sync: false # Google AI Studio free tier key
      - key: GEMINI_MODEL
        value: gemini-1.5-flash
      - key: ADZUNA_APP_ID
        sync: false # Free Adzuna developer app id
      - key: ADZUNA_APP_KEY
        sync: false # Free Adzuna developer app key
      - key: ADZUNA_COUNTRY
        value: in
      - key: REMOTIVE_ENABLED
        value: "true"
      - key: UPLOAD_DIR
        value: uploads/resumes

      # Cloudflare R2 (Disabled in zero-card environment; preserved for fallback)
      - key: R2_ENABLED
        value: "false"

      # Backblaze B2 Persistent Object Storage (Primary Provider — 10 GB Free Tier, Zero Card)
      - key: B2_ENABLED
        value: "true"
      - key: B2_ENDPOINT
        value: "https://s3.us-east-005.backblazeb2.com"
      - key: B2_REGION
        value: "us-east-005"
      - key: B2_BUCKET
        value: "careeriq-private-storage-2026"
      - key: B2_KEY_ID
        sync: false # B2 Application Key ID (Enter in Render Dashboard)
      - key: B2_APPLICATION_KEY
        sync: false # B2 Application Key Secret (Enter in Render Dashboard)

  # ----------------------------------------------------------------------------
  # Frontend Static Site (Angular 21 SPA)
  # ----------------------------------------------------------------------------
  - type: web
    name: careeriq-frontend
    runtime: static
    rootDir: frontend
    buildCommand: npm install && npm run build
    staticPublishPath: ./dist/careeriq-frontend/browser
    autoDeploy: false # Manual deployment required
    headers:
      - path: /*
        name: X-Frame-Options
        value: SAMEORIGIN
      - path: /*
        name: X-Content-Type-Options
        value: nosniff
    routes:
      - type: rewrite
        source: /*
        destination: /index.html
```

---

## 5. Accidental Charge Prevention & Safe Guardrails

To strictly enforce ₹0 spend with zero risk of unexpected bills:

1. **Absence of Payment Credentials:**
   - Because no credit or debit card is registered on Render, Supabase, Backblaze, Google AI Studio, or Adzuna, **it is physically and contractually impossible for any platform to charge you money**.
2. **Backblaze Spending Cap:**
   - In Backblaze B2: Navigate to **Billing** -> **Caps & Alerts** -> Set daily and monthly spending caps to **$0.00**. If storage exceeds 10 GB, uploads will be rejected with an S3 error rather than billed.
3. **Supabase Quota Hard Caps:**
   - In Supabase Free Tier: If database size reaches 500 MB or bandwidth reaches 2 GB, Supabase restricts further writes/egress with standard PostgreSQL quota errors; it **never auto-upgrades to Pro or charges fees**.
4. **Render Free Tier Instance Limits:**
   - Render provides 750 free instance hours per month. If a user runs multiple free services that exceed 750 cumulative hours, Render simply suspends the service until the next calendar month begins. It never charges without an explicit upgrade with payment card.
5. **Render Blueprint Auto-Deploy Disabled:**
   - `autoDeploy: false` prevents code pushes from automatically triggering builds or spinning up extra preview instances.

---

## 6. Known Trade-Offs & Limitations at Zero Cost

| Limitation | Impact | Mitigation / Workaround |
| :--- | :--- | :--- |
| **Backend Cold Start (15 min inactivity)** | First request to backend takes 30-50 seconds to respond after idle period. | Frontend navbar displays `Connecting...` status pill with retry logic. Subsequent requests are fast. |
| **Supabase 7-Day Inactivity Pause** | Project pauses if no queries occur for 7 consecutive days. | One click "Restore" in Supabase Dashboard reactivates in 1-2 minutes. Normal periodic use keeps it awake. |
| **512 MB Container Memory** | Container risks OOM kill if Spring Boot heap expands uncontrolled. | Dockerfile pre-configured with `-XX:MaxRAMPercentage=75.0 -XX:+UseSerialGC` to keep memory within 384 MB heap + 128 MB native. |
| **10 GB Storage Limit** | Storage capacity limited to ~20,000 resumes. | More than sufficient for evaluation, testing, portfolio, and early production usage. |
| **Gemini 1.5 Flash Free Quota** | Limited to 15 requests/minute and 1,500 requests/day. | Application features client-side caching and fallback heuristics for ATS parsing and job matching. |

---

## 7. Step-by-Step Provisioning Guide (When Approved)

When ready to proceed, the zero-cost setup follows these verified steps:

### Step 1: Create Supabase Free Project (Database)
1. Go to [supabase.com](https://supabase.com) and sign in using your GitHub account (no card required).
2. Click **New Project** -> Name: `careeriq-db` -> Generate and save a strong database password.
3. Select region (e.g. `South Asia (Mumbai)` or `US East`).
4. In Project Settings -> **Database** -> Copy the **Connection String** (URI or parameters for port 6543 / 5432).

### Step 2: Create Backblaze B2 Free Bucket (Storage)
1. Go to [backblaze.com](https://www.backblaze.com/b2/cloud-storage.html) and create a free account (no card required).
2. Click **Create a Bucket** -> Name: `careeriq-private-storage-2026` -> Privacy: **Private**.
3. Under **Caps & Alerts**, set spending cap to **$0.00**.
4. Under **Application Keys**, generate an Application Key restricted to `careeriq-private-storage-2026` with Read/Write permissions. Save `keyID` and `applicationKey`.

### Step 3: Apply `render.yaml` Changes in Repository
1. Update `render.yaml` with the zero-cost blueprint above.
2. Commit and push changes to GitHub.

### Step 4: Deploy Blueprint on Render
1. Go to [render.com](https://render.com) and sign in via GitHub (no card required).
2. Click **New +** -> **Blueprint**.
3. Select `usre-nameis-vamsi/careeriq` repository.
4. Render detects `careeriq-backend` and `careeriq-frontend`.
5. In the dashboard prompts, enter the secret environment variables (`DB_HOST`, `DB_USERNAME`, `DB_PASSWORD`, `B2_KEY_ID`, `B2_APPLICATION_KEY`, `GEMINI_API_KEY`, `ADZUNA_APP_ID`, `ADZUNA_APP_KEY`).
6. Click **Apply Blueprint** to start the first manual deployment.

---

## 8. Status & Awaiting Review

- All technical parameters have been audited against official vendor documentation.
- **No files have been modified yet.**
- Please review this plan and indicate your approval to update `render.yaml` for the zero-cost deployment.
