# HirrApp Microservices Configuration & Secrets Hygiene Standard

## 1. Externalized Configuration Principles

HirrApp microservices strictly follow **The Twelve-Factor App** methodology (Factor III: Config). Configuration that varies between deployments (local development, test, staging, production) must be stored in the environment and injected through external configuration keys.

### Core Rules:
1. **Zero Hardcoded Secrets**: Real passwords, API keys, JWT signing keys, and HMAC secrets must never be committed to source code or default configuration files.
2. **Safe Local Defaults**: Local development defaults allow a service to bootstrap locally using synthetic keys without network dependencies.
3. **Strict Production Validation**: In production (`application-prod.yaml`), mandatory settings have no defaults; missing variables cause immediate startup failure (`FAIL_FAST`).
4. **Graceful Shutdown**: All services enable `server.shutdown: graceful` with a `timeout-per-shutdown-phase` (20s dev, 30s prod) to allow in-flight HTTP requests to drain.

---

## 2. Configuration Profiles & Hierarchies

Every microservice must provide three standard YAML profiles:

| Profile | File Location | Purpose & Behavior |
|:---|:---|:---|
| **Base / Default** | `src/main/resources/application.yaml` | Common defaults, application name, graceful shutdown, actuator probe enablement, and MDC logging pattern. |
| **Test** | `src/main/resources/application-test.yaml` | Random port (`server.port: 0`), in-memory databases, and fast ephemeral configs for unit/integration tests. |
| **Production** | `src/main/resources/application-prod.yaml` | Strict environment variable bindings (`${JWT_SECRET}`, `${SPRING_DATASOURCE_URL}`), `show-details: never` for health endpoints, and INFO level logging. |

---

## 3. Environment Variable Naming Conventions

All injected environment variables adhere to standard uppercase snake_case naming:

```bash
# Server Port
SERVER_PORT=8080

# Active Spring Profiles
SPRING_PROFILES_ACTIVE=prod

# Security Keys
JWT_SECRET=super-secure-production-jwt-key-minimum-32-bytes
INTERNAL_SERVICE_SECRET=super-secure-internal-hmac-shared-key-32-bytes

# Database Connectivity (if enabled)
SPRING_DATASOURCE_URL=jdbc:postgresql://db-host:5432/hyrrapp_domain_db
SPRING_DATASOURCE_USERNAME=db_app_user
SPRING_DATASOURCE_PASSWORD=db_app_secure_password
SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=20
SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE=5

# Redis Connectivity (if enabled)
SPRING_DATA_REDIS_HOST=redis-host
SPRING_DATA_REDIS_PORT=6379
SPRING_DATA_REDIS_PASSWORD=redis_auth_token

# Observability
LOGGING_LEVEL_ROOT=INFO
LOGGING_LEVEL_COM_HYRRAPP=INFO
MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE=health,info,prometheus,metrics
```

---

## 4. Secrets Sanitization & `.env.example` Template

Every service must maintain a sanitized `.env.example` in its root folder demonstrating variable names with fake, synthetic example values. The `.env` file containing actual local credentials must be explicitly listed in `.gitignore`.

