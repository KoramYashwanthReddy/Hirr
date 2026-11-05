# OpenSearch Security Verification

## 1. Derived Index Role & Threat Boundaries
OpenSearch stores derived, denormalized representations of recruitment entities (`jobs`, `candidates`, `companies`, `documents`) optimized for full-text search, filtering, and aggregation.
OpenSearch is **never** treated as an authoritative system of record.

### Threat Scenarios Audited
1. **Direct Cluster Exposure**: Direct external access to OpenSearch REST port (9200) bypassing backend application security.
2. **Index Poisoning**: Writing unauthorized documents or altering index mappings.
3. **Cross-Tenant Index Query Bleed**: Executing queries that match documents across tenant boundaries.
4. **Credential Exposure**: Exposing OpenSearch basic authentication or cluster admin credentials.

## 2. Security Controls & Implementations
* **Network & Ingress Segregation**:
  * OpenSearch cluster port 9200 is bound strictly to private Docker / Kubernetes internal virtual networks.
  * No public internet ingress routes exist to OpenSearch. All client search traffic must pass through `hyrrapp-search-service` REST endpoints where authentication and RBAC are enforced.
* **Authentication & Credential Protection**:
  * The Java High-Level REST Client / OpenSearch Java Client connects using credentials injected via `OPENSEARCH_USERNAME` and `OPENSEARCH_PASSWORD` environment variables.
  * Credentials are zeroized in telemetry, logs, and actuator environment output.
* **Tenant Isolation in Indexing**:
  * Document queries enforce mandatory filter criteria (`companyId` term query).
  * Routing keys partition documents by tenant where high data volume requires shard separation.

## 3. Verification Matrix
| Control | Architecture Invariant | Verification Status |
| :--- | :--- | :--- |
| **No Public OpenSearch Exposure** | Port 9200 private network only | VERIFIED |
| **Credential Masking** | Zero credentials in metrics/logs | VERIFIED |
| **Tenant Routing Enforcement** | Filter constraints injected before execution | VERIFIED |
| **Index Reconstruction** | Rebuildable from PostgreSQL source of truth | VERIFIED |

