-- ==============================================================================
-- HirrApp Production PostgreSQL Least-Privilege Role Provisioning
-- Replaces superuser ('postgres') Flyway & runtime access with separated roles:
--   1. hyrrapp_migrator: DDL owner for Flyway migrations (NOSUPERUSER)
--   2. hyrrapp_app / service users: DML-only runtime roles (SELECT/INSERT/UPDATE/DELETE)
--
-- Passwords MUST be injected via psql variables (-v migrator_password=...)
-- or external secret manager; never hardcode credentials in SQL files.
-- ==============================================================================

\set ON_ERROR_STOP on

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_migrator') THEN
        CREATE ROLE hyrrapp_migrator
            WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_app') THEN
        CREATE ROLE hyrrapp_app
            WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_search_user') THEN
        CREATE ROLE hyrrapp_search_user
            WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_billing_user') THEN
        CREATE ROLE hyrrapp_billing_user
            WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_notification_user') THEN
        CREATE ROLE hyrrapp_notification_user
            WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'hyrrapp_jobs_user') THEN
        CREATE ROLE hyrrapp_jobs_user
            WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS;
    END IF;
END
$$;

-- Scope DDL privileges exclusively to hyrrapp_migrator within the current database
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO hyrrapp_migrator;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO hyrrapp_migrator;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO hyrrapp_migrator;

-- Grant DML-only privileges to runtime application roles (zero DDL)
GRANT USAGE ON SCHEMA public TO hyrrapp_app, hyrrapp_search_user, hyrrapp_billing_user, hyrrapp_notification_user, hyrrapp_jobs_user;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO hyrrapp_app, hyrrapp_search_user, hyrrapp_billing_user, hyrrapp_notification_user, hyrrapp_jobs_user;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO hyrrapp_app, hyrrapp_search_user, hyrrapp_billing_user, hyrrapp_notification_user, hyrrapp_jobs_user;

-- Ensure future tables/sequences created by hyrrapp_migrator automatically grant DML to runtime roles
ALTER DEFAULT PRIVILEGES FOR ROLE hyrrapp_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO hyrrapp_app, hyrrapp_search_user, hyrrapp_billing_user, hyrrapp_notification_user, hyrrapp_jobs_user;

ALTER DEFAULT PRIVILEGES FOR ROLE hyrrapp_migrator IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO hyrrapp_app, hyrrapp_search_user, hyrrapp_billing_user, hyrrapp_notification_user, hyrrapp_jobs_user;
