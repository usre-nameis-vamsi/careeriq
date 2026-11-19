# CareerIQ — Phase 5.0 & 5.0.1 Security Audit & Final Production Remediation Report

**Document Title:** CareerIQ Phase 5.0 & 5.0.1 Security Audit, Production Hardening & Remediation  
**Audit Date:** November 17, 2026  
**Project:** CareerIQ (Your Career. Your Intelligence. Your Next Opportunity.)  
**Security Status:** Complete — Zero Exposed Hardcoded Secrets in Production Source  
**Deployment Readiness Assessment:** Pre-deployment Hardening Complete; Ready for Pre-deployment Configuration (DO NOT DEPLOY YET)

---

## 1. Audit Overview & Scope

A comprehensive security audit, Git history verification, and production remediation were conducted across the entire CareerIQ codebase prior to any production deployment activities. The audit examined all source code, configuration files, database migration scripts, environment templates, test harnesses, documentation, dependencies, and production build distribution artifacts.

### 1.1 Project Directories Inspected
- `backend/` (`backend/src/main/java`, `backend/src/main/resources`, `backend/src/test/java`, `backend/src/test/resources`)
- `frontend/` (`frontend/src/app`, `frontend/src/environments`, `frontend/public`, `frontend/dist`)
- `database/` (`database/scripts`, `backend/src/main/resources/db/migration`)
- `docs/` (Architecture guides, phase reports, diagnostic checklists)
- Root workspace (`/`, configuration files, `.env`, `.env.example`, `.gitignore`, `README.md`, `scratch/`)

### 1.2 File Types Inspected
- Java source: `.java`
- Configuration & Properties: `.properties`, `.yml`, `.yaml`, `.xml`, `.json`, `.config`
- Web & Frontend: `.ts`, `.js`, `.html`, `.css`, `.scss`
- Database: `.sql`
- Environment & Scripts: `.env`, `.env.*`, `.ps1`, `.bat`, `.sh`
- Documentation: `.md`, `.txt`, `.log`
- Build artifacts: `pom.xml`, `package.json`, production bundles in `dist/`

### 1.3 Sensitive Information Categories Scanned
1. **Database Credentials**: PostgreSQL usernames, passwords, JDBC connection strings, credentials in maintenance or test scripts.
2. **Third-Party API Credentials**: Google Gemini API keys (`AIzaSy...`), Adzuna Application IDs and Keys, Remotive endpoints, bearer tokens.
3. **Authentication & Cryptographic Secrets**: JWT signing keys/secrets, HMAC-SHA256 secrets, session keys, reset password tokens, BCrypt hashes.
4. **Cloud & Infrastructure Secrets**: AWS access keys, GitHub personal access tokens, private keys (`.pem`, `.key`, `.p12`), SSL/TLS certificates.
5. **Operational Leaks**: Unsanitized exception messages in HTTP responses, credentials printed in startup logs or debug output.

---

## 2. Summary of Confirmed Findings by Category

