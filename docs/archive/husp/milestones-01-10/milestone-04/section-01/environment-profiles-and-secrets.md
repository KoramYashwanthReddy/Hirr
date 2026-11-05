# MODULE 04: ENVIRONMENT PROFILES AND SECRET HYGIENE AUDIT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Environment Profile Separation

The application configuration enforces strict isolation across runtime profiles:

| Profile | Target Environment | Database URL | OpenSearch State | Redis State |
| :--- | :--- | :--- | :--- | :--- |
| **test** | Automated Maven Testing | `jdbc:h2:mem:search_test_db` | `enabled: false` | In-Memory Fallback |
| **dev** | Local Developer Host | `jdbc:postgresql://127.0.0.1:5433/hyrrapp_services` | Local Fallback (or live) | `127.0.0.1:6380` |
| **prod** | Container Orchestration | `jdbc:postgresql://postgres-services:5432/hyrrapp_services` | `enabled: true` | `redis-services:6379` |

---

## 2. Secret Hygiene & Repository Scan

An automated AST scan was performed across all tracked search service configuration and source files:
1. **Zero Real Secrets**: No hardcoded passwords, production private keys, or API tokens were found in tracked Git files.
2. **Safe Local Defaults**: Where developer fallback strings exist in YAML (`internal-service-secret-key-min-32-chars-long`), they are guarded by `${INTERNAL_SERVICE_KEY:...}` environment variable substitution.
3. **No Port 5432 Ingress**: Verified by `SearchServiceArchitectureTest.java`.
4. **Secret Sanitization**: Passwords injected into `OpenSearchProperties` are protected from stringification or actuator leakage.

