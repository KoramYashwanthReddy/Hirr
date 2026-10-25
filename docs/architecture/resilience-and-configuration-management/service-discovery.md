# MODULE 06 — SERVICE DISCOVERY STRATEGY

## 1. Discovery Architectural Strategy: Platform-Native DNS vs Service Registry

### 1.1. Decision Rationale (ADR-06-01)
HirrApp adopts **Platform-Native DNS-Based Service Discovery** with environment-aware property overrides, explicitly rejecting the introduction of an external service registry (such as Netflix Eureka, HashiCorp Consul, or Apache Zookeeper).

| Evaluation Criteria | Platform-Native DNS (Selected) | External Registry (Eureka / Consul) |
|---|---|---|
| **Operational Complexity** | **Zero extra infrastructure**; leverages Docker/K8s DNS | Requires managing 3-5 stateful registry nodes |
| **Failure Modes** | Standard DNS resolution failure; handled by retry/circuit-breaker | Split-brain, stale heartbeats, registration lag, registry OOM |
| **Security Footprint** | Native container network isolation | Registry API authentication and token synchronization |
| **Performance** | Kernel/OS level caching, sub-millisecond | HTTP polling or persistent long-polling overhead |
| **Alignment with Modern Cloud** | Standard across Docker Compose, AWS ECS, Kubernetes CoreDNS | Redundant in containerized and orchestrated environments |

**Conclusion**: In containerized and Kubernetes deployments, the platform provides stable, health-aware DNS names (e.g. `hirrapp-billing:8080`). Adding Eureka merely adds points of failure without functional benefit.

---

## 2. Multi-Environment Resolution Mechanics

Service destination resolution is centralized within [`InternalServiceEndpointResolver.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalServiceEndpointResolver.java):

```mermaid
flowchart TD
    Req[resolveEndpoint targetService] --> AntiSSRF{Validate Regex & Whitelist}
    AntiSSRF -->|Invalid / Dangerous| Reject[Throw IllegalArgumentException & Record Metric]
    AntiSSRF -->|Valid| MapAlias[Normalize Aliases to Canonical Name]
    MapAlias --> CheckExplicit{Explicit Override in Properties?}
    CheckExplicit -->|Yes| ReturnExplicit[Return Configured baseUrl]
    CheckExplicit -->|No| CheckProfile{Active Profile prod/staging/docker?}
    CheckProfile -->|Yes| ReturnDNS[Return http://hirrapp-canonicalName:8080]
    CheckProfile -->|No| ReturnLocal[Return http://localhost:server.port]
```

### Supported Deployment Modes:

1. **Local Development & Unit/Integration Tests (`dev`, `test`, default profiles)**:
   * Target endpoints default to `http://localhost:{server.port}` (typically `8080`), allowing developers to run against a unified monolith or local test harness without external dependencies.
2. **Containerized Development (`docker`, `compose` profiles)**:
   * Endpoints automatically resolve to Docker Compose service DNS names: `http://hirrapp-{service}:8080` (e.g. `http://hirrapp-billing:8080`, `http://hirrapp-notification:8080`).
3. **Staging & Production Orchestration (`prod`, `staging` profiles)**:
   * Resolves to cluster-internal DNS names: `http://hirrapp-{service}:8080` or Kubernetes service names.
4. **Explicit Environment / Ingress Overrides**:
   * Any service endpoint can be explicitly overridden without recompilation via environment variables or Spring configuration:
     ```yaml
     hyrrapp:
       services:
         endpoints:
           billing:
             base-url: "https://billing.internal.hyrrapp.io:8443"
             connect-timeout-ms: 2500
             read-timeout-ms: 4000
     ```

---

## 3. Anti-SSRF (Server-Side Request Forgery) Protection

Internal destination resolution enforces strict security checks before any HTTP client connects:

1. **Format Validation**:
   ```java
   private static final Pattern SAFE_SERVICE_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,64}$");
   ```
   Rejects path traversals (`../../`), IP literals (`127.0.0.1`), scheme injections (`http://`), port injections (`:8080`), and command injections (`;rm -rf`).
2. **Canonical Whitelist Verification**:
   Target service names must belong to the approved set:
   ```java
   private static final Set<String> ALLOWED_CANONICAL_SERVICES = Set.of(
       "auth", "company", "jobs", "billing", "notification", "monolith", "gateway", "user", "profile"
   );
   ```
3. **Metric Tracking**:
   Any resolution failure or malicious attempt immediately increments the counter `internal.communication.resolution.failures` tagged with `target={serviceName}` and triggers a security audit warning.

---

## 4. Stale Caching & DNS TTL Management

When running under container DNS or Kubernetes CoreDNS:
* The JVM DNS cache TTL is configured in JVM options or container startup:
  `-Dnetworkaddress.cache.ttl=10 -Dnetworkaddress.cache.negative.ttl=5`
* This guarantees that if a container IP shifts during deployment or autoscaling, destination resolution updates within 10 seconds without restarting client applications.
* The endpoint resolver performs stateless resolution based on the configured properties and environment on each call, avoiding stale in-memory string caches.

---

## 5. Automated Verification Evidence

The resolution mechanics and security guardrails are verified by automated tests:

* **Test Suite**: [`Module06ResilienceAndDiscoveryGuardrailTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/communication/Module06ResilienceAndDiscoveryGuardrailTest.java) & [`Module06ResilienceAndDiscoveryTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/test/java/com/hyrrapp/common/communication/Module06ResilienceAndDiscoveryTest.java)
* **Verified Behaviors**:
  1. `testCanonicalServiceResolutionLocal`: Verifies canonical names resolve to `http://localhost:8080`.
  2. `testServiceAliasesNormalize`: Verifies aliases (`hyrrapp-billing`, `hirrapp-notification`, `hyrrapp-monolith`) normalize to canonical containers under `prod` profile.
  3. `testExplicitConfigurationPrecedence`: Verifies configured `base-url` overrides profile conventions.
  4. `testAntiSsrfRejection`: Verifies path traversal (`../../etc/passwd`), unapproved hostnames, and control characters throw `IllegalArgumentException`.
  5. `testUnapprovedServiceRejection`: Verifies unauthorized services are blocked and increment `internal.communication.resolution.failures`.
