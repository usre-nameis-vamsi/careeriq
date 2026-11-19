-- =============================================================================
-- CareerIQ Database Maintenance & Diagnostics Script
-- Target Database: careeriq_db (PostgreSQL)
-- =============================================================================

-- 1. Verify Database Name, Encoding, and Collation
SELECT
    datname AS database_name,
    pg_encoding_to_char(encoding) AS encoding,
    datcollate AS collation,
    datctype AS ctype
FROM pg_database
WHERE datname = 'careeriq_db';

-- 2. Inspect Flyway Migration Status & Checksums
-- (Populated automatically once Spring Boot backend starts)
SELECT
    installed_rank,
    version,
    description,
    type,
    script,
    checksum,
    installed_by,
    installed_on,
    execution_time,
    success
FROM flyway_schema_history
ORDER BY installed_rank ASC;

-- 3. Check Table Row Counts & Disk Usage
SELECT
    relname AS table_name,
    n_live_tup AS estimated_row_count,
    pg_size_pretty(pg_total_relation_size(relid)) AS total_size,
    pg_size_pretty(pg_relation_size(relid)) AS data_size,
    pg_size_pretty(pg_indexes_size(relid)) AS index_size
FROM pg_stat_user_tables
ORDER BY pg_total_relation_size(relid) DESC;

-- 4. Check Active Database Connections
SELECT
    pid,
    usename,
    application_name,
    client_addr,
    backend_start,
    state,
    query
FROM pg_stat_activity
WHERE datname = 'careeriq_db';
