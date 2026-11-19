-- =============================================================================
-- CareerIQ Database Creation Script
-- Target RDBMS: PostgreSQL 16+
-- Exact Database Name: careeriq_db
--
-- Execution via psql:
--   psql -U postgres -h localhost -p 5432 -f create_database.sql
--
-- Execution via pgAdmin 4:
--   Connect to PostgreSQL server -> Open Query Tool -> Run this script.
--
-- Security Notice: Do NOT store passwords in this script or commit them to git.
-- =============================================================================

-- 1. Create careeriq_db database if it does not already exist
SELECT 'CREATE DATABASE careeriq_db WITH OWNER = postgres ENCODING = ''UTF8'''
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'careeriq_db')\gexec

-- 2. Connect to the careeriq_db database
\c careeriq_db;

-- 3. Grant schema permissions
GRANT ALL ON SCHEMA public TO postgres;

-- 4. Enable useful extensions (e.g. UUID generation, cryptographic hashing)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
