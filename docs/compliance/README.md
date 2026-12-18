# Compliance, Privacy & Hygiene Posture

> **Non-certification notice:** This section documents source-level security, privacy, and audit controls present in the repository. It does **not** claim SOC 2, ISO 27001, GDPR, HIPAA, or PCI-DSS certification.

## Source-Backed Controls

- **Secret & Business-Data Hygiene:** `scripts/audit/scan_secrets.py` (invoked in `.github/workflows/ci-cd.yml`) and `scripts/audit/scan_hardcoded_business_data.py`.
- **Log & Header Sanitization:** `CorrelationFilter`, `GatewayHeaderSanitizationFilter`, `SanitizedHeaderHttpServletRequestWrapper`.
- **Tamper-Evident & Tenant Auditing:** `TenantSecurityAuditLogger`, `WebhookRecoveryAudit`, and IAM audit logs (`docs/audits/module-61-iam-audit-integration-2026-12-05.md`).
- **SBOM Generation:** `cyclonedx-maven-plugin` (`2.9.1`, CycloneDX 1.6) configured in `pom.xml`.
- **Licensing Posture:** Open-source under **Apache License, Version 2.0** (`LICENSE`, `NOTICE`, `pom.xml`, `services/pom.xml`, `frontend/package.json`).

See [Privacy & Retention Controls](privacy-and-retention.md).
