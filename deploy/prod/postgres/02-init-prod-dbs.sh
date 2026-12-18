#!/usr/bin/env bash
set -euo pipefail

# Configure least-privilege role passwords, isolated service databases,
# and strict TLS-only pg_hba.conf (rejecting all non-SSL connections).

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
    ALTER ROLE hyrrapp_migrator WITH PASSWORD '${FLYWAY_DB_PASSWORD}';
    ALTER ROLE hyrrapp_app WITH PASSWORD '${DB_PASSWORD}';
    ALTER ROLE hyrrapp_search_user WITH PASSWORD '${SEARCH_DB_PASSWORD:-${DB_PASSWORD}}';
    ALTER ROLE hyrrapp_billing_user WITH PASSWORD '${BILLING_DB_PASSWORD:-${DB_PASSWORD}}';
    ALTER ROLE hyrrapp_notification_user WITH PASSWORD '${NOTIFICATION_DB_PASSWORD:-${DB_PASSWORD}}';
    ALTER ROLE hyrrapp_jobs_user WITH PASSWORD '${JOBS_DB_PASSWORD:-${DB_PASSWORD}}';
EOSQL

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "postgres" <<-EOSQL
    SELECT 'CREATE DATABASE hyrrapp_search OWNER hyrrapp_migrator'
    WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'hyrrapp_search')\gexec
EOSQL

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "hyrrapp_search" <<-EOSQL
    REVOKE ALL ON SCHEMA public FROM PUBLIC;
    GRANT USAGE, CREATE ON SCHEMA public TO hyrrapp_migrator;
    GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO hyrrapp_migrator;
    GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO hyrrapp_migrator;
    GRANT USAGE ON SCHEMA public TO hyrrapp_search_user;
    GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO hyrrapp_search_user;
    GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO hyrrapp_search_user;
    ALTER DEFAULT PRIVILEGES FOR ROLE hyrrapp_migrator IN SCHEMA public
        GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO hyrrapp_search_user;
    ALTER DEFAULT PRIVILEGES FOR ROLE hyrrapp_migrator IN SCHEMA public
        GRANT USAGE, SELECT ON SEQUENCES TO hyrrapp_search_user;
EOSQL

# Enforce TLS-only client authentication (reject all plaintext connections)
cat > "${PGDATA}/pg_hba.conf" <<'EOF'
local   all             all                                     scram-sha-256
hostnossl all           all             0.0.0.0/0               reject
hostnossl all           all             ::/0                    reject
hostssl all             all             0.0.0.0/0               scram-sha-256
hostssl all             all             ::/0                    scram-sha-256
EOF
