# CareerIQ — Phase 4.3.4: Global Read-Only Transaction Boundary Fix & Architectural Decoupling

## Executive Summary

This engineering report documents the definitive resolution of the production transaction conflict (`SQLState: 25006: cannot execute INSERT in a read-only transaction` and `org.springframework.transaction.UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollback-only`) across all job search callers in CareerIQ.

---

## 1. Root Cause Analysis

### The Failure Mechanism

Prior to this fix, the application suffered from an architectural coupling violation:

```
Caller (e.g. JobMarketAnalyticsService or JobRecommendationService)
  ├── Initiates transaction (e.g. @Transactional(readOnly = true))
  └── Calls JobProviderRegistry.search(criteria)
        └── JobProviderRegistry checks: if (criteria.query() != null)
              └── Calls jobSearchHistoryService.recordSearch(...)
                    └── Attempts: INSERT INTO job_search_history (...)
                          └── FAILS with PostgreSQL SQLState 25006 (read-only transaction)
                          └── Transaction marked rollback-only
                          └── UnexpectedRollbackException thrown to caller
```

### All Failing Call Graphs Identified

1. **Market Overview Request**:
   `GET /api/jobs/market/overview`
   $\to$ `JobController.getMarketOverview()`
   $\to$ `JobMarketAnalyticsService.getMarketOverview()`
   $\to$ `JobMarketAnalyticsService.computeMarketOverview()`
   $\to$ `JobProviderRegistry.search(new JobSearchCriteria("engineer", ...))`
   $\to$ **Conflict:** `JobProviderRegistry` treated the internal `"engineer"` query as a user search and attempted to record history inside a transaction.

2. **Top Skills Request**:
   `GET /api/jobs/market/skills`
   $\to$ `JobController.getMarketSkills()`
   $\to$ `JobMarketAnalyticsService.getTopSkills()`
   $\to$ `JobMarketAnalyticsService.getMarketOverview()`
   $\to$ `JobProviderRegistry.search(...)`
   $\to$ **Conflict:** Same internal search triggering history recording.

3. **Job Recommendations Request**:
   `GET /api/jobs/recommendations/{resumeId}`
   $\to$ `JobController.getRecommendations(...)`
   $\to$ `JobRecommendationService.getRecommendations(...)` (explicit `@Transactional(readOnly = true)`)
   $\to$ `JobProviderRegistry.search(targetRole, ...)`
   $\to$ **Conflict:** Direct `INSERT` attempted inside an explicit `@Transactional(readOnly = true)` context, guaranteeing immediate abort.

4. **Direct User Keyword Search**:
   `GET /api/jobs/search?query=Java`
   $\to$ `JobController.searchJobs(...)`
   $\to$ Previously relied on `JobProviderRegistry` to persist history, causing nested transaction boundary failures and coupling failures.

---

## 2. Architectural Refactoring

### Principle of Separation of Concerns

```
                                          ┌────────────────────────────────────────┐
                                          │          JobController                 │
                                          └──────┬──────────────────────────┬──────┘
                                                 │                          │
                                  1. searchJobs(criteria)       2. (If query present & user auth)
                                                 │                 recordSearch() [REQUIRES_NEW]
                                                 ▼                          ▼
                                   ┌──────────────────────────┐    ┌──────────────────────────┐
                                   │   JobProviderRegistry    │    │ JobSearchHistoryService  │
                                   │  (Pure Orchestrator)     │    │  (Isolated Persistence)  │
                                   └─────────────┬────────────┘    └──────────────────────────┘
                                                 │
                                 ┌───────────────┴───────────────┐
                                 ▼                               ▼
                     ┌───────────────────────┐       ┌───────────────────────┐
                     │  RemotiveJobProvider  │       │   LocalJobProvider    │
                     └───────────────────────┘       └───────────────────────┘
```

### Key Architectural Changes:

1. **`JobProviderRegistry` is Now a Pure Orchestrator**:
   - Completely stripped of any `JobSearchHistoryService` dependency.
   - Zero database write operations.
   - Zero `@Transactional` annotations (neither class-level nor method-level).
   - Sole responsibility: Query configured providers (`RemotiveJobProvider`, `LocalJobProvider`), aggregate responses, apply normalized filtering/sorting, enrich with user save/application state, paginate, and return normalized DTOs.
   - Can now be safely invoked from any context (read-only transactions, read-write transactions, background schedulers, or non-transactional code) without transaction pollution.

2. **Explicit Responsibility in `JobController.searchJobs()`**:
   - `searchJobs()` first delegates retrieval to `providerRegistry.search(criteria)`.
   - After retrieving results, if and only if:
     - `criteria.query()` is non-null and non-blank, and
     - `currentUser != null`,
   - `JobController` explicitly calls `searchHistoryService.recordSearch(...)`.
   - **Fault Isolation**: Wrapped in a localized `try-catch` block. If search-history recording encounters any database hiccup, it logs a warning (`log.warn(...)`) and still returns HTTP 200 with the full job search results. A history failure can never break job discovery.

