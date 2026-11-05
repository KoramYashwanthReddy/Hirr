# Module 07: Configuration Versioning, Deployment & Safe Rollback

## 1. Executive Summary

This document specifies the change-control procedures, versioning conventions, automated pre-flight validation gates, and safe rollback protocols for configuration changes across the **HirrApp recruitment platform**.

Configuration updates—such as modifying downstream timeouts, adjusting edge rate limits, updating CORS allowed origins, or rotating cryptographic signing keys—carry operational risks comparable to code deployments. Module 07 establishes an auditable, reproducible configuration lifecycle that prevents runtime regressions and enables atomic rollback to the **Previous Known-Good Configuration (PKGC)**.

---

## 2. Configuration Versioning & Change Control

### 2.1 Git-Backed Version Control for Non-Sensitive Config
All non-sensitive application settings, baseline profiles, and Kubernetes manifests (`deploy/k8s/02-configmap.yaml`) are version-controlled in Git:
- **Branching Policy**: Configuration changes must follow the standard Git branch-and-PR review process. Direct commits to `main` are prohibited.
- **Semantic Tagging**: Production deployments tag both application code and configuration state simultaneously (e.g. `v1.4.2`).
- **Auditability**: Git commit history provides an immutable audit log detailing *who* proposed the configuration change, *what* lines were modified, *why* the change was required, and *who* approved it.

### 2.2 KMS / Secret Versioning for Sensitive Credentials
For sensitive credentials (managed in Vault, AWS Secrets Manager, or GCP Secret Manager):
- Each secret entry carries an explicit monotonic version identifier (e.g. `JWT_SECRET:v3`, `DB_PASSWORD:v5`).
- Previous versions of secrets are preserved in a disabled/standby state during rotation windows to facilitate emergency rollback if new credentials encounter issues.

---

## 3. Pre-Flight Validation Gates (Pre-Deployment)

Before any configuration change is applied to staging or production environments, automated pipeline gates execute:

```
[ Developer / Ops PR ]
         │
         ▼
[ CI/CD Pipeline Gate 1: Syntax & Lint Validation ]
   ├── YAML schema validation (no syntax errors, indentation faults)
   └── Cyclic dependency check
         │
         ▼
[ CI/CD Pipeline Gate 2: Secret Hygiene Scanner ]
   ├── Module07ExternalizedConfigurationAndSecretHygieneTest
   ├── Git secret scan (detects cleartext passwords, unparameterized secrets)
   └── .gitignore rule verification
         │
         ▼
[ CI/CD Pipeline Gate 3: Invariant & Startup Simulation ]
   ├── ConfigurationBaselineAndValidationTest
   ├── Production fail-closed assertions (rejects placeholders, validates min key length)
   └── Safe default evaluations
         │
         ▼
[ Approval & Staged Rollout ]
```

---

## 4. Safe Rollback Procedure

When a configuration update causes operational degradation (e.g., increased error rates, downstream timeouts, connection starvation):

### 4.1 Rollback Decision Matrix

| Incident Type | Root Cause Category | Safe Rollback Action | Escalation Required? |
| :--- | :--- | :--- | :---: |
| **Increased 504 Timeouts** | Gateway timeout property set too low | **Revert ConfigMap**: Reapply previous `02-configmap.yaml` revision | No (Automated) |
| **Increased 429 Rate Limits**| Gateway RPM tier too restrictive | **Revert ConfigMap**: Reapply previous rate limit parameters | No (Automated) |
| **Database Connection Exhaustion**| Pool maximum set too low | **Revert ConfigMap**: Reapply previous HikariCP pool configuration | No (Automated) |
| **Authentication Failures (401)** | Expired or incorrect JWT key | **Rollback to Secondary Key**: Revert to `JWT_SECRET_SECONDARY` | Yes (Security Audit) |
| **Credential Compromise** | Secret leaked externally | **DO NOT ROLLBACK TO LEAKED KEY**: Execute emergency forward rotation | **CRITICAL ESCALATION** |

### 4.2 Step-by-Step Rollback Execution

#### Scenario: Kubernetes ConfigMap Rollback
1. **Identify Previous Revision**:
   ```bash
   kubectl rollout history deployment/hirrapp-backend -n hirrapp
   ```
2. **Execute Atomic Rollback**:
   ```bash
   kubectl rollout undo deployment/hirrapp-backend --to-revision=<PREVIOUS_REVISION> -n hirrapp
   ```
3. **Verify Rolling Replacement**:
   Kubernetes creates new pods with the previous ConfigMap revision, performing rolling pod replacement. In-flight requests drain gracefully via `server.shutdown: graceful`.
4. **Post-Rollback Health Verification**:
   Query the readiness probe:
   ```bash
   curl -f http://hirrapp-backend:8080/actuator/health/readiness
   ```
   Confirm status is `UP` and database connectivity is restored.

---

## 5. Security-Critical Rollback Restrictions

Special restrictions apply when rolling back configuration involving security credentials:

> [!CAUTION] Never Rollback to a Revoked or Compromised Credential
> If a configuration change was initiated due to a security incident or credential compromise (e.g. leaked signing key or database password), **rolling back to the previous configuration is strictly prohibited**, as it would reactivate the compromised secret. Under incident response protocols, only **forward rotation to a newly generated secure secret** is permitted.

---

## 6. Post-Rollback Audit & Verification

Following any configuration rollback:
1. **Automated Health Check**: Verify `/actuator/health/liveness` and `/actuator/health/readiness` return `HTTP 200 UP`.
2. **Metrics Inspection**: Observe error rates, p95 latencies, and active connection counts in Prometheus / Grafana dashboards for at least 15 minutes.
3. **Incident Documentation**: Record root cause of failure, diff between faulty and restored configuration, and lessons learned.

