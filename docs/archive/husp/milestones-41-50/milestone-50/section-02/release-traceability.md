# Hirr Unified Search Platform (HUSP) — Module 50: Release Traceability

## 1. Release Record Schema
Every release of `hyrrapp-search-service` produces a permanent, auditable release record tracking the exact Git commit, packaging artifacts, security scans, and test outcomes.

```json
{
  "releaseId": "rel-20261102-5bcd6c9",
  "serviceName": "hyrrapp-search-service",
  "version": "0.0.1-SNAPSHOT",
  "gitCommitSha": "5bcd6c9537afb2a2c45b11b0eee4bdf725adf33c",
  "gitBranch": "main",
  "buildTimestamp": "2026-11-02T11:30:16Z",
  "builder": "GitHub Actions / Maven 3.9.16",
  "runtimeVersion": "Java 21.0.12 LTS",
  "artifactPath": "services/hyrrapp-search-service/target/hyrrapp-search-service-0.0.1-SNAPSHOT.jar",
  "imageUri": "ghcr.io/hirrapp/hyrrapp-search-service:5bcd6c9",
  "sbomPath": "services/hyrrapp-search-service/target/bom.json",
  "sbomFormat": "CycloneDX 1.6",
  "testExecution": {
    "totalTests": 720,
    "passed": 720,
    "failed": 0,
    "skipped": 0,
    "passRate": "100%"
  },
  "releaseGateStatus": "PASSED",
  "deployedEnvironment": "local-verification",
  "rollbackPlan": "docs/husp/module-50/rollback-and-recovery-runbook.md"
}
```

---

## 2. Immutable Verification Artifacts
1. **Source Tracking**: The Git commit SHA is captured during build execution and embedded into OCI image labels (`org.opencontainers.image.revision`).
2. **Software Bill of Materials (SBOM)**: CycloneDX plugin generates a complete cryptographic inventory of all 148 runtime libraries and dependencies.
3. **Container Image Digest**: Docker image builds capture the immutable content addressable digest (`sha256:...`), preventing image drift or tag mutation.
4. **No Secrets in Metadata**: The release record strictly excludes environment credentials, database passwords, or JWT secrets.

