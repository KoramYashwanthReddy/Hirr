# Service Database Configuration Catalog

## Service-Specific Datasource Conventions, Environment Variables & Connection Pool Bounds

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  
**Status:** Baseline Final  

---

### 1. Extracted Microservice Datasources

#### 1.1 Notification Service (`hyrrapp-notification-service`)
- **Primary Datasource URL:** `${HIRR_NOTIFICATION_DB_URL}` (Fallback: `${SPRING_DATASOURCE_URL}` -> `jdbc:h2:mem:notification_db`)
- **Primary Username:** `${HIRR_NOTIFICATION_DB_USERNAME}` (Fallback: `${SPRING_DATASOURCE_USERNAME}` -> `sa`)
- **Primary Password:** `${HIRR_NOTIFICATION_DB_PASSWORD}` (Fallback: `${SPRING_DATASOURCE_PASSWORD}`)
- **Hikari Max Pool Size:** `${HIRR_NOTIFICATION_HIKARI_MAX_POOL_SIZE:10}`
- **Hikari Min Idle:** `${HIRR_NOTIFICATION_HIKARI_MIN_IDLE:2}`
- **Connection Timeout:** `${HIRR_NOTIFICATION_HIKARI_CONN_TIMEOUT_MS:30000}` (30s)
- **Idle Timeout:** `${HIRR_NOTIFICATION_HIKARI_IDLE_TIMEOUT_MS:300000}` (5m)
- **Max Lifetime:** `${HIRR_NOTIFICATION_HIKARI_MAX_LIFETIME_MS:1800000}` (30m)
- **Schema Initialization:** `${HIRR_NOTIFICATION_SQL_INIT_MODE:always}` executing `classpath:schema.sql`

#### 1.2 Billing Service (`hyrrapp-billing-service`)
- **Primary Datasource URL:** `${HIRR_BILLING_DB_URL}` (Fallback: `${SPRING_DATASOURCE_URL}` -> `jdbc:h2:mem:billing_db`)
- **Primary Username:** `${HIRR_BILLING_DB_USERNAME}` (Fallback: `${SPRING_DATASOURCE_USERNAME}` -> `sa`)
- **Primary Password:** `${HIRR_BILLING_DB_PASSWORD}` (Fallback: `${SPRING_DATASOURCE_PASSWORD}`)
- **Hikari Max Pool Size:** `${HIRR_BILLING_HIKARI_MAX_POOL_SIZE:10}`
- **Hikari Min Idle:** `${HIRR_BILLING_HIKARI_MIN_IDLE:2}`
- **Connection Timeout:** `${HIRR_BILLING_HIKARI_CONN_TIMEOUT_MS:30000}` (30s)
- **Idle Timeout:** `${HIRR_BILLING_HIKARI_IDLE_TIMEOUT_MS:300000}` (5m)
- **Max Lifetime:** `${HIRR_BILLING_HIKARI_MAX_LIFETIME_MS:1800000}` (30m)
- **Schema Initialization:** `${HIRR_BILLING_SQL_INIT_MODE:always}` executing `classpath:schema.sql`

### 2. Core Backend / Monolith Datasource (`hyrrapp-core-backend`)

- **Datasource URL:** `${SPRING_DATASOURCE_URL:${DB_URL:jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:HyrrApp}}}`
- **Hikari Max Pool Size:** `${HIKARI_MAX_POOL_SIZE:20}`
- **Hikari Min Idle:** `${HIKARI_MIN_IDLE:5}`
- **DDL Auto:** `${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}`
- **Schema Initialization:** `classpath:schema.sql` (statement separator `^^^`)
