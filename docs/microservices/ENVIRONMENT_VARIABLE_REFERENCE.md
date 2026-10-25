# HirrApp Environment Variable Reference

**Project:** HirrApp Enterprise Microservices Migration  
**Module:** 07 of 50 — Externalized Configuration & Secret Hygiene  
**Scope:** Runtime Container & Deployment Environment Variable Specification  

---

## 1. Overview

This document provides a complete operational reference of all environment variables supported across the HirrApp ecosystem. It details whether variables are **Mandatory** or **Optional** in production, safe placeholder examples for `.env.example` and CI/CD pipelines, and which services consume them.

---

## 2. Environment Variable Matrix

| Environment Variable | Target Service(s) | Required in Prod? | Classification | Purpose & Behavior | Safe Example / Placeholder |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `APP_ENV` | All Services | Optional | Category C | Application environment identifier (`local`, `dev`, `staging`, `prod`) | `prod` |
| `SPRING_PROFILES_ACTIVE` | All Services | **Required** | Category C | Active Spring profiles (`prod`, `dev`, `test`, `staging`) | `prod` |
| `SERVER_PORT` | Monolith / Gateway | Optional | Category C | HTTP listening port (defaults: 8080 gateway, 8081 core) | `8080` |
| `GATEWAY_PORT` | `hyrrapp-gateway` | Optional | Category C | Gateway listening port | `8080` |
| `NOTIFICATION_SERVICE_PORT` | `hyrrapp-notification` | Optional | Category C | Notification service HTTP port | `8082` |
| `BILLING_SERVICE_PORT` | `hyrrapp-billing` | Optional | Category C | Billing service HTTP port | `8083` |
| `SPRING_DATASOURCE_URL` | Monolith, Billing, Notification | **Required** | Category B | Full JDBC connection string to PostgreSQL | `jdbc:postgresql://postgres.internal:5432/hyrrapp` |
| `SPRING_DATASOURCE_USERNAME` | Monolith, Billing, Notification | **Required** | Category B | PostgreSQL database username | `hyrrapp_app_user` |
| `SPRING_DATASOURCE_PASSWORD` | Monolith, Billing, Notification | **Required** | **Category A (Secret)** | PostgreSQL database password | `your_database_password_here` |
| `DB_NAME` | Compose / Scripts | Optional | Category C | Database name used by Docker compose | `hyrrapp` |
| `DB_USERNAME` | Compose / Scripts | Optional | Category C | Database user used by Docker compose | `postgres` |
| `DB_PASSWORD` | Compose / Scripts | **Required** | **Category A (Secret)** | Master password for database container | `your_database_password_here` |
| `JWT_SECRET` | Monolith (IAM) | **Required** | **Category A (Secret)** | 256-bit (32-byte) hex or base64 secret for JWT HMAC-SHA256 signing | `your_jwt_secret_min_64_hex_chars_here` |
| `HYRRAPP_INTERNAL_SERVICE_KEY`| Monolith, All Microservices | **Required** | **Category A (Secret)** | High-entropy shared symmetric secret for inter-service HMAC signatures | `your_internal_service_key_here` |
| `INTERNAL_SERVICE_KEY` | Microservices | **Required** | **Category A (Secret)** | Alias for `HYRRAPP_INTERNAL_SERVICE_KEY` in microservice containers | `your_internal_service_key_here` |
| `JWT_EXPIRATION_MS` | Monolith | Optional | Category C | JWT token time-to-live in milliseconds (default: 86400000) | `86400000` |
| `JWT_REFRESH_EXPIRATION_MS` | Monolith | Optional | Category C | Refresh token time-to-live in milliseconds (default: 604800000) | `604800000` |
| `REDIS_ENABLED` | Monolith, Gateway | Optional | Category C | Enable Redis caching (`true` in prod, `false` in local) | `true` |
| `REDIS_HOST` | Monolith, Gateway | Conditional | Category B | Redis server hostname (required if `REDIS_ENABLED=true`) | `redis.internal` |
| `REDIS_PORT` | Monolith, Gateway | Optional | Category C | Redis server port (default: 6379) | `6379` |
| `REDIS_PASSWORD` | Monolith, Gateway | Conditional | **Category A (Secret)** | Redis authentication password | `your_redis_password_here` |
| `REDIS_DATABASE` | Monolith | Optional | Category C | Redis database index (default: 0) | `0` |
| `CORE_SERVICE_URL` | `hyrrapp-gateway` | **Required** in microservices | Category B | Upstream base URL for core monolith API | `http://core-service.internal:8081` |
| `NOTIFICATION_SERVICE_URL` | `hyrrapp-gateway` | **Required** in microservices | Category B | Upstream base URL for notification service | `http://notification-service.internal:8082` |
| `BILLING_SERVICE_URL` | `hyrrapp-gateway` | **Required** in microservices | Category B | Upstream base URL for billing service | `http://billing-service.internal:8083` |
| `SPRING_MAIL_HOST` | Monolith, Notification | Optional | Category C | SMTP server host (default: `smtp.gmail.com`) | `smtp.gmail.com` |
| `SPRING_MAIL_PORT` | Monolith, Notification | Optional | Category C | SMTP server port (default: 587) | `587` |
| `SPRING_MAIL_USERNAME` | Monolith, Notification | Conditional | Category B | SMTP authentication username / sender | `your_email_address@gmail.com` |
| `SPRING_MAIL_PASSWORD` | Monolith, Notification | Conditional | **Category A (Secret)** | SMTP application password / token | `your_gmail_app_password_here` |
| `GOOGLE_CLIENT_ID` | Monolith | Conditional | Category B | OAuth 2.0 Client ID for Google Integration | `your_google_client_id_here` |
| `GOOGLE_CLIENT_SECRET` | Monolith | Conditional | **Category A (Secret)** | OAuth 2.0 Client Secret for Google Integration | `your_google_client_secret_here` |
| `MICROSOFT_CLIENT_ID` | Monolith | Conditional | Category B | OAuth 2.0 Client ID for Microsoft Integration | `your_microsoft_client_id_here` |
| `MICROSOFT_CLIENT_SECRET` | Monolith | Conditional | **Category A (Secret)** | OAuth 2.0 Client Secret for Microsoft Integration | `your_microsoft_client_secret_here` |
| `CORS_ALLOWED_ORIGINS` | Monolith, Gateway | Optional | Category C | Comma-separated CORS allowed origin URLs | `https://app.hyrr.com,https://admin.hyrr.com` |
| `HYRRAPP_STORAGE_DOCUMENTS` | Monolith | Optional | Category C | Local filesystem storage path for uploaded documents | `/app/data/documents` |
| `HYRRAPP_STORAGE_BRANDING` | Monolith | Optional | Category C | Local filesystem storage path for company logos | `/app/data/company-branding` |
| `HYRRAPP_STORAGE_INVOICES` | Monolith | Optional | Category C | Local filesystem storage path for generated PDFs | `/app/data/invoices` |

---

## 3. Developer Guidance: Setting Local Environment

For local development:
```powershell
# Copy the template to untracked local .env
Copy-Item .env.example .env

# Edit .env with your local credentials
notepad .env
```

`git status` will confirm that `.env` remains untracked due to established `.gitignore` rules.
