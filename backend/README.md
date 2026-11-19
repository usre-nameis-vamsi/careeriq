# CareerIQ - Spring Boot Backend API

REST API backend for CareerIQ built with Java 21, Spring Boot 3.3.5, Spring Data JPA, PostgreSQL, Flyway, and Jakarta Validation.

---

## 1. Prerequisites

- **Java Development Kit (JDK)**: JDK 21 (e.g. Eclipse Adoptium Temurin 21)
  - Ensure `JAVA_HOME` points to your JDK 21 installation (e.g., `C:\Users\<username>\.jdk\jdk-21.0.12.1+1`).
- **PostgreSQL**: PostgreSQL 16+ running locally on port `5432` (managed via pgAdmin 4).
- **pgAdmin 4**: Use pgAdmin 4 to verify or create the target database.

---

## 2. PostgreSQL Database Setup (pgAdmin 4)

1. Open **pgAdmin 4** on Windows.
2. Connect to your local PostgreSQL server (default port `5432`).
3. Right-click on **Databases** -> **Create** -> **Database...**
4. Set the database name to exactly:
   ```
   careeriq_db
   ```
5. Click **Save**.
6. The application uses Flyway to automatically apply database migrations (`V1__initial_schema.sql`) on startup. Hibernate validates the schema using `ddl-auto=validate`.

---

## 3. Environment Variables

The backend uses environment variables for database connectivity and security. Defaults are provided for local development:

| Variable | Description | Default |
| :--- | :--- | :--- |
| `DB_HOST` | PostgreSQL host address | `localhost` |
| `DB_PORT` | PostgreSQL port | `5432` |
| `DB_NAME` | Database name | `careeriq_db` |
| `DB_USERNAME` | PostgreSQL username | `postgres` |
| `DB_PASSWORD` | PostgreSQL password | *(empty / prompt for password)* |
| `DB_URL` | Full JDBC connection URL override | `jdbc:postgresql://localhost:5432/careeriq_db` |
| `PORT` | HTTP Server port | `8080` |
| `GEMINI_API_KEY` | Google Gemini AI API key | *(empty / disabled)* |
| `GEMINI_MODEL` | Active Gemini Model identifier | `gemini-3.5-flash` |
| `GEMINI_CONNECT_TIMEOUT_MS` | Gemini connection timeout (ms) | `10000` |
| `GEMINI_READ_TIMEOUT_MS` | Gemini read timeout (ms) | `30000` |
| `REMOTIVE_ENABLED` | Enable Remotive live job feed | `true` |
| `ADZUNA_APP_ID` | Adzuna Developer Application ID | *(empty / disabled)* |
| `ADZUNA_APP_KEY` | Adzuna Developer Application Key | *(empty / disabled)* |
| `JOB_FRESHNESS_STALE_DAYS` | Days after which vacancy is flagged stale | `14` |
| `JOB_FRESHNESS_EXPIRED_DAYS` | Days after which vacancy expires | `30` |

---

## 4. Windows Startup Instructions

Open a terminal (PowerShell or Command Prompt) and navigate to the `backend/` folder:

```powershell
cd "c:\Users\Chanumolu Vamsi\Downloads\AI Projects\CareerIQ\backend"
```

### Option A: Running with PowerShell (Recommended)

```powershell
# 1. Set JAVA_HOME to JDK 21
$env:JAVA_HOME = "C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1"

# 2. Set your PostgreSQL password (replace with your pgAdmin master password)
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "your_database_password_here"

# 3. Start the application
.\mvnw.cmd spring-boot:run
```

### Option B: Running with Command Prompt (cmd.exe)

```cmd
:: 1. Set JAVA_HOME to JDK 21
set JAVA_HOME=C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1

:: 2. Set database credentials
set DB_USERNAME=postgres
set DB_PASSWORD=your_database_password_here

:: 3. Start the application
mvnw.cmd spring-boot:run
```

---

## 5. Building and Running Tests

To compile, run unit/integration tests, and package the application into a JAR:

```powershell
$env:JAVA_HOME = "C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1"
.\mvnw.cmd clean test
```

To create a production executable JAR:

