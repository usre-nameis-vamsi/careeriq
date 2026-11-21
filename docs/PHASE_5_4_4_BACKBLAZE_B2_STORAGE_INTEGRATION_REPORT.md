# CareerIQ — Phase 5.4.4: Backblaze B2 Storage Integration Report

**Date:** 2026-11-19
**Project:** CareerIQ
**Target Repository:** [https://github.com/usre-nameis-vamsi/careeriq.git](https://github.com/usre-nameis-vamsi/careeriq.git)
**Primary Storage Provider:** Backblaze B2 Cloud Object Storage (S3-Compatible API)
**Secondary / Legacy Provider:** Cloudflare R2 (Preserved for Backward Compatibility)
**Status:** Implementation Complete — All Tests Verified (Zero Live Cloud Resources Created)

---

## 1. Executive Summary

CareerIQ has been successfully updated to integrate **Backblaze B2** as the primary production resume storage provider. The integration leverages the existing AWS SDK v2 S3-compatible client architecture, preserving all existing upload validation rules, security checks, and user isolation models while establishing dual-provider fallback mechanisms to guarantee seamless backward compatibility for previously uploaded resumes.

In accordance with strict safety directives:
- **No live cloud resources or buckets were created.**
- **No real credentials were requested or stored.**
- **No Git commits or pushes were executed.**
- **Cloudflare R2 support remains 100% intact.**
- **Local development filesystem storage remains unchanged.**

---

## 2. Backblaze B2 Production Configuration

| Parameter | Configuration Value | Environment Variable | Source / Injection |
| :--- | :--- | :--- | :--- |
| **Provider** | Backblaze B2 (S3-Compatible API) | — | AWS SDK v2 S3 Client |
| **Bucket Name** | `careeriq-private-storage-2026` | `B2_BUCKET` | `render.yaml` / `application.yml` |
| **S3 Endpoint** | `https://s3.us-east-005.backblazeb2.com` | `B2_ENDPOINT` | `render.yaml` / `application.yml` |
| **Region** | `us-east-005` | `B2_REGION` | `render.yaml` / `application.yml` |
| **Key ID** | *(User Key ID / 25-char string)* | `B2_KEY_ID` | Render Dashboard (`sync: false`) |
| **Application Key** | *(B2 Secret Application Key)* | `B2_APPLICATION_KEY` | Render Dashboard (`sync: false`) |

---

## 3. Implementation of Required Safeguards

### Safeguard 1: Backward Compatibility with Existing Cloudflare R2 Objects
- **Dual-Provider Architecture:** [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java) orchestrates both [B2StorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2StorageService.java) and [R2StorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/R2StorageService.java).
- **Intelligent Lookup Resolution:** When `loadFileAsResource(storageFileName)` is requested:
  1. Checks Backblaze B2 first if B2 is configured and active.
  2. If the object is not found in B2, seamlessly falls back to Cloudflare R2 if R2 is configured and active.
  3. Guarantees that resumes uploaded to R2 prior to switching providers remain immediately downloadable without broken links or required data migration.
- **Coexistence Verification:** Verified through automated unit test `shouldLoadExistingR2ResumeWhenB2DoesNotHaveIt` in [FileStorageServiceTest.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/resume/service/FileStorageServiceTest.java).

### Safeguard 2: Upload-Size Limits & Validation Rules Preservation
- **Configurable Size Limits:** Rather than introducing an arbitrary hardcoded limit, [B2Properties.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2Properties.java) dynamically binds to `${app.upload.max-file-size-bytes:5242880}`, ensuring synchronization with the Spring MVC multipart servlet limits.
- **Strict Binary Validation:** All uploads pass through header magic-byte verification:
  - PDF documents must begin with `%PDF` (`0x25 0x50 0x44 0x46`).
  - Microsoft Word documents must begin with PK ZIP header (`0x50 0x4B 0x03 0x04`).
- **User Key Partitioning:** Preserved user-isolated key layout:
  `resumes/users/{userId}/{uuid}.{ext}` (or `resumes/general/{uuid}.{ext}` for anonymous tests).
- **Path Traversal Defense:** Rejects any key containing `..`, leading slashes, or backslashes.

### Safeguard 3: Strict Credential Protection
- **Zero Logging of Secret Application Keys:** [B2Properties.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2Properties.java) provides `getMaskedKeyId()` (e.g. `005a...01`); `applicationKey` is strictly excluded from `toString()`, getter logs, and initialization messages.
- **Clean Git History:** [render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml) designates `B2_KEY_ID` and `B2_APPLICATION_KEY` with `sync: false`, ensuring no production secrets ever touch version control.
- **Zero Silent Local Fallback:** In production profile (`prod` or `production`), [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java#L191-L196) throws a descriptive `FileStorageException` if neither B2 nor R2 credentials are active.

---

## 4. Architectural Overview & Workflow

```mermaid
sequenceDiagram
    autonumber
    actor User as Client / Angular 21
    participant Controller as ResumeController
    participant Service as ResumeService
    participant Storage as FileStorageService
    participant B2 as B2StorageService (Primary)
    participant R2 as R2StorageService (Legacy)
    participant Local as Local Disk (Dev Only)

    Note over User,Local: Upload Workflow
    User->>Controller: POST /api/resumes/upload (MultipartFile)
    Controller->>Service: uploadResumeFile(id, file)
    Service->>Storage: storeFile(file, userId)
    Storage->>Storage: validateFile(file, magicBytes, size)
    alt B2 Configured (Production Primary)
        Storage->>B2: storeFile(file, userId)
        B2-->>Storage: resumes/users/42/uuid.pdf
    else B2 Inactive & R2 Configured (Legacy Cloud)
        Storage->>R2: storeFile(file, userId)
        R2-->>Storage: resumes/users/42/uuid.pdf
    else Production without Cloud Storage
        Storage-->>Service: throw FileStorageException (Zero Silent Fallback)
    else Local Development Profile
        Storage->>Local: storeFileLocally(file)
        Local-->>Storage: uuid.pdf
    end

    Note over User,Local: Download Workflow (Backward Compatible)
    User->>Controller: GET /api/resumes/{id}/download
    Controller->>Service: getDownloadableFile(id)
    Service->>Storage: loadFileAsResource(storageFileName)
    alt Storage name is Cloud Key
        opt B2 Active
            Storage->>B2: exists(storageFileName)
            alt Present in B2
                Storage->>B2: loadFileAsResource(storageFileName)
                B2-->>User: Binary Resource (attachment)
            end
        end
        opt Present in R2 (or B2 missed)
            Storage->>R2: loadFileAsResource(storageFileName)
            R2-->>User: Binary Resource (attachment)
        end
    else Storage name is Local Disk File
        Storage->>Local: loadFileAsResource(storageFileName)
        Local-->>User: Binary Resource (attachment)
    end
```

---

## 5. Summary of Files Created & Modified

### Created Files
| File Path | Purpose |
| :--- | :--- |
| [B2Properties.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2Properties.java) | Backblaze B2 configuration properties and credential masking |
| [B2ClientConfig.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2ClientConfig.java) | AWS SDK v2 `S3Client` instantiation tailored for Backblaze B2 endpoint and region |
| [B2StorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/b2/B2StorageService.java) | S3 upload, download, existence check, deletion, and error mapping for B2 |
| [B2PropertiesTest.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/resume/storage/b2/B2PropertiesTest.java) | 5 unit tests verifying defaults, property bindings, and key masking |
| [B2StorageServiceTest.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/resume/storage/b2/B2StorageServiceTest.java) | 20 mock-based integration tests verifying complete S3 API interactions |

### Modified Files
| File Path | Description of Changes |
| :--- | :--- |
| [FileStorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/service/FileStorageService.java) | Injected B2 provider as primary; implemented R2 fallback lookup; enforced production guard |
| [R2ClientConfig.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/R2ClientConfig.java) | Explicitly named bean `@Bean("r2S3Client")` for clean multi-provider disambiguation |
| [R2StorageService.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/resume/storage/R2StorageService.java) | Qualified provider with `@Qualifier("r2S3Client")` |
| [application.yml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/application.yml) | Added `app.b2` property mappings with defaults for B2 endpoint, region, and bucket |
| [CareerIqApplication.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/CareerIqApplication.java) | Added `B2_*` keys to development registry discovery list |
| [render.yaml](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/render.yaml) | Added `B2_ENDPOINT`, `B2_REGION`, `B2_BUCKET`, `B2_KEY_ID`, `B2_APPLICATION_KEY` to backend |
| [FileStorageServiceTest.java](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/resume/service/FileStorageServiceTest.java) | Added 3 tests for B2 priority, R2 fallback, and backward-compatible lookup |

---

## 6. Test Results & Verification

### 1. Backend Test Suite (`./mvnw test`)
* **Total Tests Executed:** **248**
* **Failures:** **0**
* **Errors:** **0**
* **Skipped:** **0**
* **Build Time:** 52.54 seconds (`BUILD SUCCESS`)
* **Coverage of New Storage Functionality:**
  - `B2PropertiesTest` (5/5 passed): Defaults, property completeness check, key masking.
  - `B2StorageServiceTest` (20/20 passed): PDF/DOCX magic bytes, user partitioning, raw bytes storage, resource retrieval, missing key translation (404), S3 403 Forbidden mapping, SDK timeout mapping, idempotent deletion.
  - `FileStorageServiceTest` (10/10 passed): B2 priority when both providers active, R2 fallback when B2 inactive, backward-compatible retrieval of legacy R2 files, production rejection when cloud storage missing.

### 2. Frontend Test Suite (`npm test -- --watch=false`)
* **Total Test Files:** **13 passed (13)**
* **Total Tests Executed:** **62 passed (62)**
* **Failures:** **0**
* **Build Time:** 8.62 seconds

### 3. Whitespace & Git Quality Verification
* `git diff --check`: Clean (0 warnings, exit code 0)
* `git diff --cached --check`: Clean (0 warnings, exit code 0)

---

## 7. Render Environment Variables Configuration Checklist

When deploying to Render, the following variables must be configured:

| Variable Name | Required | Default / Blueprint Value | Description |
| :--- | :---: | :--- | :--- |
| `B2_ENABLED` | **YES** | `true` | Activates Backblaze B2 storage provider |
| `B2_ENDPOINT` | **YES** | `https://s3.us-east-005.backblazeb2.com` | Backblaze B2 S3 API endpoint URL |
| `B2_REGION` | **YES** | `us-east-005` | Target Backblaze B2 storage cluster region |
| `B2_BUCKET` | **YES** | `careeriq-private-storage-2026` | Target private Backblaze B2 bucket name |
| `B2_KEY_ID` | **YES** | `sync: false` | Backblaze B2 Application Key ID (Entered in Render Dashboard) |
| `B2_APPLICATION_KEY` | **YES** | `sync: false` | Backblaze B2 Application Key Secret (Entered in Render Dashboard) |
| `R2_ENABLED` | NO | `true` | Retained for backward-compatible fallback |
| `R2_ACCOUNT_ID` | NO | `sync: false` | Cloudflare Account ID (optional during transition) |
| `R2_ACCESS_KEY_ID` | NO | `sync: false` | Cloudflare Access Key (optional during transition) |
| `R2_SECRET_ACCESS_KEY`| NO | `sync: false` | Cloudflare Secret Key (optional during transition) |
| `R2_BUCKET_NAME` | NO | `careeriq-resumes` | Cloudflare R2 bucket name |

---

## 8. Manual Cloud Setup Guide (Backblaze B2)

To configure Backblaze B2 prior to triggering the Render deployment:

1. **Log in to Backblaze:** Access the [Backblaze B2 Web Console](https://secure.backblaze.com/b2_buckets.htm).
2. **Create Bucket:**
   - Click **Create a Bucket**.
   - **Bucket Unique Name:** `careeriq-private-storage-2026`.
   - **Files in Bucket are:** Select **Private** (Crucial: Never select Public).
   - **Default Encryption:** Enable (Server-Side Encryption SSE-B2).
   - Click **Create a Bucket**.
3. **Generate Application Key:**
   - Navigate to **Application Keys** -> **Add a New Application Key**.
   - **Key Name:** `careeriq-render-prod`.
   - **Allow access to Bucket(s):** Select `careeriq-private-storage-2026`.
   - **Type of Access:** Select `Read and Write`.
   - Click **Create New Key**.
   - Securely record the `keyID` and `applicationKey`.
4. **Input Secrets in Render Dashboard:**
   - In Render Dashboard -> `careeriq-backend` -> **Environment**:
     - `B2_KEY_ID`: `<your-key-id>`
     - `B2_APPLICATION_KEY`: `<your-application-key>`
   - Click **Save Changes**.
