# Production Configuration Reference

## Core Environment Variables

| Variable | Default | Purpose | Sensitive |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` | Active Spring profile (`dev`, `test`, `prod`) | No |
| `SERVER_PORT` | `8080` | HTTP port for the application | No |
| `DB_HOST` | `localhost` | PostgreSQL hostname | No |
| `DB_PORT` | `5432` | PostgreSQL port | No |
| `DB_NAME` | `hyrrapp` | PostgreSQL database name | No |
| `DB_USERNAME` | `postgres` | Database username | No |
| `DB_PASSWORD` | - | Database password | **YES** |
| `SPRING_DATASOURCE_URL` | Derived from DB_* | Full JDBC connection URL | No |
| `SPRING_SQL_INIT_MODE` | `never` in prod (`always` in local) | DDL schema initialization mode | No |
| `JWT_SECRET` | - | 256-bit cryptographically secure secret (min 32 bytes) | **YES** |
| `JWT_EXPIRATION_MS` | `86400000` | Token expiration in milliseconds | No |
| `CORS_ALLOWED_ORIGINS` | empty | Comma-separated allowed CORS origins | No |
| `RATE_LIMIT_ENABLED` | `true` | Enable/disable rate limiting | No |
| `RATE_LIMIT_RPM` | `100` | Max requests per minute per IP | No |
| `RATE_LIMIT_AUTH_RPM` | `15` | Max auth requests per minute per IP | No |

## Calendar & Scheduling Configuration

| Variable | Default | Purpose | Sensitive |
|---|---|---|---|
| `CALENDAR_ENABLED` | `true` | Enable internal calendar and interview scheduling | No |
| `GOOGLE_CALENDAR_ENABLED` | `false` | Enable Google Calendar & Meet integration | No |
| `GOOGLE_CLIENT_ID` | empty | Google OAuth 2.0 Client ID | No |
| `GOOGLE_CLIENT_SECRET` | empty | Google OAuth 2.0 Client Secret | **YES** |
| `GOOGLE_REDIRECT_URI` | `http://localhost:8080/api/calendar/google/callback` | OAuth redirect callback URI | No |
| `MICROSOFT_CALENDAR_ENABLED` | `false` | Enable Microsoft Outlook & Teams integration | No |
| `MICROSOFT_CLIENT_ID` | empty | Microsoft Entra App (client) ID | No |
| `MICROSOFT_CLIENT_SECRET` | empty | Microsoft Entra client secret | **YES** |
| `MICROSOFT_TENANT_ID` | `common` | Microsoft Entra Tenant ID | No |
| `MICROSOFT_REDIRECT_URI` | `http://localhost:8080/api/calendar/microsoft/callback` | OAuth redirect callback URI | No |
| `CALENDAR_REMINDER_POLL_MS` | `15000` | Scheduled reminder polling frequency (ms) | No |

## Connection Pool Configuration (HikariCP)
- `HIKARI_MAX_POOL_SIZE` (default 20)
- `HIKARI_MIN_IDLE` (default 5)
- `HIKARI_CONN_TIMEOUT_MS` (default 30000)
- `HIKARI_IDLE_TIMEOUT_MS` (default 300000)
- `HIKARI_MAX_LIFETIME_MS` (default 1800000)