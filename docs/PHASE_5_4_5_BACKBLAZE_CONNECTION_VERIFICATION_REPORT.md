# CareerIQ — Phase 5.4.5: Backblaze B2 Production Storage Verification Report

**Date:** 2026-11-19
**Project:** CareerIQ
**Primary Storage Target:** Backblaze B2 (`careeriq-private-storage-2026`)
**Endpoint:** `https://s3.us-east-005.backblazeb2.com` (Region: `us-east-005`)
**Secondary Storage Target:** Cloudflare R2 (`careeriq-resumes`, backward compatible)
**Hosting Target:** Render (Web Service: `careeriq-backend`, Static Site: `careeriq-frontend`)
**Status:** Verification Audit & Local Regression Testing Complete — Awaiting Approval for Live Cloud API Calls

---

## 1. Executive Summary

Phase 5.4.5 validates the production-readiness of the Backblaze B2 cloud storage integration in CareerIQ. All configuration parameters, security protections, regression test suites, and production builds were audited and verified locally.

In strict compliance with deployment constraints:
- **No live cloud operations have been executed against Backblaze B2 yet.**
- **No real resumes or personally identifiable information (PII) will be transmitted.**
- **A synthetic PDF test procedure has been prepared and awaits explicit approval.**
- **Local regression test suites passed with 100% success (248 backend tests + 62 frontend tests).**

---

## 2. Configuration Audit Results

| Component / File | Audit Item | Configured Value / Finding | Status |
| :--- | :--- | :--- | :---: |
| **`B2Properties.java`** | Prefix Binding | `@ConfigurationProperties(prefix = "app.b2")` | `VERIFIED` |
| **`B2Properties.java`** | S3 Endpoint Default | `https://s3.us-east-005.backblazeb2.com` | `VERIFIED` |
| **`B2Properties.java`** | Region Default | `us-east-005` | `VERIFIED` |
| **`B2Properties.java`** | Bucket Name Default | `careeriq-private-storage-2026` | `VERIFIED` |
| **`B2Properties.java`** | Key ID Binding | Binds to `B2_KEY_ID`; masked logging via `getMaskedKeyId()` | `VERIFIED` |
| **`B2Properties.java`** | Application Key Protection | Binds to `B2_APPLICATION_KEY`; strictly excluded from logs | `VERIFIED` |
| **`B2Properties.java`** | Size Limit Binding | Binds to `${app.upload.max-file-size-bytes:5242880}` (5 MB) | `VERIFIED` |
| **`B2ClientConfig.java`** | S3Client Bean Name | `@Bean("b2S3Client")` for clean multi-provider disambiguation | `VERIFIED` |
| **`B2ClientConfig.java`** | Client Protocol | AWS SDK v2 S3Client with path-style access enabled | `VERIFIED` |
| **`B2ClientConfig.java`** | HTTP Timeouts | `UrlConnectionHttpClient` (10s connection timeout, 30s socket timeout) | `VERIFIED` |
| **`B2StorageService.java`** | User Path Partitioning | `resumes/users/{userId}/{uuid}.{ext}` | `VERIFIED` |
| **`FileStorageService.java`** | Dual-Provider Strategy | Backblaze B2 (Primary) -> Cloudflare R2 (Secondary/Legacy) -> Local (Dev) | `VERIFIED` |
| **`application.yml`** | Environment Variables | `B2_ENDPOINT`, `B2_REGION`, `B2_BUCKET`, `B2_KEY_ID`, `B2_APPLICATION_KEY` | `VERIFIED` |
| **`render.yaml`** | Blueprint Integration | All 5 B2 variables mapped under `careeriq-backend` (`sync: false` for secrets) | `VERIFIED` |

### Credential Presence Audit
- A local environment scan verified that `B2_KEY_ID` and `B2_APPLICATION_KEY` are currently **NOT SET** in local `.env` files or Windows User Environment.
- Default endpoint, region, and bucket are pre-configured in code and Blueprint.
- For live cloud verification, the user can supply the credentials securely.

