# CareerIQ — Render PostgreSQL Backup, Migration & Restoration Guide

This guide details the procedure for exporting the existing local PostgreSQL database (`careeriq_db`) and restoring user data safely into a new Render PostgreSQL instance.

---

## 1. Exporting the Local PostgreSQL Database

### 1.1 Compressed Custom-Format Dump (Recommended)
From PowerShell or terminal (using pgAdmin or PostgreSQL 16 bin directory):

```powershell
# Set local database password for authentication
$env:PGPASSWORD = "your_local_postgres_password"

# Export complete database in PostgreSQL custom format (-F c includes blobs, enables selective restore)
pg_dump -h localhost -p 5432 -U postgres -d careeriq_db -F c -b -v -f "careeriq_backup_$(Get-Date -Format 'yyyyMMdd_HHmmss').dump"

# Clear password from session
$env:PGPASSWORD = $null
```

### 1.2 Plain-Text SQL Data-Only Export (Alternative for Table-by-Table Migration)
```powershell
pg_dump -h localhost -p 5432 -U postgres -d careeriq_db --data-only --inserts -f "careeriq_data_only.sql"
```

---

## 2. Protecting the Backup

1. **Storage Location**: Store the `.dump` file in a secure, encrypted local folder or private cloud vault.
2. **Exclusion from Source Control**: The root `.gitignore` excludes `*.dump`, `*.sql.gz`, and database exports from being committed to Git.
3. **Sensitive Data Warning**: The backup dump contains user password hashes (BCrypt) and user profile data. Do not upload to public drives or share across insecure channels.

---

## 3. Production Migration Procedure (Phase 5.2)

### Recommended Workflow: Schema by Flyway + Selective Data Restoration
To guarantee that table constraints, sequences, and `flyway_schema_history` are 100% aligned with the Spring Boot application:

#### Step 1: Create the Render PostgreSQL Instance
- In Render Dashboard: New -> PostgreSQL -> Database: `careeriq_db`, User: `careeriq_user`.
- Render will generate the internal and external connection URLs.

#### Step 2: Allow Backend Flyway to Initialize Schema
- Deploy the CareerIQ backend service on Render with `FLYWAY_ENABLED=true`.
- On startup, Flyway connects to the empty `careeriq_db` and sequentially executes:
  - `V1__initial_schema.sql`
  - `V2__resume_management.sql`
  - `V3__phase3_core_schema.sql`
  - `V4__phase3_5_auth_and_user_isolation.sql`
  - `V5__resume_intelligence.sql`
  - `V6__job_intelligence.sql`
  - `V7__interview_quizzes_profile_personalization.sql`
  - `V8__interview_difficulty_progress.sql`
- Verify backend log: `Successfully applied 8 migrations to schema "public"`.

#### Step 3: Restore Existing User Records (Data-Only)
Connect using the Render External Database URL:

```powershell
$env:PGPASSWORD = "<render_external_db_password>"
$RENDER_HOST = "<dpg-xxxx-a.render.com>"
$RENDER_PORT = "5432"
$RENDER_USER = "careeriq_user"
$RENDER_DB   = "careeriq_db"

# Restore user tables while preserving foreign key constraints and disabling triggers during import
pg_restore -h $RENDER_HOST -p $RENDER_PORT -U $RENDER_USER -d $RENDER_DB `
  --data-only `
  --disable-triggers `
  -t users `
  -t user_profiles `
  -t user_preferences `
  -t resumes `
  -t resume_analyses `
  -t resume_optimizations `
  -t job_applications `
  -t application_history `
  -t saved_jobs `
  -t user_subsection_progress `
  -t quiz_attempts `
  -t quiz_attempt_answers `
  -v "careeriq_backup.dump"

$env:PGPASSWORD = $null
```

---

## 4. Verification & Validation Queries

After restoration, execute the following SQL checks in pgAdmin or `psql` connected to Render PostgreSQL:

```sql
-- 1. Verify Flyway migrations completed cleanly
SELECT version, description, type, installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;

-- 2. Verify user accounts were restored
SELECT count(*) AS total_users FROM users;

-- 3. Verify user profiles and preferences
SELECT count(*) AS total_profiles FROM user_profiles;
SELECT count(*) AS total_preferences FROM user_preferences;

-- 4. Verify resumes and extracted data
SELECT count(*) AS total_resumes FROM resumes;
SELECT count(*) AS total_analyses FROM resume_analyses;

-- 5. Verify tracked applications
SELECT count(*) AS total_applications FROM job_applications;

-- 6. Verify curriculum data integrity
SELECT count(*) AS total_subsections FROM interview_curriculum_subsections;

-- 7. Reset PostgreSQL sequences to ensure next auto-increment IDs do not collide
SELECT setval('users_id_seq', COALESCE((SELECT MAX(id) FROM users), 1));
SELECT setval('resumes_id_seq', COALESCE((SELECT MAX(id) FROM resumes), 1));
SELECT setval('job_applications_id_seq', COALESCE((SELECT MAX(id) FROM job_applications), 1));
```
