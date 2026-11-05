# HirrApp Software Supply-Chain Security Policy

## 1. Policy Purpose & Authority
This policy establishes mandatory governance, dependency review requirements, vulnerability management standards, and CI/CD security controls for HirrApp's microservices ecosystem.

---

## 2. Approved Dependency Sources
1. **Public Repositories:** All third-party Java artifacts must originate strictly from Maven Central (`repo.maven.apache.org/maven2`). Unverified or non-HTTPS third-party repositories (e.g. raw HTTP endpoints, unofficial JCenter mirrors) are strictly prohibited.
2. **Internal Artifacts:** Multi-module project artifacts (`com.hyrrapp.services:*`) are built internally from source within the reactor.
3. **Repository Checksums:** Maven checksum verification (`sha1`, `sha256`) is enforced on all downloads. Build tools must not disable checksum policies (`checksumPolicy=fail`).

---

## 3. Dependency Introduction & Version Pinning
1. **Explicit Version Management:** All direct dependencies must specify exact semantic versions either directly or via `dependencyManagement` in parent POMs.
2. **Prohibition of Dynamic & Snapshot Ranges:**
   - Release builds must never use dynamic version ranges (`[1.0,)`, `RELEASE`, `LATEST`).
   - `SNAPSHOT` dependencies are strictly prohibited in production release branches.
3. **Automated Banned Dependency Enforcement:**
   - The `maven-enforcer-plugin` must be present in every service build.
   - Any commit introducing banned libraries (e.g. `log4j-core < 2.17.1`, `snakeyaml < 2.0`, `commons-collections < 3.2.2`) will fail the build immediately.

---

## 4. Software Bill of Materials (SBOM) Standards
1. **Format:** Every build must produce a Software Bill of Materials adhering to **CycloneDX v1.6** in JSON format (`bom.json` and `application.cdx.json`).
2. **Metadata Requirements:** SBOMs must record:
   - Component PURL (Package URL).
   - Component name, group, and resolved version.
   - Cryptographic hashes (SHA-256, SHA-512).
   - Component dependency graph and relationships.
   - Declared licenses.
3. **Retention & Publication:** Generated SBOMs must be archived with CI release artifacts for a minimum of 365 days.

---

## 5. Vulnerability Management & Thresholds
1. **Remediation SLA Targets:**
   - **Critical (CVSS 9.0–10.0):** 48 hours for triage and fix deployment.
   - **High (CVSS 7.0–8.9):** 14 calendar days.
   - **Medium (CVSS 4.0–6.9):** 45 calendar days.
   - **Low (CVSS 0.1–3.9):** Next planned release cycle or 90 days.
2. **CI/CD Security Gate Criteria:**
   - Pull requests introducing unmitigated CRITICAL vulnerabilities without an approved exception are blocked.
   - Container image builds failing non-root user checks are rejected.

---

## 6. Container Security Standards
1. **Minimal Base Images:** Container images must utilize officially maintained minimal images (`eclipse-temurin:21-jre-alpine`).
2. **Non-Root Execution:** All processes must run under a dedicated unprivileged user (`USER 10001:10001`). Execution as `root` (UID 0) is forbidden.
3. **Container Healthchecks:** Native health checks probing application liveness endpoints must be declared in Dockerfile manifests.
4. **No Secrets in Image Layers:** Build arguments and layer instructions must never include secrets, private keys, or passwords.

