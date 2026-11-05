# Module 20 — Known Gaps and Blockers

## 1. Known Architectural Gaps & Roadmap Deferrals
1. **Unprovisioned `RECRUITMENT_CONTENT` (`content`) Domain**:
   - While `SearchEntityType.RECRUITMENT_CONTENT` was registered as an extension entity in Module 06 (`SearchEntityRegistry`), Modules 07–11 provisioned canonical `IndexFamily` definitions and OpenSearch mapping JSONs only for `JOB`, `CANDIDATE`, `COMPANY`, and `DOCUMENT`.
   - Accordingly, `SearchIndexAliasResolver` rejects `RECRUITMENT_CONTENT` with `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`).
2. **Live External OpenSearch Daemon**:
   - The local development/CI workspace executes with `hyrrapp.search.opensearch.enabled=false` and no running external OpenSearch container on `localhost:9200`. Live cluster execution against an external OpenSearch process is environment-dependent (`AC-18`).
3. **Deferred Downstream Capabilities (Modules 21–24)**:
   - Synonym expansion, fuzzy matching, and typo recovery belong to **Module 21**.
   - Advanced pagination, multi-field sorting, and dynamic faceted aggregations belong to **Module 22**.
   - Cross-domain universal result blending and score calibration belong to **Module 23**.

## 2. Active Blockers
- **None** for in-repository implementation and automated verification.

