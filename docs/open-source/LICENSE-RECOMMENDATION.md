# License Evaluation & Recommendation

> **Status:** `APPLIED` — Approved by repository owner on `2026-12-19`. **Apache License 2.0** is now applied via root `LICENSE`, `NOTICE`, `pom.xml`, `services/pom.xml`, and `frontend/package.json`.

## 1. License Comparison for HirrApp

| Criterion | Apache License 2.0 **(Recommended)** | MIT License | AGPL 3.0 |
| --- | --- | --- | --- |
| **Explicit Patent Grant** | Yes (Section 3 + retaliation clause) | No | Yes |
| **Commercial & Managed Cloud Compatibility** | High; allows proprietary SaaS/enterprise add-ons while keeping core open | High | Low for enterprise adopters; triggers network copyleft |
| **Spring / Java Ecosystem Alignment** | Native match (Spring Boot, JJWT, Flyway, PDFBox, POI, TypeScript) | Common in JS | Rare in Spring enterprise stacks |
| **OpenAI Codex for OSS Eligibility** | OSI-approved | OSI-approved | OSI-approved |

**Recommendation:** **Apache License, Version 2.0** (`SPDX-License-Identifier: Apache-2.0`).

## 2. Third-Party Dependency License Inventory (Verified)

### Backend (`pom.xml`)
- **Apache-2.0:** Spring Boot `4.1.1`, Spring Security / WebAuthn / OAuth2 JOSE, JJWT `0.12.6`, Flyway, Apache PDFBox `3.0.5`, Apache POI `5.2.5`, Apache Commons Compress `1.25.0`, CycloneDX Maven Plugin `2.9.1`.
- **MIT / MIT-like:** BouncyCastle `bcprov-jdk18on` `1.87`, Lombok `1.18.36`, Testcontainers `1.20.4` (test scope).
- **BSD-2-Clause:** PostgreSQL JDBC Driver (`org.postgresql:postgresql`).
- **EPL-1.0 / MPL-2.0 (test scope only):** `com.h2database:h2`.

### Frontend (`frontend/package.json`)
- **MIT:** `react` `19.0.0`, `react-dom` `19.0.0`, `react-router-dom` `7.1.5`, `tailwindcss` `4.3.5`, `vite` `6.1.0`.
- **ISC:** `lucide-react` `0.475.0`.
- **Apache-2.0:** `typescript` `5.7.3`.

**Compatibility conclusion:** All runtime and test dependencies are compatible with **Apache License 2.0**.

## 3. Draft `NOTICE` (To Apply Upon Owner Approval)

```text
HirrApp
Copyright 2026 Yashwanth Reddy Koram

This product includes software developed by Yashwanth Reddy Koram
and third-party open-source dependencies governed by their respective
Apache-2.0, MIT, BSD-2-Clause, and ISC licenses (see CycloneDX SBOM).
```
