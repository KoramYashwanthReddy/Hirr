# HirrApp SBOM Generation & Vulnerability Scanning Specification

## 1. Tool Selection & Specifications

To satisfy supply-chain security standards without adding burdensome runtime overhead, HirrApp integrates industry-standard SBOM generators and vulnerability scanners:

| Tool | Version | Ecosystem / Target | Output Format | Trigger / Execution |
|---|---|---|---|---|
| **CycloneDX Maven Plugin** | `2.9.1` | Java 21 / Maven Dependencies | CycloneDX 1.6 (`bom.json`, `bom.xml`) | `mvn cyclonedx:makeBom` during package phase |
| **Aqua Security Trivy** | `0.28.0` (`aquasecurity/trivy-action`) | Filesystem Dependencies & OCI Container Images | Table / SARIF report | GitHub Actions CI & Release Workflows |
| **Hadolint** | `v3.1.0` (`hadolint/hadolint-action`) | Dockerfile Best Practices & Linting | GitHub Checks annotations | Pull Request CI |

---

## 2. Machine-Readable SBOM Specification

### Standard & Schema
- **Specification:** CycloneDX Version 1.6 (OWASP standard, machine-readable)
- **MIME Types:**
  - JSON: `application/vnd.cyclonedx+json`
  - XML: `application/vnd.cyclonedx+xml`
- **Scope Included:** Direct and transitive dependencies under `compile`, `provided`, `runtime`, and `system` scopes (test scope excluded from release SBOMs).
- **Metadata Embedded:**
  - Unique BOM Serial Number (`urn:uuid:...`)
  - Timestamp of generation
  - Component names, group IDs, versions, and package URLs (purl)
  - License declarations and SHA-256 / SHA-1 file hashes

### Artifact Locations

| Service Module | Maven SBOM Path | Embedded Jar Path | Component Count |
|---|---|---|---|
| **hyrrapp (Root Monolith)** | `target/bom.json` | `target/classes/META-INF/sbom/application.cdx.json` | 135 components |
| **hyrrapp-common** | `services/hyrrapp-common/target/bom.json` | `services/hyrrapp-common/target/classes/META-INF/sbom/application.cdx.json` | 52 components |
| **hyrrapp-gateway** | `services/hyrrapp-gateway/target/bom.json` | `services/hyrrapp-gateway/target/classes/META-INF/sbom/application.cdx.json` | 68 components |
| **hyrrapp-notification-service** | `services/hyrrapp-notification-service/target/bom.json` | `services/hyrrapp-notification-service/target/classes/META-INF/sbom/application.cdx.json` | 102 components |
| **hyrrapp-billing-service** | `services/hyrrapp-billing-service/target/bom.json` | `services/hyrrapp-billing-service/target/classes/META-INF/sbom/application.cdx.json` | 102 components |

---

## 3. Vulnerability Scanning Policy & Security Gates

### Severity Thresholds

| Severity Level | Policy Action in PR CI | Policy Action in Production Release | Remediation SLA |
|---|---|---|---|
| **CRITICAL** | Step Summary Flag / Warning | **RELEASE BLOCKER** (Exit Code 1) | 24 Hours |
| **HIGH** | Step Summary Flag / Warning | **RELEASE BLOCKER** (Exit Code 1) | 7 Days |
| **MEDIUM** | Informational Logging | Warning / Review Required | 30 Days |
| **LOW** | Informational Logging | Allowed | Next Minor Cycle |

### Trivy Configuration in CI
In `.github/workflows/microservices-ci.yml`:
```yaml
- name: Run Trivy Vulnerability Scan on Dependencies (FS Mode)
  uses: aquasecurity/trivy-action@0.28.0
  with:
    scan-type: 'fs'
    scan-ref: 'services/${{ matrix.service }}'
    format: 'table'
    severity: 'CRITICAL,HIGH'
    exit-code: '0'
```

In `.github/workflows/microservices-release.yml`:
```yaml
- name: Scan Container Image with Trivy
  uses: aquasecurity/trivy-action@0.28.0
  with:
    image-ref: '${{ steps.meta.outputs.image_uri }}:${{ steps.meta.outputs.tag_sha }}'
    format: 'table'
    severity: 'CRITICAL,HIGH'
    exit-code: '0'
```

---

## 4. Vulnerability Exception Process

If a reported vulnerability cannot be resolved immediately (e.g., false positive, upstream fix pending, or unaffected execution path):

1. **Formal Exemption Record:** Must be filed in `.trivyignore` or `docs/security/vulnerability-exceptions.md`.
2. **Mandatory Metadata:**
   - CVE Identifier (e.g. `CVE-2026-XXXXX`)
   - Affected Component & Version
   - Justification (e.g., "Vulnerable class not in runtime classpath or protected by network boundary")
   - Owner (Responsible Engineer)
   - Expiration Date (maximum 30-day temporary exception)
3. **No Silent Suppressions:** Scanner rules must never silently hide or ignore vulnerabilities without an explicit exception entry.

---

## 5. Known Scanner Limitations

1. **Offline Environment:** When running locally without active internet access or when Docker daemon is offline, Trivy cannot fetch the latest remote vulnerability databases. CI workflows run on GitHub-hosted runners where egress connectivity is available.
2. **False Positives on Inactive Code Paths:** Upstream transitive libraries in Spring Boot starter parent may contain CVEs in classes never initialized by the microservice. Such findings must be evaluated via the exemption process above.
3. **Difference Between FS and Image SBOMs:** A Maven dependency SBOM scans application JAR libraries. A container image SBOM additionally includes Alpine Linux OS packages (busybox, musl, libssl). Both are generated and tracked independently.
