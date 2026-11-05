# HirrApp Notification & Email Microservices — Environment Variable Catalog

**Document Reference:** `docs/architecture/notification-environment-variable-catalog.md`  
**Module:** Module 07 — Centralized Configuration, Secrets Management & Environment Validation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Platform Architects, DevOps Engineers, SREs  

---

## 1. Overview

This catalog provides an exhaustive inventory of all environment variables and configuration properties supported by `hyrrapp-notification-service` and `hyrrapp-gateway`.

---

## 2. Environment Variable Inventory

| Environment Variable | Owning Service | Property Path | Required in Prod? | Safe Default (Dev/Test) | Secret Class | Validation Behavior |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `NOTIFICATION_SERVICE_PORT` | `hyrrapp-notification-service` | `server.port` | Optional | `8082` | Public | Valid TCP port (1024–65535). |
| `GATEWAY_PORT` | `hyrrapp-gateway` | `server.port` | Optional | `8080` | Public | Valid TCP port (1024–65535). |
| `SPRING_DATASOURCE_URL` | `hyrrapp-notification-service` | `spring.datasource.url` | **Mandatory** | In-memory H2 DB | Non-Secret URL | Must be valid JDBC URL on port 5432. |
| `SPRING_DATASOURCE_USERNAME`| `hyrrapp-notification-service` | `spring.datasource.username`| **Mandatory** | `sa` | Credential | Non-blank string. |
| `SPRING_DATASOURCE_PASSWORD`| `hyrrapp-notification-service` | `spring.datasource.password`| **Mandatory** | (empty string) | **Critical Secret**| Non-blank; validated on connection pool creation. |
| `HIKARI_MAX_POOL_SIZE` | `hyrrapp-notification-service` | `spring.datasource.hikari.maximum-pool-size` | Optional | `10` | Resource Limit | Positive integer (1–100). |
| `HIKARI_CONN_TIMEOUT_MS` | `hyrrapp-notification-service` | `spring.datasource.hikari.connection-timeout` | Optional | `30000` | Timeout | Positive integer in milliseconds. |
| `INTERNAL_SERVICE_KEY` | All Services | `hyrrapp.services.internal-service-key` | **Mandatory** | `internal-service-secret-key-min-32-chars-long` | **Critical Secret**| Min 32 chars; checked by `NotificationConfigurationValidator`. |
| `JWT_SECRET` | All Services | `hyrrapp.jwt.secret` | **Mandatory** | `hyrrapp-super-secret-jwt-signing-key-32-bytes-minimum!` | **Critical Secret**| Min 256 bits (32 bytes); checked on bootstrap. |
| `JWT_ISSUER` | All Services | `hyrrapp.jwt.issuer` | Optional | `hyrrapp-identity-service` | Metadata | Non-blank string. |
| `HIRR_EMAIL_ENABLED` | `hyrrapp-notification-service` | `hyrrapp.email.enabled` | Optional | `false` | Feature Flag | Boolean (`true` / `false`). |
| `HIRR_EMAIL_FROM` | `hyrrapp-notification-service` | `hyrrapp.email.from` | Optional (Mandatory if enabled) | `no-reply@hyrrapp.com` | Metadata | Valid email containing `@`. |
| `HIRR_EMAIL_FROM_NAME` | `hyrrapp-notification-service` | `hyrrapp.email.from-name`| Optional | `HirrApp Enterprise Workspace` | Metadata | Non-blank string. |
| `SPRING_MAIL_HOST` | `hyrrapp-notification-service` | `spring.mail.host` | Conditional (if email enabled) | `localhost` | Network Host | Valid hostname or IP. |
| `SPRING_MAIL_PORT` | `hyrrapp-notification-service` | `spring.mail.port` | Conditional (if email enabled) | `587` | Port | 587 (STARTTLS) or 465 (SSL). |
| `SPRING_MAIL_USERNAME` | `hyrrapp-notification-service` | `spring.mail.username` | Conditional (if email enabled) | `smtp-user` | Credential | Provider username. |
| `SPRING_MAIL_PASSWORD` | `hyrrapp-notification-service` | `spring.mail.password` | Conditional (if email enabled) | (none) | **Critical Secret**| Non-blank when SMTP auth is enabled. |
| `HIRR_NOTIFICATION_SSE_TICKET_TTL` | `hyrrapp-notification-service` | `hyrrapp.notification.sse.ticket-validity-seconds` | Optional | `30` | Operational | Positive integer (seconds). |
| `HIRR_NOTIFICATION_RETENTION_COMPLETED_DAYS`| `hyrrapp-notification-service` | `hyrrapp.notification.retention.completed-notification-retention-days` | Optional | `90` | Governance | Positive integer > 0. |
| `HIRR_NOTIFICATION_RETENTION_FAILED_DAYS`| `hyrrapp-notification-service` | `hyrrapp.notification.retention.failed-and-expired-retention-days` | Optional | `30` | Governance | Positive integer > 0. |
| `HIRR_NOTIFICATION_RETENTION_BATCH_SIZE`| `hyrrapp-notification-service` | `hyrrapp.notification.retention.cleanup-batch-size` | Optional | `100` | Operational | Positive integer (1–10000). |
| `NOTIFICATION_SERVICE_URL` | `hyrrapp-gateway` | `hyrrapp.services.endpoints.notification.baseUrl` | Optional | `http://localhost:8082` | Endpoint URL | Valid HTTP/HTTPS URL. |
| `CORE_SERVICE_URL` | `hyrrapp-gateway` | `hyrrapp.services.endpoints.core.baseUrl` | Optional | `http://localhost:8081` | Endpoint URL | Valid HTTP/HTTPS URL. |

---

## 3. Secret Classification Legend

1. **Public:** Information with no sensitivity (port numbers, route prefixes, public health endpoints).
2. **Metadata:** Descriptive names, issuers, from addresses (non-confidential but integrity-sensitive).
3. **Resource Limit / Timeout:** Operational numbers governing pools, retries, and buffer sizes.
4. **Credential:** Usernames, client IDs, public keys.
5. **Critical Secret:** Passwords, private keys, HMAC secret keys, webhook signing secrets. Real values **must never** appear in committed code, Dockerfiles, or log files.

