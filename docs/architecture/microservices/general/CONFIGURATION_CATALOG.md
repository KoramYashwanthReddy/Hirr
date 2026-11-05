# HirrApp Configuration Catalog

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50 — Externalized Configuration & Secret Hygiene  
**Scope:** Monolithic Core & Target Microservices Reactor  

---

## 1. Catalog Overview

This catalog defines the standardized configuration groups across the HirrApp application and microservices ecosystem. It details property prefixes, owning services, data types, environment default behaviors, and validation rules. **No actual secret values or live credentials are documented in this catalog.**

---

## 2. Configuration Groups

### 2.1 Database & Persistence (`spring.datasource.*`, `spring.jpa.*`)

* **Owning Services:** HirrApp Monolith, `hyrrapp-billing-service`, `hyrrapp-notification-service`
* **Purpose:** Relational database connectivity, connection pooling, and schema validation.

| Property Name | Type | Base Default | Production Override | Validation Rule | Sensitive? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `spring.datasource.url` | String | `jdbc:postgresql://localhost:5432/hyrrapp` | `${SPRING_DATASOURCE_URL}` | Valid JDBC URL; in-memory H2 forbidden in prod | Category B |
| `spring.datasource.username` | String | `postgres` | `${SPRING_DATASOURCE_USERNAME}` | Non-blank in prod | Category B |
| `spring.datasource.password` | String | `${DB_PASSWORD:}` | `${SPRING_DATASOURCE_PASSWORD}` | Required in prod; cannot be template placeholder | **Category A (Secret)** |
| `spring.datasource.driver-class-name`| String | `org.postgresql.Driver` | `org.postgresql.Driver` | Valid Driver class on classpath | Category C |
| `spring.jpa.hibernate.ddl-auto` | String | `update` | `validate` | Must be `validate` or `none` in prod | Category C |
| `spring.sql.init.mode` | String | `never` | `never` | Schema generation scripts never auto-run in prod | Category C |
| `spring.datasource.hikari.maximum-pool-size` | Integer | `10` | `${HIKARI_MAX_POOL_SIZE:20}` | Positive integer; min 5 | Category C |
| `spring.datasource.hikari.connection-timeout` | Duration | `30000ms` | `${HIKARI_CONN_TIMEOUT_MS:30000}` | Max 60000ms | Category C |

---

### 2.2 Security & Authentication (`hyrrapp.jwt.*`, `hyrrapp.services.internal-service-key`)

* **Owning Services:** HirrApp Monolith (Auth & IAM), `hyrrapp-gateway`, All Microservices
* **Purpose:** Public JWT user session validation and inter-service internal HMAC/token authentication.

