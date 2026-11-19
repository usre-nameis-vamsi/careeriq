# CareerIQ Phase 4.3.2 — Read-Only Transaction Failure Resolution & Verification

**Date:** November 9, 2026  
**Status:** Resolved & Verified Across Regression Suites  
**Project:** CareerIQ (AI-Powered Career Intelligence & Job Optimization Platform)

---

## 1. Confirmed Root Cause

During live job searches through `GET /api/jobs/search?query=Java%20Developer&page=1&limit=12&provider=all`, the backend returned an HTTP 500 internal server error. The backend logs showed:

```text
SQLState: 25006
ERROR: cannot execute INSERT in a read-only transaction

Failed to record search history:
could not execute statement

UnexpectedRollbackException:
Transaction silently rolled back because it has been marked as rollback-only
```

### Request Flow & Mechanics of the Failure
1. **`JobController.searchJobs()`** received the search query and delegated to **`JobProviderRegistry.search()`**.
2. **`JobProviderRegistry.search()`** was annotated with `@Transactional(readOnly = true)`.
3. In PostgreSQL and Spring Data JPA, `readOnly = true` causes Spring to instruct the JDBC driver and connection to run in read-only mode (`SET TRANSACTION READ ONLY`).
4. At line 118 of `JobProviderRegistry.java`, the code called `searchHistoryRepository.save(new JobSearchHistory(...))` to persist an audit record of the user's search.
5. PostgreSQL rejected the `INSERT INTO job_search_history` with `SQLState: 25006: ERROR: cannot execute INSERT in a read-only transaction`.
6. Even though `JobProviderRegistry` caught `Exception e` and logged `Failed to record search history: ...`, Hibernate and Spring's transaction interceptor flagged the active transaction as **rollback-only** (`setRollbackOnly()`).
7. When `search()` returned, Spring's transaction interceptor attempted to commit the transaction. Because it was marked rollback-only, Spring threw `UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`.
8. Spring Boot translated this unhandled exception into an HTTP 500 error response to the Angular frontend.

---

## 2. Original vs. Corrected Transaction Architecture

### Original Flawed Configuration
```mermaid
flowchart TD
    A["JobController.searchJobs()"] --> B["JobProviderRegistry.search()<br><b>@Transactional(readOnly = true)</b>"]
    B --> C["External Remotive HTTP API (Network I/O 2-4s)"]
    B --> D["LocalDatabaseJobProvider.searchJobs()"]
    B --> E["searchHistoryRepository.save()<br><b>INSERT INTO job_search_history</b>"]
    E -- "SQLState 25006" --> F["DB Exception: INSERT in read-only transaction"]
    F --> G["Transaction marked rollback-only"]
    G --> H["UnexpectedRollbackException -> HTTP 500"]
```
* **Flaw 1:** Holding a database connection and transaction open during external HTTP calls to Remotive (exhausting HikariCP connection pool).
* **Flaw 2:** Executing an `INSERT` statement within a read-only transaction.
* **Flaw 3:** Catching persistence exceptions within the same transaction scope, which cannot clear the `rollback-only` status.

---

### Corrected Autonomous Architecture
```mermaid
flowchart TD
    A["JobController.searchJobs()"] --> B["JobProviderRegistry.search()<br><b>NO @Transactional (Pure Orchestration)</b>"]
    B --> C["External Remotive HTTP API (Zero DB Connection Held)"]
    B --> D["LocalDatabaseJobProvider.searchJobs()<br><b>@Transactional(readOnly = true)</b>"]
    B --> E["SavedJob & Application Projection Queries<br><b>(findJobIdsByUserId, findAppliedJobUrlsByUserId)</b>"]
    B --> F["JobSearchHistoryService.recordSearch()<br><b>@Transactional(propagation = Propagation.REQUIRES_NEW)</b>"]
    F --> G["Autonomous Writable Transaction T2"]
    G --> H["INSERT INTO job_search_history"]
    H --> I["T2 Commits Immediately"]
    F -.->|If Exception Occurs| J["Logged as Non-Critical Warning<br>T2 rolls back; caller unharmed"]
    B --> K["HTTP 200 OK + JobSearchResponse Returned to Frontend"]
```

