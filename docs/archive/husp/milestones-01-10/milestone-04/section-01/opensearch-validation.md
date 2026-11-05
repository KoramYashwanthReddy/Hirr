# MODULE 04: OPENSEARCH CLIENT AND INTEGRATION VALIDATION

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Client Dependency & Compatibility Validation

- **Client Artifact**: `org.opensearch.client:opensearch-java:2.13.0`
- **Transport**: `org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder`
- **Target Engine**: OpenSearch `2.13.0`
- **Compatibility Status**: Verified. The official OpenSearch Java 2.x client communicates over standard OpenSearch REST HTTP endpoints and is fully compatible with Java 21 LTS and Spring Boot 4.1.1.

---

## 2. Configuration & Property Binding Validation

Validated through `SearchEnvironmentConfigurationValidationTest.java`:
- `hyrrapp.search.opensearch.enabled`: Defaults to `false` (Zero-Crash local mode).
- `hyrrapp.search.opensearch.hosts`: Defaults to `http://localhost:9200`.
- `hyrrapp.search.opensearch.connection-timeout-ms`: Defaults to `3000` ms.
- `hyrrapp.search.opensearch.socket-timeout-ms`: Defaults to `5000` ms.
- `hyrrapp.search.opensearch.max-connections`: Defaults to `50`.
- `hyrrapp.search.opensearch.max-connections-per-route`: Defaults to `25`.
- `hyrrapp.search.opensearch.tls-enabled`: Defaults to `false`.

---

## 3. Health & Connectivity Test Validation

Validated through `OpenSearchHealthIndicatorTest.java` (5 unit scenarios executed and passed):
1. **Disabled State**: When `opensearch.enabled=false`, returns `Status.UP` with details `{status: LOCAL_FALLBACK, engine: LocalProjectionSearchEngine}`.
2. **Missing Client Bean**: When enabled but `OpenSearchClient` bean is absent, returns `Status.DOWN` with details `{status: UNCONFIGURED}`.
3. **Successful Ping**: When `client.ping().value() == true`, returns `Status.UP` with details `{status: CONNECTED, clusterState: HEALTHY}`.
4. **Unresponsive Cluster**: When `client.ping().value() == false`, returns `Status.DOWN` with details `{status: UNRESPONSIVE}`.
5. **Network Partition / Refusal**: When `client.ping()` throws `IOException`, returns `Status.DOWN` with details `{status: UNREACHABLE, error: Connection refused: connect}`.

---

## 4. Live Environment Status

- **Host Status**: Port `9200` is currently not listening because Docker is not installed on this host.
- **Verification Assessment**:
  - Configuration parsing: **VERIFIED**.
  - Client construction logic: **VERIFIED**.
  - Timeout and connection pooling logic: **VERIFIED**.
  - Fallback engine routing: **VERIFIED**.
  - Live Docker container connectivity: **DEFERRED** until Docker Desktop is installed and `opensearch-services` container is launched.

