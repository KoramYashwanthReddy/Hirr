# Module 40 — Governance, Super Admin, Audit Logs & Feature Flags Architecture

## Executive Architectural Summary
Module 40 establishes the enterprise governance plane for HirrApp, delivering centralized platform management, tamper-evident cryptographic audit logging, deterministic feature flag evaluation, and operational monitoring. The capability is extracted into an independent microservice: `hyrrapp-governance-service` (Port 8092).

---

## 1. Domain Boundaries & Subsystems

```
                                  [API Gateway (Port 8080)]
                                             │
                       ┌─────────────────────┴─────────────────────┐
                       │                                           │
         /api/v1/audit/**, /api/v1/admin/**           /api/v1/features/evaluate/**
                       │                                           │
                       ▼                                           ▼
          ┌─────────────────────────────────────────────────────────────┐
          │          hyrrapp-governance-service (Port 8092)             │
          │                                                             │
          │  ┌────────────────────┐   ┌──────────────────────────────┐  │
          │  │ Audit Integrity    │   │ Feature Flag Engine          │  │
          │  │ & Chaining Engine  │   │ - Deterministic Hash Modulo  │  │
          │  │ - HMAC-SHA256      │   │ - Percentage Rollout (0-100) │  │
          │  │ - Genesis Anchored │   │ - Targeting Scopes & States  │  │
          │  └─────────┬──────────┘   └──────────────┬───────────────┘  │
          │            │                             │                  │
          │  ┌─────────┴──────────┐   ┌──────────────┴───────────────┐  │
          │  │ Platform Governance│   │ System Health Diagnostics    │  │
          │  │ - Settings & Maint.│   │ - Memory & Uptime Telemetry  │  │
          │  │ - SuperAdmin Scope │   │ - Operational Status         │  │
          │  └─────────┬──────────┘   └──────────────┬───────────────┘  │
          └────────────┼─────────────────────────────┼──────────────────┘
                       │                             │
                       ▼                             ▼
          ┌─────────────────────────────────────────────────────────────┐
          │             Isolated Database Schema (Port 8092)            │
          │  governance_audit_logs, governance_feature_flags,           │
          │  governance_platform_settings, governance_inbox_events      │
          └─────────────────────────────────────────────────────────────┘
```

---

## 2. Core Architectural Components

### 2.1 Cryptographic Audit Engine (`AuditIntegrityService`)
- **HMAC-SHA256 Hash Chaining:** Every audit log $L_n$ is cryptographically bound to the previous log's hash $H_{n-1}$:
  $$H_n = \text{HMAC-SHA256}(K, H_{n-1} \mid \text{eventRef} \mid \text{timestamp} \mid \text{actor} \mid \text{action} \mid \text{outcome} \mid \text{severity})$$
- **Genesis Block Anchoring:** The initial log in an empty database anchors to `"GENESIS_BLOCK"`.
- **Tamper Detection:** The verify endpoint checks the unbroken chain from genesis to head. Any altered field triggers immediate identification of corrupted event references.
- **Data Protection:** Automatic redaction of sensitive credentials (`password`, `secret`, `token`, `apiKey`, `cardNumber`) prior to persistence.
- **CSV Formula Injection Prevention:** Strips or prefixes cells beginning with `=`, `+`, `-`, `@`, `\t`, `\r` with `'` to safeguard spreadsheet operators.

### 2.2 Deterministic Feature Flag Engine (`FeatureFlagService`)
- **Deterministic Hashing:** User targeting is evaluated using:
  $$\text{bucket} = \left| \text{hash}(\text{userId} + ":" + \text{flagKey}) \right| \pmod{100}$$
  If $\text{bucket} < \text{rolloutPercentage}$, the flag evaluates to enabled. A user will never experience flapping or non-deterministic behavior.
- **Lifecycle States:** `DISABLED`, `PILOT`, `ACTIVE`, `ARCHIVED`.
- **Targeting Scopes:** Configurable per flag (`All Tenants`, `Specific Tenant`, `Beta Testers`).

### 2.3 Platform Settings & Operational Health
- **Maintenance Mode:** Super administrators can place the entire platform or specific features into maintenance with a custom message.
- **Session & Security Controls:** Global settings for session timeout, max login attempts, and mandatory admin MFA.
- **Diagnostic Telemetry:** Live memory metrics (total, free, max, used) and uptime statistics.

---

## 3. Storage Architecture & Anti-Coupling Invariants
- **No Shared Entities:** All models reside strictly in `com.hyrrapp.governance.model`.
- **No Cross-Service Joins:** Zero JPA relationships (`@ManyToOne`, `@OneToMany`) to external microservices.
- **Zero Port 5432 Access:** Absolute ban on touching or connecting to PostgreSQL port 5432. Dedicated schema files and H2 in PostgreSQL mode are used for testing.
