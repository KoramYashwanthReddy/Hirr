# HirrApp Enterprise Engineering Documentation

This is the authoritative engineering documentation root for **HirrApp** (`com.hyrrapp`), reconciled against the checked-out codebase on **2026-12-19**. Findings distinguish static source inspection from executed verification and never infer runtime behavior from filenames or roadmaps.

> **Current repository inventory (2026-12-19):** 47 `com.hyrrapp.modules` packages (`10,762` main `.java` files, `883` `*Entity.java`, `699` `*Controller.java`, `1,170` `*Repository.java`, `1,385` test `.java` files), `shared/mfa`, `15` `services/` reactor modules, `67` Flyway SQL migrations (`db/migration/`), `385` manual SQL scripts (`db/manual/`), `6` React feature areas (`frontend/src/features/`), `6` legacy workspace areas (`frontend/app/`), `420` frontend `.mjs` test files, `4,250+` Markdown files, and `986+` PlantUML files under `docs/`.

## Canonical Documentation Map

| Domain | Entry Point | Scope |
| --- | --- | --- |
| **Architecture & Diagrams** | [architecture/README.md](architecture/README.md) | System context, containers, 47 backend modules, hybrid frontend, editable `.puml` & Mermaid diagrams |
| **APIs & Contracts** | [architecture/api-inventory.md](architecture/api-inventory.md) | High-level API boundary policy (concrete endpoint paths omitted) |
| **Database & Migrations** | [architecture/data/README.md](architecture/data/README.md) | PostgreSQL 16, Flyway (`67` scripts), `db/manual/` (`385` scripts), `ddl-auto: validate`, `883` entities |
| **Integrations & Events** | [architecture/integrations/README.md](architecture/integrations/README.md) | Webhooks, SSRF defense, SMTP, OAuth, calendar, payments, outbox/inbox, Kafka/OpenSearch |
| **Security & IAM** | [security/README.md](security/README.md) | `SecurityConfig`, JJWT `0.12.6`, WebAuthn/TOTP (`shared/mfa`), `TenantContextFilter`, SSRF & egress hardening |
| **Engineering & Services** | [engineering/README.md](engineering/README.md) | Developer onboarding, `15`-module `services/` reactor, Architecture Decision Records (ADRs) |
| **Deployment & CI/CD** | [deployment/README.md](deployment/README.md) | Docker Compose profiles, Kubernetes (`deploy/k8s/`), egress proxy (`deploy/egress/`), GitHub Actions |
| **Operations & Runbooks** | [operations/README.md](operations/README.md) | Configuration reference, health probes, incident troubleshooting, backup/recovery, rollback |
| **Quality & Testing** | [quality/README.md](quality/README.md) | Backend (`1,385`), frontend (`420`), isolated DB/Redis runners, [verification checklist](quality/verification-checklist.md) |
| **Requirements & Traceability** | [requirements/README.md](requirements/README.md) | Stable `REQ-*` identifiers, role vocabularies, [traceability matrix](requirements/traceability-matrix.md) |
| **Compliance & Privacy** | [compliance/README.md](compliance/README.md) | Data protection, PII/financial boundaries, retention, secret/hygiene scanning, non-certification posture |
| **Open-Source Readiness** | [open-source/README.md](open-source/README.md) | License recommendation, public roadmap, GitHub presentation, OpenAI Codex OSS application draft |
| **Features & Modules** | [features/README.md](features/README.md) · [modules/README.md](modules/README.md) | Detailed per-feature and per-module generated/historical evidence catalogs |
| **Audits & Standards** | [audits/README.md](audits/README.md) · [standards/README.md](standards/README.md) | Historical audit register (`85` files), evidence rules, [glossary](glossary.md) |

## Capability Classification Standard

All technical claims in this documentation use explicit evidence classifications:
- **`IMPLEMENTED_VERIFIED`**: Present in source/config and backed by executed build, test, or runtime verification.
- **`IMPLEMENTED_UNVERIFIED`**: Present in source/config/migrations; behavioral or end-to-end runtime verification not yet executed.
- **`PARTIALLY_IMPLEMENTED`**: Core scaffolding or partial paths exist; remaining integration or migration steps are incomplete.
- **`PLANNED` / `DEPRECATED` / `UNVERIFIED`**: Tracked explicitly without claiming production readiness.

## Documentation Governance & Maintenance

- Source code, `pom.xml`, `application*.yaml`, SQL migrations, and `.github/workflows/` are authoritative over prose.
- Never copy secrets, credentials, production identifiers, or customer PII into documentation.
- Run `.\scripts\audit\validate-docs.ps1` after documentation edits to verify links, Mermaid/PlantUML syntax, and secret hygiene.