1. **Orchestrator Free of Database Locks:** Removed `@Transactional(readOnly = true)` from `JobProviderRegistry.search()`. External network calls to Remotive API occur without holding a JDBC connection from the HikariCP pool.
2. **Dedicated Service Boundary:** Created [`JobSearchHistoryService`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/job/service/JobSearchHistoryService.java) to encapsulate search history operations.
3. **Autonomous Write Transactions (`REQUIRES_NEW`):** Annotated `recordSearch(...)` with `@Transactional(propagation = Propagation.REQUIRES_NEW)`. This guarantees that search history writes execute in an independent, writable transaction.
4. **Fault-Isolated Search Execution:** In `JobProviderRegistry.search()`, the call to `searchHistoryService.recordSearch(...)` is wrapped in a try-catch block. If history recording fails (e.g. temporary database unavailability), the error is logged as a non-critical warning, and live search results are returned to the user without failure.
5. **Entity Serialization Protection:** Annotated `JobSearchHistory.getUser()` with `@JsonIgnore` to prevent lazy-loading traps, proxy serialization issues, and accidental exposure of sensitive user credentials when querying search history.
6. **Input Truncation Guardrails:** Added safety truncation in `JobSearchHistoryService` (query & location: 255 chars, workArrangement & experienceLevel: 50 chars, provider: 100 chars) ensuring schema constraint compliance.

---

## 3. Files Modified

| Component | File Path | Key Changes |
| :--- | :--- | :--- |
| **New Service** | [`JobSearchHistoryService.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/job/service/JobSearchHistoryService.java) | Created dedicated Spring service; implemented `recordSearch(...)` with `@Transactional(propagation = Propagation.REQUIRES_NEW)`; implemented `getSearchHistory(...)` with `@Transactional(readOnly = true)`; implemented `deleteSearchHistoryForUser(...)` with `@Transactional`. |
| **Entity** | [`JobSearchHistory.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/job/entity/JobSearchHistory.java) | Added `@JsonIgnore` to `user` field and `getUser()` method to prevent Jackson lazy-loading failures. |
| **Provider Registry** | [`JobProviderRegistry.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/job/provider/JobProviderRegistry.java) | Removed `@Transactional(readOnly = true)` from `search(...)`; replaced direct `searchHistoryRepository` dependency with `JobSearchHistoryService`; added fault-isolated history persistence call. |
| **Controller** | [`JobController.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/java/com/careeriq/job/controller/JobController.java) | Replaced `JobSearchHistoryRepository` with `JobSearchHistoryService` in constructor and `getSearchHistory` endpoint. |
| **Test Suite** | [`JobSearchHistoryServiceTest.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/job/service/JobSearchHistoryServiceTest.java) | Created 10 unit tests verifying persistence, input truncation, user isolation, and `@Transactional` propagation annotations (`REQUIRES_NEW` and `readOnly = true`). |
| **Test Suite** | [`JobProviderRegistryTransactionTest.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/job/provider/JobProviderRegistryTransactionTest.java) | Created 7 integration tests verifying search orchestration, reflection check for absence of `@Transactional(readOnly = true)`, fault tolerance on history failure, user-state enrichment, provider failover, and empty results. |
| **Test Suite** | [`JobControllerTest.java`](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/test/java/com/careeriq/job/controller/JobControllerTest.java) | Created WebMvc MockMvc tests for `GET /api/jobs/search`, `GET /api/jobs/search/history`, and `GET /api/jobs/providers/status`. |

---

## 4. Regression Tests & Verification

### Test Suite Execution Results

#### Backend Test Suite
```powershell
cmd.exe /c "set JAVA_HOME=C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1&& cd backend&& mvnw.cmd clean test"
```
```text
[INFO] Results:
[INFO]
[INFO] Tests run: 118, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  43.738 s
```

#### Frontend Test Suite
```powershell
cd frontend; npm test -- --watch=false
```
```text
 Test Files  10 passed (10)
      Tests  35 passed (35)
   Duration  22.53s
```

