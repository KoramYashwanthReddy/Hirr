# HirrApp Notification & Email Microservices — Configuration Validation Matrix

**Document Reference:** `docs/architecture/notification-configuration-validation-matrix.md`  
**Module:** Module 07 — Centralized Configuration, Secrets Management & Environment Validation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Platform Architects, QA Engineers, Security Auditors  

---

## 1. Overview

This matrix details the automated validation rules, evaluated environments, expected outcomes, and test evidence for every configuration category across `hyrrapp-notification-service` and `hyrrapp-gateway`.

---

## 2. Configuration Validation Matrix

| Configuration Property | Validation Rule | Environment | Expected Result on Failure | Test Evidence Suite | Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp.services.internal-service-key` | Must not be empty, placeholder, and must be >= 32 chars | `prod` / `PRODUCTION` | Fails fast with `IllegalStateException` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.jwt.secret` | Must not be placeholder and must be >= 32 bytes (256 bits) | `prod` / `PRODUCTION` | Fails fast with `IllegalStateException` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `spring.datasource.url` | Unparameterized in `prod`; must point to PostgreSQL port 5432 | `prod` | Spring context bootstrap fails fast | `Module07ExternalizedConfigurationAndSecretHygieneTest` | **PASS** |
| `hyrrapp.email.require-tls` | Must be `true` in `PRODUCTION` mode | `PRODUCTION` | Fails closed with `TLS_CONFIGURATION_UNSAFE` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.email.verify-server-certificate` | Must be `true` in `PRODUCTION` mode | `PRODUCTION` | Fails closed with `TLS_CONFIGURATION_UNSAFE` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.email.enabled` | When `false`, delivery must be simulated | `test` / `dev` | Returns `SIMULATED_SANDBOX` / `LOCAL_SANDBOX_CAPTURE` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.email.from` | Must contain `@` and valid format if email enabled | All (when enabled) | Fails fast with `IllegalStateException` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.notification.retention.completed-notification-retention-days` | Must be > 0 | All | Fails fast with `IllegalStateException` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.notification.retention.cleanup-batch-size` | Must be between 1 and 10,000 | All | Fails fast with `IllegalStateException` | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `hyrrapp.notification.sse.ticket-validity-seconds` | Must be > 0 | All | Evaluated during ticket generation | `Module25RealtimeNotificationSseAndBrowserPushTest` | **PASS** |
| `SECRET_REDACTION_PATTERN` | Masks passwords, API keys, and Bearer tokens | All | Redacted as `[REDACTED]` in logs | `Module07NotificationConfigurationAndSecretsValidationTest` | **PASS** |
| `Committed YAML Hygiene` | No hardcoded production passwords or tokens in YAMLs | Source Control | Fails static scanner | `ExternalizedConfigurationAndSecretHygieneTest` | **PASS** |

---

## 3. Environment Coverage Summary

- **Local Development (`dev`):** Uses safe defaults, in-memory H2 database, simulated email capture.
- **Automated Testing (`test`):** Strictly isolated from production infrastructure, zero real external calls, fast startup.
- **Production (`prod`):** Strict fail-closed verification, no default secrets, mandatory TLS 1.3 with certificate verification, PostgreSQL on port 5432.

