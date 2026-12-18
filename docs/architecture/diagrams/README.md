# Visual Architecture & Diagram Catalog

All diagrams under `docs/architecture/diagrams/` are version-controlled as editable PlantUML (`.puml`) and Mermaid sources. Per [documentation standards](../../standards/README.md), exported binary image files are not checked in.

## Diagram Inventory

| Diagram | Scope | Source References |
| --- | --- | --- |
| [c4-containers.puml](c4-containers.puml) | System Context & Containers | `HyrrAppApplication.java`, `services/pom.xml`, `frontend/`, `docker-compose*.yml` |
| [auth-iam-tenant-flow.puml](auth-iam-tenant-flow.puml) | Auth, MFA, JWT & `X-Company-ID` Tenant Isolation | `SecurityConfig.java`, `TenantContextFilter.java`, `TenantAuthorizationServiceImpl.java`, `shared/mfa/` |
| [domain-er-core.puml](domain-er-core.puml) | Core Multi-Tenant ER & Domain Ownership | `src/main/resources/db/migration/`, `services/DATABASE_MIGRATION_GOVERNANCE.md` |
| [k8s-network-topology.puml](k8s-network-topology.puml) | Kubernetes & Zero-Trust Egress Topology | `deploy/k8s/` (`14` manifests), `deploy/egress/` |

## CI/CD, Observability & Backup Flow (Mermaid)

```mermaid
flowchart TB
  Commit[Git Push / PR] --> Secrets[scan_secrets.py]
  Secrets --> Build[Java 21 + Maven + CycloneDX SBOM]
  Secrets --> FE[Node 20 + Vite Build + 420 MJS Tests]
  Build --> Verify[Postgres Verification / Microservices CI]
  Verify --> Deploy[Docker Compose / Kustomize deploy/k8s]
  Deploy --> Obs[Actuator + Prometheus + CorrelationFilter MDC]
  Deploy --> Backup[11-backup-cronjob.yaml / scripts/backup + recovery]
```

**Legend:** Solid arrows represent synchronous or CI-triggered execution paths; dashed arrows in `.puml` diagrams represent optional or profile-dependent dependencies.
