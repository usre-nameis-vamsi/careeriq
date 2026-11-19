# CareerIQ — PostgreSQL Database Architecture & Setup Guide

This directory contains version-controlled database documentation, administrative setup scripts, and architectural references for the **CareerIQ** PostgreSQL database.

---

## 1. Database Specifications

| Parameter | Specification |
| :--- | :--- |
| **RDBMS** | PostgreSQL 16+ (or 18+) |
| **Exact Database Name** | `careeriq_db` *(No spaces, underscores, or typos)* |
| **Default Port** | `5432` |
| **Default Superuser** | `postgres` |
| **Encoding** | `UTF8` |
| **Collation & Ctype** | `en_US.UTF-8` or system default |
| **ORM / DDL Policy** | Hibernate `ddl-auto=validate` |
| **Migration Engine** | Flyway 10+ (managed automatically via Spring Boot) |
| **Executable Migrations** | `backend/src/main/resources/db/migration/` |

> [!IMPORTANT]
> **Database Name Rule**: The database name must be strictly `careeriq_db`. Typographical variations such as `care eri q_db` or spaces are invalid and will cause Spring Boot database connection failures.

> [!CAUTION]
> **Credential Security**: Never hardcode, store, or commit database passwords into SQL scripts, configuration files, or documentation. Use environment variables (`DB_PASSWORD`, `DB_USERNAME`) or pgAdmin's encrypted password manager.

---

## 2. Setting Up `careeriq_db` via pgAdmin 4

Follow these steps to create and configure the database in pgAdmin 4 on Windows:

### Step 1: Connect to Server
1. Launch **pgAdmin 4** from your Windows Start Menu.
2. In the left **Browser** tree, expand **Servers** -> **PostgreSQL 16** (or **PostgreSQL 18**).
3. Enter your master password when prompted.

### Step 2: Create the Database
1. Right-click on **Databases** -> select **Create** -> **Database...**
2. In the **General** tab:
   - **Database**: Enter exactly `careeriq_db`
   - **Owner**: Select `postgres` (or your dedicated CareerIQ user)
   - **Comment**: `CareerIQ Production & Local Development Database`
3. In the **Definition** tab:
   - **Encoding**: Select `UTF8`
4. Click **Save**.

### Step 3: Flyway Automatic Execution
Executable migration files are intentionally maintained in:
```
backend/src/main/resources/db/migration/
```
When you launch the Spring Boot backend (`mvnw.cmd spring-boot:run`), Flyway automatically:
1. Detects `careeriq_db`.
2. Creates the migration tracking table `flyway_schema_history`.
3. Executes [V1__initial_schema.sql](file:///c:/Users/Chanumolu%20Vamsi/Downloads/AI%20Projects/CareerIQ/backend/src/main/resources/db/migration/V1__initial_schema.sql).
4. Verifies schema integrity while Hibernate validates all JPA entities with `ddl-auto=validate`.

---

## 3. Creating `careeriq_db` via `psql` Command Line

If you prefer the command line, you can execute the setup using `psql.exe`:

```powershell
# In PowerShell:
$env:PGPASSWORD = "your_database_password_here"
& "C:\Program Files\PostgreSQL\16\bin\psql.exe" -U postgres -p 5432 -f ".\database\scripts\create_database.sql"
```

Or connect interactively:
```cmd
:: In Command Prompt:
psql -U postgres -h localhost -p 5432
```
```sql
CREATE DATABASE careeriq_db WITH OWNER = postgres ENCODING = 'UTF8';
\c careeriq_db;
```

---

## 4. Migration Architecture & Directory Layout

To maintain a single source of truth and prevent migration drift, database files are organized as follows:

```
CareerIQ/
├── database/
│   ├── README.md                  # This setup and architecture guide
│   ├── schema/
│   │   └── schema-reference.sql   # Version-controlled reference schema & documentation
│   └── scripts/
│       ├── create_database.sql    # Administrative DB creation script
│       └── maintenance.sql        # Diagnostic & verification SQL queries
└── backend/
    └── src/main/resources/
        └── db/migration/
            ├── V1__initial_schema.sql       # Baseline schema: users, user_profiles
            └── V2__resume_management.sql    # Phase 2: resumes table & indexes
```

---

## 5. Schema Reference Summary

### `users` Table
Stores registered users, authentication identity, and primary role.
- `id` (BIGSERIAL PRIMARY KEY)
- `email` (VARCHAR(255) NOT NULL UNIQUE)
- `full_name` (VARCHAR(255) NOT NULL)
- `role` (VARCHAR(50) NOT NULL DEFAULT 'USER')
- `created_at` (TIMESTAMPTZ NOT NULL)
- `updated_at` (TIMESTAMPTZ NOT NULL)

### `user_profiles` Table
Stores extended career intelligence and background information.
- `id` (BIGSERIAL PRIMARY KEY)
- `user_id` (BIGINT UNIQUE REFERENCES users(id) ON DELETE CASCADE)
- `current_job_role` (VARCHAR(255))
- `target_role` (VARCHAR(255))
- `years_of_experience` (INTEGER DEFAULT 0)
- `skills` (TEXT)
- `updated_at` (TIMESTAMPTZ NOT NULL)

### `resumes` Table (Phase 2)
Stores candidate resume metadata, file storage pointers, deterministic parsing results, and raw extracted text for downstream ATS matching.
- `id` (BIGSERIAL PRIMARY KEY)
- `title` (VARCHAR(255) NOT NULL)
- `candidate_name` (VARCHAR(255) NOT NULL)
- `candidate_email` (VARCHAR(255) NOT NULL)
- `candidate_phone` (VARCHAR(50))
- `target_role` (VARCHAR(255) NOT NULL)
- `professional_summary` (TEXT)
- `skills` (TEXT NOT NULL)
- `experience_years` (INTEGER NOT NULL DEFAULT 0 CHECK (experience_years >= 0))
- `education` (VARCHAR(500))
- `original_filename` (VARCHAR(255))
- `stored_filename` (VARCHAR(255) UNIQUE)
- `file_type` (VARCHAR(50))
- `file_size_bytes` (BIGINT)
- `extracted_text` (TEXT)
- `extraction_status` (VARCHAR(30) NOT NULL DEFAULT 'PENDING')
- `created_at` (TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)
- `updated_at` (TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)

---

## 6. Verifying Schema in pgAdmin 4

After starting the Spring Boot backend, verify in pgAdmin 4:
1. Expand **careeriq_db** -> **Schemas** -> **public** -> **Tables**.
2. Confirm the presence of:
   - `flyway_schema_history`
   - `users`
   - `user_profiles`
   - `resumes` (Phase 2)
3. Right-click on `flyway_schema_history` -> **View/Edit Data** -> **All Rows** to confirm that both `V1` and `V2` migrations are applied with `installed_on` timestamps and `success = true`.
4. Run a query in Query Tool:
   ```sql
   SELECT id, title, candidate_name, candidate_email, target_role, extraction_status, created_at
   FROM resumes
   ORDER BY created_at DESC;
   ```