3. **Analytics & Recommendations Isolation**:
   - `JobMarketAnalyticsService` and `JobRecommendationService` only invoke `providerRegistry.search(...)`.
   - Because `JobProviderRegistry` does not know or care about search history, analytics and recommendation queries never generate history entries or touch writable database tables.

4. **Robust `JobSearchHistoryService` Persistence**:
   - Retains `@Transactional(propagation = Propagation.REQUIRES_NEW)` to ensure any history write executes in its own isolated transaction boundary.
   - Uses `userRepository.findById(userId).orElse(null)` instead of lazy proxies (`getReferenceById`) to prevent `LazyInitializationException` across boundaries.
   - Trims and safely truncates search parameters before entity construction.

5. **`JobSearchHistory` Entity**:
   - Guarantees timestamp initialization (`this.searchedAt = Instant.now()`) in all constructors.

6. **Repository Case Sensitivity Normalization**:
   - Updated `JobRepository.java` queries to handle case-insensitive matching (`UPPER(:employmentType) = 'ALL'` and `UPPER(:experienceLevel) = 'ALL'`).

---

## 3. Comprehensive Verification & Test Results

### 1. Integration Test Suite (`JobSearchManualQueryIntegrationTest`)
Located at: `backend/src/test/java/com/careeriq/job/controller/JobSearchManualQueryIntegrationTest.java`

| # | Test Method | Scenario Verified | Result |
|---|---|---|---|
| 1 | `test1_manualSearch_withValidQuery_recordsHistoryAndReturns200` | Manual search with "Java" records history in DB and returns HTTP 200 with live jobs | **PASSED** |
| 2 | `test2_manualSearch_withWhitespace_recordsTrimmedQuery` | Search with `"   Spring Boot   "` trims query before persistence | **PASSED** |
| 3 | `test3_marketOverview_executed_noDatabaseConflict` | `/api/jobs/market/overview` runs without touching `job_search_history` | **PASSED** |
| 4 | `test4_topSkills_executed_noDatabaseConflict` | `/api/jobs/market/skills` computes top skills without touching `job_search_history` | **PASSED** |
| 5 | `test5_analyticsRequests_neverCreateSearchHistoryRecords` | Successive analytics calls produce 0 interactions with `searchHistoryRepository` | **PASSED** |
| 6 | `test6_historyPersistenceFailure_doesNotFailManualSearch` | DB exception in history persistence returns HTTP 200 with results (fault isolated) | **PASSED** |
| 7 | `test7_providerHttpFailure_doesNotFailOtherProviders` | Remotive 503 error falls back gracefully to local database jobs | **PASSED** |
| 8 | `test8_twoUsers_cannotAccessEachOthersSearchHistory` | Multi-user isolation: User A cannot see User B's search history | **PASSED** |
| 9 | `test9_search_providerAll_aggregatesProviders` | `provider=all` aggregates Remotive + Local jobs with proper attribution | **PASSED** |
| 10 | `test10_search_providerRemotive_routesToRemotiveOnly` | `provider=remotive` routes solely to Remotive provider | **PASSED** |
| 11 | `test11_search_withEmptyKeyword_doesNotRecordHistory` | Empty keyword search returns jobs without recording search history | **PASSED** |
| 12 | `test12_concurrentSearches_doNotCreateTransactionConflicts` | 10 concurrent threads searching in parallel succeed with 0 rollback conflicts | **PASSED** |

**Summary**: 12 of 12 tests passed (Time: 4.750s).

### 2. Full Backend Test Suite
- Command: `mvnw.cmd clean test`
- **Result**: `Tests run: 130, Failures: 0, Errors: 0, Skipped: 0`
- **Build Status**: `BUILD SUCCESS` (Total time: 43.244s)

### 3. Frontend Unit Test Suite
- Command: `npm test -- --watch=false`
- **Result**: `Test Files: 10 passed (10), Tests: 35 passed (35)`
- **All Suites Passing**: `ai.service`, `job.service`, `resume.service`, `resume-intelligence.service`, `match-analysis.service`, `dashboard.service`, `application.service`, `interview.service`, `auth.guard`, `app.component`.

### 4. Frontend Production Build
- Command: `npm run build`
- **Result**: `Application bundle generation complete` (Zero TypeScript or bundling errors).

---

## 4. End-to-End Verification Instructions

To verify in a running browser environment:

1. **Start PostgreSQL**: Ensure `careeriq_db` is running on port 5432.
2. **Start Backend**:
   ```bash
   cd backend
   set JAVA_HOME=C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1
   mvnw.cmd spring-boot:run
   ```
3. **Start Frontend**:
   ```bash
   cd frontend
   npm start
   ```
4. **Browser Testing Steps**:
   - Navigate to `http://localhost:4200/jobs`.
   - Observe initial load: verified positions retrieve Remotive live feed (e.g. 50 positions), no 500 errors.
   - Enter manual search keyword `"Java"` and press Enter:
     - Positions filter and display live Java positions.
     - Status remains 200 OK.
     - Search history pill `"Java"` appears under Recent Searches.
   - Check Backend Log Output:
     - Notice zero occurrences of `SQLState: 25006` or `UnexpectedRollbackException`.
   - Click Market Overview tab or trigger skills breakdown:
     - Successfully displays market insights without any transaction conflict.