```powershell
$env:JAVA_HOME = "C:\Users\Chanumolu Vamsi\.jdk\jdk-21.0.12.1+1"
.\mvnw.cmd clean package
```

---

## 6. Verifying the Health-Check REST Endpoint

Once the server is running, verify the service is up:

- **Browser**: [http://localhost:8080/api/health](http://localhost:8080/api/health)
- **PowerShell**:
  ```powershell
  Invoke-RestMethod -Uri http://localhost:8080/api/health
  ```
- **Curl**:
  ```bash
  curl -X GET http://localhost:8080/api/health
  ```

### Expected Response:
```json
{
  "status": "UP",
  "service": "careeriq-backend",
  "version": "1.0.0",
  "timestamp": "2026-10-29T14:30:00Z",
  "environment": "running"
}
```

---

## 7. Google Gemini AI Integration Endpoints

Protected under JWT authentication (`/api/ai/**`):

- **Status**: `GET /api/ai/status` (provider, configured flag, model name, connection status)
- **Connection Test**: `POST /api/ai/validate-connection` (minimal ping prompt)
- **Prompt Generation**: `POST /api/ai/generate`
  - Accepts `prompt`, `taskType` (`GENERAL`, `RESUME_OPTIMIZATION`, `JOB_ANALYSIS`, `INTERVIEW_PREP`, `ATS_SCORING`), and optional `context`.
  - Returns `generatedText`, `provider`, `model`, `executionTimeMs`, and token metrics.

---

## 8. AI Resume Intelligence & ATS Analysis Endpoints (Phase 4.2)

Protected under JWT authentication (`/api/resumes/{resumeId}/**`):

- **Trigger Full Analysis**: `POST /api/resumes/{resumeId}/analysis`
- **Latest Analysis**: `GET /api/resumes/{resumeId}/analysis/latest`
- **Analysis History**: `GET /api/resumes/{resumeId}/analysis/history`
- **Intelligence Summary**: `GET /api/resumes/{resumeId}/intelligence-summary`
- **Job Matching & Gap Evaluation**: `POST /api/resumes/{resumeId}/match-job`
- **Skill Gaps**: `GET /api/resumes/{resumeId}/skill-gaps`
- **Generate STAR Rewrites**: `POST /api/resumes/{resumeId}/optimize`
- **List Optimization Suggestions**: `GET /api/resumes/{resumeId}/optimizations`
- **Accept Rewrite**: `POST /api/resumes/{resumeId}/optimizations/{optId}/accept`
- **Reject Rewrite**: `POST /api/resumes/{resumeId}/optimizations/{optId}/reject`

---

## 9. AI Job Intelligence & Market Discovery Endpoints (Phase 4.3)

Protected under JWT authentication (`/api/jobs/**`):

- **Live Job Search**: `GET /api/jobs/search?query=...&location=...&workArrangement=...&page=1&limit=15`
- **Provider Status**: `GET /api/jobs/providers/status` (Health and credentials diagnostics)
- **Analyze Job**: `POST /api/jobs/{id}/analyze` (Extract structured requirements using Gemini AI)
- **Parse Description**: `POST /api/jobs/parse-description` (Extract requirements from raw pasted text)
- **Match Resume with Job**: `POST /api/jobs/{id}/match-resume?resumeId={id}` (5-dimension fit calculation)
- **Match Resume with Description**: `POST /api/jobs/match-description` (Ad-hoc match analysis)
- **Match History**: `GET /api/jobs/matches/history` (User's prior match audit runs)
- **Smart Recommendations**: `GET /api/jobs/recommendations?resumeId={id}&limit=15`
- **Market Demand Overview**: `GET /api/jobs/market/overview` (Skill frequency rollups and sample size)
- **Market Skills Breakdown**: `GET /api/jobs/market/skills`
- **Bookmark Job**: `POST /api/jobs/{id}/save`
- **Remove Bookmark**: `DELETE /api/jobs/{id}/save`
- **Saved Jobs**: `GET /api/jobs/saved`
- **Track Application**: `POST /api/jobs/{id}/apply`
- **Search History**: `GET /api/jobs/search/history`