| # | Finding Category | Location | Severity | Description | Status |
|---|---|---|---|---|---|
| 1 | **Database Credentials** | `scratch/check_db.js:7` | **HIGH** | Hardcoded PostgreSQL database password in local database verification scratch script. | **FIXED** (Script parameterized with `process.env.DB_PASSWORD`) |
| 2 | **Authentication Secrets** | `JwtTokenProvider.java` & `SecurityConfig.java` | **HIGH** | Predictable fallback secret and absence of strict environment-specific validation. | **FIXED** (Strict production enforcement, minimum 32 chars, placeholder rejection, ephemeral forbidden in prod) |
| 3 | **CORS Configuration** | `SecurityConfig.java:86` & `application.yml` | **MEDIUM** | Hardcoded `http://localhost:*` CORS origin patterns. | **FIXED** (Parameterized via `app.cors.allowed-origins` and `CORS_ALLOWED_ORIGINS` env var) |
| 4 | **Password Reset Token Delivery** | `AuthService.java:241` | **HIGH** | `resetToken` was returned in HTTP JSON response to unauthenticated `/api/auth/forgot-password` callers. | **FIXED** (Suppressed in production profile; token only returned in non-prod dev/test environments) |
| 5 | **Entity Serialization Exposure** | `User.java:37,43` & `UserPrincipal.java:64` | **MEDIUM** | Missing `@JsonIgnore` on `password` and `resetPasswordToken` fields in Hibernate entity. | **FIXED** (Annotated with `@JsonIgnore` preventing Jackson serialization) |
| 6 | **API Credential Exposure via Exceptions** | `AdzunaJobProvider.java:197,202` | **MEDIUM** | `e.getMessage()` from RestClient HTTP failures could include query strings containing `app_key` and `app_id`. | **FIXED** (Added `sanitizeErrorMessage()` scrubbing `app_key` and `app_id` before logging/throwing) |
| 7 | **API Credential Exposure via Exceptions** | `GeminiService.java:271,274` | **LOW** | Potential leak of `x-goog-api-key` header or parameter in unexpected exception strings. | **FIXED** (Added `sanitizeErrorMessage()` masking resolved API key from logs and `AiException`) |
| 8 | **Documentation Secrets** | `.env.example:17` | **MEDIUM** | Predictable JWT secret string committed in example template. | **FIXED** (Replaced with secure placeholder `generate_a_secure_random_secret_at_least_256_bits`) |
| 9 | **Documentation Placeholders** | `backend/README.md:71,85`, `database/README.md:67`, `README.md:79` | **LOW** | Literal sample password `"YourPostgresPassword"` in setup documentation. | **FIXED** (Normalized to standardized `<your_database_password_here>`) |
| 10 | **Git Tracking Rules** | `.gitignore` (Root) | **HIGH** | Root `.gitignore` lacked recursive wildcard rules for nested `.env` files, logs, and cryptographic keys. | **FIXED** (Updated root `.gitignore` with comprehensive multi-layer exclusions) |
| 11 | **Environment Templates** | `backend/` & `frontend/` | **LOW** | Missing isolated environment templates in backend and frontend subdirectories. | **FIXED** (Created `backend/.env.example`, `frontend/.env.example`, `environment.prod.ts`) |

---

## 3. Detailed Technical Remediation & Audit Findings

### 3.1 Strict JWT Production Enforcement (`JwtTokenProvider.java` & `SecurityConfig.java`)
- **Environment-Aware Initialization**:
  - `JwtTokenProvider` inspects the active Spring Boot profile (`prod`, `production`, `test`, `dev`, `default`) via `org.springframework.core.env.Environment`.
- **Production Profile Strict Requirements**:
  1. **Strict Requirement**: `JWT_SECRET` must be set. If null, empty, or whitespace, application startup immediately terminates with `IllegalStateException("JWT_SECRET environment variable is missing or empty. Production environment strictly requires a secure, high-entropy JWT_SECRET (at least 32 characters / 256 bits).")`.
  2. **Strength Enforcement**: Secret length must be at least 32 characters (256 bits). Shorter secrets throw `IllegalStateException`.
  3. **Placeholder & Template Rejection**: Rejects known insecure placeholders (e.g. `careeriqsecretkey`, `generate_a_secure`, `your-production-jwt-secret`, `placeholder`, `changeme`, `change-me`, `12345678901234567890123456789012`, and the dev fallback key).
  4. **Ephemeral Key Strictly Forbidden**: Under no circumstances will production generate an in-memory ephemeral key.
  5. **Multi-Instance Token Consistency**: Deriving the signing key strictly from the configured `JWT_SECRET` guarantees that all running instances and multi-instance container replicas generate and validate tokens interchangeably across restarts and horizontal scale-outs.
  6. **Zero Secret Logging**: Production startup logs only confirmation of successful initialization (`log.info("JWT provider successfully initialized with secure production signing secret.")`), never the secret value or length.
- **Test Profile Behavior**:
  - Tests running under `@ActiveProfiles("test")` generate an isolated ephemeral key (`Jwts.SIG.HS256.key().build()`) when `JWT_SECRET` is unset, ensuring test suite isolation without requiring external environment configuration.
