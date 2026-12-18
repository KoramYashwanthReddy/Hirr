# GitHub Presentation & Release Readiness

## Recommended Repository Metadata

- **Description:** `Enterprise-grade modular recruitment & hiring platform built with Java 21, Spring Boot 4, PostgreSQL, Redis, React 19, and Kubernetes-ready zero-trust egress controls.`
- **Topics:** `java21`, `spring-boot`, `postgresql`, `redis`, `react`, `typescript`, `recruitment`, `multi-tenant`, `ssrf-protection`, `kubernetes`, `microservices`
- **Recommended First Release Tag:** `v0.1.0-alpha.1` (honestly reflects pre-1.0 status with pending full-suite offline/Docker gates rather than claiming `1.0.0` production GA).

## Pre-Publication Checklist

- [ ] **Owner approves license** (`Apache-2.0` recommended) and updates `LICENSE`, `NOTICE`, `pom.xml`, `frontend/package.json`.
- [ ] **Owner reviews/removes tracked `data/` attachments** (`data/documents/users/61/*`, `data/support-attachments/*`) before making the repository public.
- [ ] **Owner approves pushing governance/CI commits** and switching `KoramYashwanthReddy/Hirr` visibility to **Public** (or keeping `Hirr` private and publishing `egress-guard` instead).
- [ ] **Verify CI workflows** (`ci-cd.yml`, `codeql.yml`, `dependency-review.yml`, `docs-validation.yml`) pass on the public default branch.
