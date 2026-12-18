# OpenAI Codex for Open Source — Eligibility & Application Draft

> **Do not submit** until the target repository is **public**, has an **approved OSI license** (`LICENSE`), and all pre-publication blockers (such as tracked `data/` files) are resolved.

## 1. Official Eligibility Matrix (Evaluated `2026-12-19`)

| Official Requirement | `Hirr` (`KoramYashwanthReddy/Hirr`) | Extracted `egress-guard` Library |
| --- | --- | --- |
| **Public GitHub repository** | **PENDING PUSH/VISIBILITY** (local commits & untracked `data/` ready; awaiting push + Public toggle) | **PENDING** (awaiting owner approval to create public repo) |
| **Primary / core maintainer** | **PASS** (`Yashwanth Reddy Koram`, 46 commits, sole author) | **PASS** (`Yashwanth Reddy Koram`) |
| **OSI-approved license** | **PASS** (`Apache-2.0` applied to `LICENSE`, `NOTICE`, `pom.xml`, `services/pom.xml`, `frontend/package.json`) | **PASS** (`Apache-2.0` applied) |
| **Active maintenance history** | **PASS** (46 commits on `main`, active multi-month development) | **NEW EXTRACTION** (1 initial local commit; no external history yet) |
| **Ecosystem impact / broad adoption** | **EARLY STAGE** (0 external stars/contributors; full-stack app rather than a reusable library) | **STRONG REUSABILITY** (zero-dependency Java 21 SSRF + webhook security library; 0 stars at launch) |

> **Strategic recommendation:** For maximum competitiveness, either:
> - **Option A (Strongest ecosystem library):** Publish `egress-guard` publicly under `Apache-2.0` (clean, zero-dependency, immediately reusable by any Java 21 / Spring Boot developer) while keeping `HirrApp`'s commercial/proprietary code private; **or**
> - **Option B (Full platform open source):** Resolve `Hirr`'s tracked `data/` files, apply `Apache-2.0`, publish `KoramYashwanthReddy/Hirr` publicly, and submit `Hirr` with truthful pre-1.0 metrics.

## 2. Application Draft (for `Hirr` — once public & licensed)

- **GitHub Profile:** `https://github.com/KoramYashwanthReddy`
- **Repository URL:** `https://github.com/KoramYashwanthReddy/Hirr`
- **Maintainer Role:** Creator & Lead Maintainer (full admin/write access, release & security advisory ownership)
- **Project Purpose & Ecosystem Value (~500 chars):**
  > Hirr is an open-source modular recruitment and hiring platform built on Java 21, Spring Boot 4, PostgreSQL, Redis, and React 19. Beyond candidate/employer workflows, it demonstrates production-grade multi-tenant isolation (`TenantContextFilter`), WebAuthn/TOTP MFA, Flyway schema governance, zero-trust egress/SSRF protection (`OutboundNetworkSecurityService`), and Kubernetes/Kustomize deployment patterns that Java backend teams can study and reuse.
- **Actual Maintenance Challenges & How Codex Would Help:**
  - Reconciling and maintaining 47 backend modules (`1,385` Java tests) alongside 15 extracted `services/` modules and 420 frontend contract tests as a solo maintainer.
  - Using Codex for automated PR review, fixing DNS-dependent offline test flakiness, generating missing OpenAPI/test coverage, and triaging dependency/CodeQL security alerts.
- **Verified Adoption Metrics (Truthful):**
  - `0` external stars, `0` forks, `0` external contributors, `1` lead maintainer (`46` commits on `main`). No fabricated metrics.