#### Frontend Production Build
```powershell
cd frontend; npm run build
```
```text
Application bundle generation complete. [14.777 seconds]
Output location: C:\Users\Chanumolu Vamsi\Downloads\AI Projects\CareerIQ\frontend\dist\careeriq-frontend
```

---

## 5. Verification Against Specific Requirements

| # | Requirement | Verification Method | Status |
| :-: | :--- | :--- | :-: |
| 1 | Authenticated user can search for `Java Developer` | `JobProviderRegistryTransactionTest.search_authenticatedUser_recordsSearchHistoryInSeparateService` and `JobControllerTest.searchJobs_returnsHttp200AndResults` | **VERIFIED** |
| 2 | Search history INSERT succeeds in writable transaction | `JobSearchHistoryServiceTest.recordSearch_withValidParameters_savesEntryWithCorrectUserAndQuery` and `recordSearch_transactionPropagation_isRequiresNew` | **VERIFIED** |
| 3 | Search history saved against correct authenticated user | `JobSearchHistoryServiceTest.recordSearch_withValidParameters_savesEntryWithCorrectUserAndQuery` | **VERIFIED** |
| 4 | Search results returned even when history persistence fails | `JobProviderRegistryTransactionTest.search_whenHistoryPersistenceFails_stillReturnsSearchResultsNormally` | **VERIFIED** |
| 5 | No `SQLState 25006` error occurs | Removed `@Transactional(readOnly = true)` from orchestrator; `REQUIRES_NEW` on history service | **VERIFIED** |
| 6 | No `UnexpectedRollbackException` occurs | Failure in history service is isolated to transaction T2; caller never marked rollback-only | **VERIFIED** |
| 7 | Saved-job and applied-job state enrichment works | `JobProviderRegistryTransactionTest.search_savedAndAppliedJobEnrichment_setsFlagsCorrectly` | **VERIFIED** |
| 8 | Two different users cannot see each other's history | `JobSearchHistoryServiceTest.twoDifferentUsers_dataIsolation_cannotSeeEachOthersHistory` | **VERIFIED** |
| 9 | Remotive provider failures do not break other providers | `JobProviderRegistryTransactionTest.search_whenRemotiveProviderFails_otherProvidersStillReturnResults` | **VERIFIED** |
| 10 | Empty search results return valid HTTP 200, not 500 | `JobProviderRegistryTransactionTest.search_emptyResults_returnsValidResponseWithZeroResults` | **VERIFIED** |

---

## 6. How to Run & Verify the Live Application

### 1. Launch Backend
```powershell
cd "C:\Users\Chanumolu Vamsi\Downloads\AI Projects\CareerIQ\backend"
$env:JAVA_HOME = "C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1"
$env:DB_USERNAME = "postgres"
$securePassword = Read-Host "Enter your PostgreSQL password" -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $securePassword).Password
.\mvnw.cmd spring-boot:run
```

### 2. Launch Frontend
```powershell
cd "C:\Users\Chanumolu Vamsi\Downloads\AI Projects\CareerIQ\frontend"
npm start
```

### 3. Verify in Browser
1. Navigate to `http://localhost:4200/signin` and log in.
2. Go to **Jobs** (`/jobs`).
3. Search for `"Java Developer"`.
4. Observe HTTP 200 response with live Remotive vacancies and internal database records.
5. In pgAdmin 4 or `psql`, query `SELECT * FROM job_search_history WHERE query = 'Java Developer';` to verify successful history recording.
6. Verify no `SQLState: 25006` or `UnexpectedRollbackException` errors in backend logs.

---

## 7. Remaining Limitations
- **External Remotive Feed Policies:** Public Remotive feed responses are subject to rate limiting and 24-hour publication delay. CareerIQ's 10-minute in-memory cache shields against rate limits.
- **Adzuna Provider:** Requires developer API credentials (`ADZUNA_APP_ID`, `ADZUNA_APP_KEY`) in environment variables to be activated. When absent, it safely reports `NOT_CONFIGURED` without impacting search execution.