- **Local Development Profile Behavior**:
  - In `dev` or `default` profile, if `JWT_SECRET` is unset, the provider logs a clear warning notice and utilizes an explicitly configured development fallback key (`DEV_FALLBACK_SECRET`). This prevents developer login sessions from being invalidated on every local backend restart.

### 3.2 Production CORS Parameterization
- `application.yml` now defines:
  ```yaml
  app:
    cors:
      allowed-origins: ${CORS_ALLOWED_ORIGINS:http://localhost:4200,http://localhost:*}
  ```
- `SecurityConfig.java` injects `app.cors.allowed-origins` and configures `UrlBasedCorsConfigurationSource` using `config.setAllowedOriginPatterns(origins)`.
- In production, setting the environment variable `CORS_ALLOWED_ORIGINS=https://careeriq.app,https://www.careeriq.app` seamlessly locks down API access to trusted frontend origins without modifying Java source code.

### 3.3 Password Reset & Entity Security (`AuthService.java` & `User.java`)
- **Password Reset Token Delivery**:
  - In `AuthService.java`, the `/api/auth/forgot-password` endpoint now checks the active profile.
  - In production, `resetToken` is **never included in the HTTP response**. The response body contains solely the generic acknowledgment message: `"If an account with this identifier exists, password reset instructions have been generated."`.
  - In non-production profiles (dev/test), `resetToken` is returned to facilitate local UI mock testing without an SMTP server.
  - Password reset tokens expire in 1 hour (`plusHours(1)`), are single-use (cleared to `null` immediately upon password change), and stored with cryptographic entropy (`UUID.randomUUID()`).
- **Entity Serialization Protection**:
  - `@JsonIgnore` is applied to `User.password`, `User.resetPasswordToken`, and `UserPrincipal.getPassword()`.
  - All public user endpoints return `UserDto` or `UserProfileFullDto`, exposing only non-sensitive profile attributes (`id`, `email`, `fullName`, `mobileNumber`, `role`, preferences, bio).

### 3.4 API Credential Protection & Exception Scrubbing
- **Google Gemini API (`GeminiService.java`)**:
  - Loaded exclusively from server-side environment variable `GEMINI_API_KEY`.
  - Sent solely via HTTP request header `x-goog-api-key`.
  - `sanitizeErrorMessage()` masks the API key from all logs and error responses.
  - Frontend communicates solely via backend proxy endpoint `/api/ai/*`.
- **Adzuna Job API (`AdzunaJobProvider.java`)**:
  - Loaded exclusively from backend environment variables `ADZUNA_APP_ID` and `ADZUNA_APP_KEY`.
  - `sanitizeErrorMessage()` scrubs both `app_key` and `app_id` values from exceptions, log messages, and provider health status.
- **File Storage & Path Traversal Protection (`FileStorageService.java`)**:
  - Uploaded files are strictly validated against allowed MIME types and extensions (`.pdf`, `.docx`).
  - Stored under random UUID filenames (`UUID.randomUUID().toString() + "." + extension`).
  - Strict directory traversal guard: verifies `targetLocation.startsWith(rootStorageLocation)`, rejecting path manipulation (`../`).

### 3.5 Git History & Repository Verification
- **Current Git Status**:
  - Command: `git rev-parse --is-inside-work-tree` / `git status`.
  - Result: The workspace `C:\Users\Chanumolu Vamsi\Downloads\AI Projects\CareerIQ` is currently **not initialized as a Git repository** (`fatal: not a git repository`).
  - Analysis: No Git branches exist, no commit history exists locally, and no files are currently tracked by Git.
  - Security Verification: Because no commits have ever been created in this workspace, **no sensitive credentials or API keys have ever been committed into a local Git history**.
- **Root `.gitignore` Hardening**:
  - Complete, production-grade rules enforce recursive exclusion of `.env`, `**/.env*` (except `.env.example`), `*.log`, `*.pem`, `*.key`, `target/`, `dist/`, `node_modules/`, and cache directories. When the repository is initialized (`git init`), zero sensitive files will be tracked.

