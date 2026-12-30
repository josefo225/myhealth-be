-- ============================================================================
-- myhealth - PostgreSQL schema
-- The database only stores data: all business rules live in the backend.
-- Docker runs this file only when the data volume is empty. Each feature adds
-- its own tables here.
-- ============================================================================

CREATE SCHEMA myhealth;
SET search_path TO myhealth;
