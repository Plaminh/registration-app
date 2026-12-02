\set ON_ERROR_STOP on
BEGIN;
SET client_encoding = 'UTF8';
SET TIME ZONE 'UTC';

\ir schema/01_accounts.sql
COMMIT;
\echo 'Registration app schema created successfully.'