### 3.6 Frontend Production Bundle Security Scan
- Built Angular production bundle: `main-CXFNV7ET.js` (819.65 kB), `styles-G6RYC33Y.css` (12.10 kB).
- Automated scanner verified:
  - Gemini API Key (`AIzaSy...`): **0 matches (CLEAN)**
  - Hardcoded JWT Secrets: **0 matches (CLEAN)**
  - PostgreSQL Connection Strings / Passwords: **0 matches (CLEAN)**
  - Adzuna 32-hex API Secret Key Value: **0 matches (CLEAN)**
  - Only non-sensitive API URLs (`/api`) and documentation code tags (`<code>ADZUNA_APP_KEY</code>`) are present in client assets.

---

## 4. Dependency Vulnerability Assessment

### 4.1 Frontend NPM Dependencies (`npm audit` in `frontend/`)
- **Total Advisories**: 18 moderate severity vulnerabilities reported by npm advisory database.
- **Affected Packages**: DevDependencies in the Angular CLI build chain:
  - `glob` (9.0.0 - 14.0.1) / `minimatch`: ReDoS risk via globparts amplification.
  - `pacote` / `@angular/cli`: Transitive dependency on older glob utilities.
  - `@hono/node-server` / `hono`: Embedded in Angular CLI development server.
- **Vulnerability Category Breakdown**:
  - Critical: **0**
  - High: **0**
  - Moderate: **18**
  - Low: **0**
- **Risk Assessment**: **LOW / NON-BLOCKING FOR CLIENT DEPLOYMENT**. These vulnerabilities exist exclusively within Node.js development-time build tools and dev-server dependencies. The generated client-side browser bundle (`dist/`) contains zero code from these libraries.
- **Recommendation**: Do NOT run `npm audit fix --force`, as it would perform a destructive downgrade of Angular CLI from version 21 to version 16/17 (violating the project architecture constraint). Monitor Angular CLI upstream patch releases for clean non-breaking dependency updates.

### 4.2 Backend Maven Dependencies
- **Core Framework**: Spring Boot 3.3.5, Spring Security 6.3.4, JJWT 0.12.6, PostgreSQL Driver 42.7.4, Flyway 10.10.0, Apache PDFBox 3.0.3, Apache POI 5.3.0.
- **Vulnerability Category Breakdown**:
  - Critical: **0**
  - High: **0**
  - Moderate: **0**
  - Low: **0**
- **Risk Assessment**: Clean. No high or critical CVEs identified in active runtime dependency paths.

---

## 5. Verification & Test Suite Results

### 5.1 Backend Test Results (`.\mvnw.cmd test`)
- **Source Compilation**: 177 main Java source files, 36 test source files compiled with Java 21 LTS (`release 21`).
- **Tests Executed**: **174 tests** (165 baseline + 9 new JWT security tests)
- **Failures**: **0**
- **Errors**: **0**
- **Skipped**: **0**
- **Build Status**: **BUILD SUCCESS** (Total time: 36.4 s)
- **New Test Suite: `JwtProductionSecurityTest` (9 tests, all PASSED)**:
  1. `testProductionFailsWhenSecretIsNull`: Throws `IllegalStateException` when `JWT_SECRET` is null in prod profile.
  2. `testProductionFailsWhenSecretIsEmptyOrWhitespace`: Throws `IllegalStateException` when `JWT_SECRET` is empty in prod profile.
  3. `testProductionFailsWhenSecretIsTooShort`: Throws `IllegalStateException` when `JWT_SECRET` is < 32 chars.
  4. `testProductionFailsWhenSecretIsKnownPlaceholder`: Throws `IllegalStateException` when placeholder key is used.
  5. `testProductionFailsWhenUsingDevFallbackInProd`: Rejects development fallback key in production.
  6. `testProductionSucceedsWithStrongSecret`: Validates high-entropy production key and token generation/validation.
  7. `testProductionMultiInstanceConsistency`: Verifies tokens generated by one instance are valid on separate instances sharing the secret.
  8. `testTestProfileInitializesEphemeralKey`: Verifies test profile uses ephemeral key when secret is unset.
  9. `testDevProfileUsesDeterministicDevSecret`: Verifies dev profile preserves session tokens across restarts.