| Property Name | Type | Base Default | Production Override | Validation Rule | Sensitive? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.jwt.secret` | String | None | `${JWT_SECRET}` | Mandatory in prod; length >= 32 bytes (256 bits); no template defaults | **Category A (Secret)** |
| `hyrrapp.jwt.expiration-ms` | Long | `86400000` (24h) | `${JWT_EXPIRATION_MS:86400000}` | Positive long; recommended <= 24h | Category C |
| `hyrrapp.jwt.refresh-token-expiration-ms` | Long | `604800000` (7d) | `${JWT_REFRESH_EXPIRATION_MS:604800000}` | Positive long; recommended <= 7d | Category C |
| `hyrrapp.services.internal-service-key` | String | None | `${HYRRAPP_INTERNAL_SERVICE_KEY}` | Mandatory in prod; length >= 32 bytes; no template defaults | **Category A (Secret)** |
| `hyrrapp.gateway.block-direct-internal-access` | Boolean | `true` | `true` | Must remain `true` to block external calls to `/internal/**` | Category B |

---

### 2.3 Redis & Distributed Caching (`app.redis.*`, `spring.data.redis.*`)

* **Owning Services:** HirrApp Monolith, `hyrrapp-gateway` (rate-limiting cache)
* **Purpose:** Second-level caching, rate-limiting counters, and session state.

| Property Name | Type | Base Default | Production Override | Validation Rule | Sensitive? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `app.redis.enabled` | Boolean | `false` (dev) | `${REDIS_ENABLED:true}` | If true in prod, host must be defined | Category C |
| `app.redis.host` | String | `localhost` | `${REDIS_HOST}` | Non-blank when enabled | Category B |
| `app.redis.port` | Integer | `6379` | `${REDIS_PORT:6379}` | 1–65535 | Category C |
| `app.redis.password` | String | Empty | `${REDIS_PASSWORD:}` | Masked in logs; Category A if auth enabled | **Category A (Secret)** |
| `app.redis.database` | Integer | `0` | `${REDIS_DATABASE:0}` | Non-negative integer | Category C |

---

### 2.4 Inter-Service Routing & Endpoints (`hyrrapp.services.endpoints.*`)

* **Owning Services:** `hyrrapp-gateway`, All Microservices
* **Purpose:** Service discovery and upstream routing URLs for service-to-service communication.

| Property Name | Type | Base Default | Production Override | Validation Rule | Sensitive? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.services.endpoints.core.baseUrl` | String | `http://localhost:8081` | `${CORE_SERVICE_URL}` | Valid URI starting with http:// or https:// | Category B |
| `hyrrapp.services.endpoints.notification.baseUrl` | String | `http://localhost:8082` | `${NOTIFICATION_SERVICE_URL}` | Valid URI starting with http:// or https:// | Category B |
| `hyrrapp.services.endpoints.billing.baseUrl` | String | `http://localhost:8083` | `${BILLING_SERVICE_URL}` | Valid URI starting with http:// or https:// | Category B |
| `hyrrapp.services.default-connect-timeout-ms` | Integer | `3000` | `${DEFAULT_CONNECT_TIMEOUT_MS:3000}` | 500ms – 10000ms | Category C |
| `hyrrapp.services.default-read-timeout-ms` | Integer | `5000` | `${DEFAULT_READ_TIMEOUT_MS:5000}` | 1000ms – 30000ms | Category C |

---

### 2.5 External Integrations & Webhooks (`hyrrapp.calendar.*`, `hyrrapp.mail.*`, `hyrrapp.webhook.*`)

* **Owning Services:** HirrApp Monolith, `hyrrapp-notification-service`, `hyrrapp-billing-service`
* **Purpose:** Google/Microsoft calendar sync, SMTP notifications, Stripe/Razorpay webhooks.

| Property Name | Type | Base Default | Production Override | Validation Rule | Sensitive? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `spring.mail.host` | String | `smtp.gmail.com` | `${SPRING_MAIL_HOST}` | Valid hostname | Category C |
| `spring.mail.port` | Integer | `587` | `${SPRING_MAIL_PORT:587}` | 1–65535 | Category C |
| `spring.mail.username` | String | Empty | `${SPRING_MAIL_USERNAME}` | Valid email format | Category B |
| `spring.mail.password` | String | Empty | `${SPRING_MAIL_PASSWORD}` | Required when mail enabled in prod | **Category A (Secret)** |
| `hyrrapp.calendar.google.client-id` | String | Empty | `${GOOGLE_CLIENT_ID}` | Required if Google calendar enabled | Category B |
| `hyrrapp.calendar.google.client-secret` | String | Empty | `${GOOGLE_CLIENT_SECRET}` | Required if Google calendar enabled | **Category A (Secret)** |
| `hyrrapp.calendar.microsoft.client-secret` | String | Empty | `${MICROSOFT_CLIENT_SECRET}` | Required if MS calendar enabled | **Category A (Secret)** |
| `hyrrapp.webhook.allow-http` | Boolean | `false` | `false` | Must be `false` in production (HTTPS only) | Category B |
| `hyrrapp.webhook.delivery.max-attempts` | Integer | `3` | `3` | Positive integer >= 1 | Category C |

---

### 2.6 File Storage & Object Stores (`hyrrapp.storage.*`)

* **Owning Services:** HirrApp Monolith
* **Purpose:** Local filesystem or mounted object storage directories for resumes, company branding, and invoices.

| Property Name | Type | Base Default | Production Override | Validation Rule | Sensitive? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.storage.documents` | String | `data/documents` | `${HYRRAPP_STORAGE_DOCUMENTS:/app/data/documents}` | Writable directory path | Category C |
| `hyrrapp.storage.branding` | String | `data/company-branding` | `${HYRRAPP_STORAGE_BRANDING:/app/data/company-branding}` | Writable directory path | Category C |
| `hyrrapp.storage.invoices` | String | `data/invoices` | `${HYRRAPP_STORAGE_INVOICES:/app/data/invoices}` | Writable directory path | Category C |
