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
| `JWT_SECRET` | - | 256-bit HMAC secret key for JWT signing | **YES** |
| `JWT_EXPIRATION_MS` | `86400000` | Token expiration in milliseconds | No |
| `CORS_ALLOWED_ORIGINS` | empty | Comma-separated allowed CORS origins | No |
| `RATE_LIMIT_ENABLED` | `true` | Enable/disable rate limiting | No |
| `RATE_LIMIT_RPM` | `100` | Max requests per minute per IP | No |
| `RATE_LIMIT_AUTH_RPM` | `15` | Max auth requests per minute per IP | No |

## Connection Pool Configuration (HikariCP)
- `HIKARI_MAX_POOL_SIZE` (default 20)
- `HIKARI_MIN_IDLE` (default 5)
- `HIKARI_CONN_TIMEOUT_MS` (default 30000)
- `HIKARI_IDLE_TIMEOUT_MS` (default 300000)
- `HIKARI_MAX_LIFETIME_MS` (default 1800000)