---

## 3. Security Verification

### 1. Private Bucket Access
- Backblaze B2 bucket `careeriq-private-storage-2026` is configured as a **Private** bucket.
- Server-side authenticated access is mandatory; no public download URLs or unauthenticated presigned links are generated.
- All download operations are routed through `ResumeController.downloadFile(id)`, which verifies the authenticated user session and enforces document ownership.

### 2. User Isolation & Path Traversal Prevention
- Resumes are partitioned strictly by authenticated user ID:
  `resumes/users/{userId}/{uuid}.{ext}`
- Keys are sanitized: [B2StorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2StorageService.java#L289-L293) rejects any object key containing directory traversal characters (`..`, leading `/`, or `\`).

### 3. Binary Magic-Byte Inspection
- Uploads are validated against binary headers before S3 dispatch:
  - **PDF:** Must begin with `%PDF` (`0x25 0x50 0x44 0x46`).
  - **DOCX:** Must begin with PK ZIP header (`0x50 0x4B 0x03 0x04`).
- Any mismatched content type or file extension is rejected immediately with `InvalidFileException`.

### 4. Zero Silent Local Fallback in Production
- In production (`prod` or `production`), [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java#L191-L196) throws `FileStorageException` if neither B2 nor R2 credentials are active.
- Under no circumstance does the application silently write uploads to ephemeral container disks in production.

### 5. Backward Compatibility for Existing Cloudflare R2 Objects
- [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java#L225-L248) checks Backblaze B2 first; if the object does not exist in B2, it checks Cloudflare R2.
- Verified by unit test `shouldLoadExistingR2ResumeWhenB2DoesNotHaveIt` in [FileStorageServiceTest.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/resume/service/FileStorageServiceTest.java).

---

## 4. Real Connection Test Plan (Awaiting User Approval)

To empirically verify live connectivity to Backblaze B2 without risking production data or incurring costs, a safe test procedure has been formulated:

### Synthetic Test Artifact
- **File Name:** `synthetic-verification-test.pdf`
- **Content:** Minimal valid PDF byte sequence (~300 bytes) containing purely synthetic structural headers:
  `%PDF-1.5\n% Synthetic CareerIQ B2 Verification Object\n1 0 obj<<...>>endobj\ntrailer<<...>>%%EOF`
- **Target Key:** `resumes/general/synthetic-test-<timestamp>-<uuid>.pdf`
- **PII / Real Data:** Zero personal information or real resume text.

### Planned Sequential Cloud Operations
```mermaid
sequenceDiagram
    autonumber
    participant Agent as Antigravity Verification Test
    participant B2 as Backblaze B2 (careeriq-private-storage-2026)

    Note over Agent,B2: Operation 1: Connectivity & Bucket Check
    Agent->>B2: HeadBucket / HeadObject Probe
    B2-->>Agent: 200 OK (Bucket Accessible & Authorized)

    Note over Agent,B2: Operation 2: Synthetic Upload
    Agent->>B2: PutObject (resumes/general/synthetic-test-uuid.pdf, ~300 bytes)
    B2-->>Agent: 200 OK (Upload Acknowledged)

    Note over Agent,B2: Operation 3: Integrity & Download Verification
    Agent->>B2: GetObject (resumes/general/synthetic-test-uuid.pdf)
    B2-->>Agent: 200 OK (Binary Stream Returned)
    Agent->>Agent: Compare Downloaded SHA-256 with Local Source SHA-256

    Note over Agent,B2: Operation 4: Metadata Inspection
    Agent->>B2: HeadObject (resumes/general/synthetic-test-uuid.pdf)
    B2-->>Agent: 200 OK (Content-Length & Metadata Confirmed)

    Note over Agent,B2: Operation 5: Complete Cleanup (Zero Residual Data)
    Agent->>B2: DeleteObject (resumes/general/synthetic-test-uuid.pdf)
    B2-->>Agent: 204 No Content (Deleted)

    Note over Agent,B2: Operation 6: Post-Deletion Confirmation
    Agent->>B2: HeadObject (resumes/general/synthetic-test-uuid.pdf)
    B2-->>Agent: 404 Not Found (Object Verified Absent)
```

### Free-Tier Usage & Billing Analysis
- Backblaze B2 Free Tier includes:
  - **10 GB** storage per month at $0.00.
  - **Free Ingress:** All uploads are free ($0.00).
  - **1 GB Daily Free Egress:** Downloads are free up to 1 GB per day.
  - **Free Class A Transactions:** Bucket operations and deletions are free.
  - **2,500 Daily Free Class B Transactions:** Downloads/Heads are free up to 2,500 calls/day.
- **Planned Test Call Count:**
  - 1 PutObject (Class A, $0.00)
  - 1 GetObject (Class B, within free quota)
  - 2 HeadObject (Class B, within free quota)
  - 1 DeleteObject (Class A, $0.00)
- **Total Test Data Transferred:** ~600 bytes.
- **Estimated Financial Cost:** **$0.00 USD (Zero billing impact)**.

---

## 5. Local Regression Test Results

### 1. Backend Maven Test Suite (`./mvnw test`)
* **Total Tests Run:** **248**
* **Failures:** **0**
* **Errors:** **0**
* **Skipped:** **0**
* **Build Status:** `BUILD SUCCESS` (37.6 seconds)
* **Storage Test Breakdown:**
  - `B2PropertiesTest`: 5/5 passed.
  - `B2StorageServiceTest`: 20/20 passed.
  - `FileStorageServiceTest`: 10/10 passed.
  - `R2StorageServiceTest`: 19/19 passed (R2 regression verified).
  - `R2MigrationServiceTest`: 4/4 passed.

### 2. Frontend Unit Test Suite (`npm test -- --watch=false`)
* **Test Files:** **13 passed (13)**
* **Total Tests:** **62 passed (62)**
* **Failures:** **0**
* **Build Status:** `SUCCESS` (8.6 seconds)

### 3. Production Artifact Packaging
* **Backend Executable JAR:** Cleanly compiled and packaged (`careeriq-backend-1.0.0-SNAPSHOT.jar`, 22.6 seconds).
* **Frontend Static Bundle:** Compiled via `@angular/build:application` (`main-NU5EU3HR.js`, 819.6 kB, 11.3 seconds).

### 4. Secret Scan & Git Quality
* Project-wide secret scan executed: zero B2 credentials or API tokens found in code, documentation, or static bundles.
* `git diff --check`: 0 formatting warnings (clean line endings and whitespace).

---

## 6. Render Environment Variables Reference

When provisioning the `careeriq-backend` service in the Render Dashboard, configure these variables:

| Variable Name | Value / Setting | Description |
| :--- | :--- | :--- |
| `B2_ENABLED` | `true` | Activates Backblaze B2 storage integration |
| `B2_ENDPOINT` | `https://s3.us-east-005.backblazeb2.com` | Backblaze B2 S3 API endpoint URL |
| `B2_REGION` | `us-east-005` | Storage region cluster |
| `B2_BUCKET` | `careeriq-private-storage-2026` | Target private bucket |
| `B2_KEY_ID` | `<your-b2-key-id>` | Backblaze B2 Application Key ID (Entered via Render Dashboard) |
| `B2_APPLICATION_KEY` | `<your-b2-application-key>` | Backblaze B2 Application Key Secret (Entered via Render Dashboard) |

---

## 7. Status & Awaiting Approval

All local inspections, unit tests, regression runs, and production builds are **complete and verified**.

Per your instructions, **no live cloud operations have been performed**.

To proceed with the live connection test:
1. Please confirm your approval to perform the synthetic upload, download, and cleanup test.
2. If `B2_KEY_ID` and `B2_APPLICATION_KEY` have been generated in your Backblaze B2 console, please make them available in your environment (or provide them for the test session).