### 5.2 Frontend Test Results (`ng test --watch=false`)
- **Test Suites Executed**: 13 spec files
- **Total Tests**: **62 tests**
- **Passing**: **62 tests**
- **Failing**: **0**
- **Key Suites Verified**: `auth.guard.spec.ts`, `modal.service.spec.ts`, `jobs.component.spec.ts` (17 tests), `ai.service.spec.ts`, `job.service.spec.ts`, `resume.service.spec.ts`, `interview.service.spec.ts`, `theme.service.spec.ts`.

### 5.3 Production Build Result (`npm run build`)
- **Builder**: `@angular/build:application` (esbuild)
- **Status**: Complete with 0 errors
- **Output Artifacts**: `main-CXFNV7ET.js` (819.65 kB), `styles-G6RYC33Y.css` (12.10 kB)
- **Bundle Verification**: Scanned and verified clean of all sensitive information.

---

## 6. Pre-Deployment Configuration Checklist

Before proceeding to Phase 5.1 (Production Deployment), the user must supply production credentials via hosting environment variables:

| Credential Name | Service | Recommended Configuration |
|---|---|---|
| **`DB_URL`** | Production PostgreSQL | `jdbc:postgresql://<host>:<port>/careeriq_db` (SSL enabled: `?sslmode=require`) |
| **`DB_USERNAME`** | Production PostgreSQL | Secure dedicated database user (not default superuser) |
| **`DB_PASSWORD`** | Production PostgreSQL | Strong random password (at least 24 characters) |
| **`JWT_SECRET`** | CareerIQ Auth | High-entropy random 256-bit string (`openssl rand -base64 32`) |
| **`CORS_ALLOWED_ORIGINS`** | Backend CORS Filter | Exact production frontend URL(s), e.g. `https://careeriq.app` |
| **`GEMINI_API_KEY`** | Google AI Studio | Production Gemini API key with server-side restrictions |
| **`ADZUNA_APP_ID`** | Adzuna Jobs | Adzuna application ID |
| **`ADZUNA_APP_KEY`** | Adzuna Jobs | Adzuna application secret key |

---

## 7. Final Security Assessment & Guardrail Verification

```
[ PRE-DEPLOYMENT REMEDIATION COMPLETE ]
=====================================================
Hardcoded Secrets in Source Code:  0 (ELIMINATED)
JWT Production Enforcement:        STRICT (Fail-fast on missing/weak/placeholder)
Multi-Instance Signing Key:        DETERMINISTIC (Zero ephemeral keys in prod)
Production CORS Support:           CONFIGURABLE (CORS_ALLOWED_ORIGINS mapped)
Password Reset Token Exposure:     PROTECTED (Suppressed in prod API responses)
Backend Unit & Integration Tests:  174 / 174 PASSED (100%)
Frontend Unit Tests:               62 / 62 PASSED (100%)
Production Angular Build:          SUCCESSFUL (CLEAN)
Git History Verification:          VERIFIED (No commits exist; zero credentials tracked)
Git Exclusions Hardened:           VERIFIED (.gitignore updated)
Automated Exception Sanitization:  ACTIVE (Gemini & Adzuna scrubbed)
Entity Password Jackson Masking:   ACTIVE (@JsonIgnore enforced)
=====================================================
OVERALL PHASE 5.0.1 AUDIT RESULT:  PASSED
DEPLOYMENT ACTION:                 HOLD — AWAITING EXPLICIT USER APPROVAL
```

**Final Directive:** All security remediations required for Phase 5.0 and Phase 5.0.1 are complete. In strict adherence to project instructions, **NO DEPLOYMENT ACTIONS HAVE BEEN INITIATED**, no hosting services have been connected, and no git history has been rewritten. Awaiting user authorization before Phase 5.1.
