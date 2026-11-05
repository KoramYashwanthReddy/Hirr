# Module 08 — Service Discovery & Explicit Service Routing Architecture

## 1. Executive Summary

As HirrApp progresses along its 50-module microservices migration roadmap, service location and connectivity must transition from monolithic internal method invocations to a production-grade, secure, and resilient microservices communication architecture. 

Module 08 establishes the formal **Service Discovery and Explicit Routing Foundation**. Rather than introducing complex, brittle dynamic registry daemons (e.g., Netflix Eureka or standalone Consul clusters) prematurely, HirrApp adopts **Explicit Service Routing via Platform DNS (Kubernetes ClusterIP Services & Docker Compose internal networks) backed by Strongly-Typed Property Overrides and Anti-SSRF Resolution**.

This design minimizes runtime dependencies, eliminates registry split-brain failure domains, prevents service impersonation, and leverages cloud-native infrastructure primitives for load balancing and health-driven endpoint management.

---

## 2. Dynamic Discovery vs. Explicit Routing Architectural Evaluation

| Evaluation Criteria | Dynamic Registry (e.g., Netflix Eureka / HashiCorp Consul) | Explicit Routing & Platform DNS (HirrApp Chosen Architecture) | Architectural Justification |
| :--- | :--- | :--- | :--- |
| **Operational Overhead** | High. Requires separate registry clusters, quorum maintenance, state persistence, and dedicated monitoring. | **Zero Overhead**. Native to container orchestration (Kubernetes CoreDNS / Docker Engine). | Avoids operating a distinct stateful registry infrastructure for a transitioning platform. |
| **Failure Modes** | Registry split-brain, stale instance leases, missed heartbeat unregistrations, registry cluster OOM. | **Fail-Closed Platform DNS**. Kubernetes endpoints controller automatically drains non-ready pods. | Kubernetes handles endpoint membership deterministically via Actuator readiness probes. |
| **Latency & Hop Count** | Client polling or heartbeat overhead, periodic local registry cache invalidation lag. | **Zero Added Client Hop**. DNS caching with minimal TTL, kernel-level `kube-proxy` VIP load balancing. | Direct network routing over virtual IPs without polling daemon threads. |
| **Security & Impersonation Risk** | Rogue or compromised microservices could register arbitrary endpoints or poison registry tables. | **Strict Allowlist & Platform Isolation**. Resolution allowlisted in code; DNS controlled by Kubernetes RBAC. | Fully mitigates registration poisoning and internal Server-Side Request Forgery (SSRF). |
| **Microservices Maturity Fit** | Necessary when running thousands of ephemeral instances across heterogeneous unmanaged bare-metal. | **Optimal for Cloud-Native Containers**. Directly aligns with Kubernetes Services and Canary Gateway cutovers. | Matches HirrApp's staged migration model without artificial complexity. |

---

## 3. Explicit Routing Architecture & Resolution Topology

The routing mechanism is implemented via `InternalServiceEndpointResolver` present in both `hyrrapp-common` and the deployable applications.

```mermaid
flowchart TD
    subgraph Client ["Calling Service (e.g. hyrrapp-gateway / hirrapp-monolith)"]
        A[Internal Service Call Request] --> B[InternalServiceEndpointResolver]
    end

    subgraph ResolutionPipeline ["Endpoint Resolution Pipeline"]
        B --> C{Safe Service Name?\nRegex: ^[a-zA-Z0-9_-]+$}
        C -- No --> ERR1[Throw IllegalArgumentException\nRecord Anti-SSRF Failure Metric]
        C -- Yes --> D{In Canonical Allowlist\nor Service Alias Map?}
        D -- No --> ERR2[Throw IllegalArgumentException\nRecord Unapproved Service Metric]
        D -- Yes --> E{Explicit Endpoint Property\nConfigured in Environment?}
        E -- Yes --> F[Use Configured Base URL\ne.g. hyrrapp.services.endpoints.billing.base-url]
        E -- No --> G{Active Profile in\nprod, staging, or docker?}
        G -- Yes --> H[Platform DNS Resolution\nhttp://hirrapp-<canonical-name>:8080]
        G -- No --> I[Local Dev Fallback\nhttp://localhost:<server.port>]
    end

    subgraph TargetPlatform ["Target Network & Orchestration"]
        F --> K8S[Kubernetes ClusterIP Service / Ingress]
        H --> K8S
        I --> LOCAL[Local JVM Loopback]
    end
```

### 3.1 Resolution Precedence Order

1. **Anti-SSRF Validation**:
   - The requested service identifier is validated against the regex `^[a-zA-Z0-9_-]{1,64}$`.
   - Rejects control characters, path traversal (`../`), URL schemes (`http://`), ports, and colons.
2. **Canonical Service & Alias Mapping**:
   - Normalizes service aliases (e.g., `hyrrapp-billing`, `hirrapp-billing` -> `billing`).
   - Verifies canonical identity against the strict approved whitelist: `auth`, `identity`, `company`, `jobs`, `billing`, `notification`, `monolith`, `gateway`, `user`, `profile`.
3. **Explicit Property Overrides (Highest Configuration Precedence)**:
   - Evaluates `hyrrapp.services.endpoints.<service-name>.base-url`.
   - Allows operators to override targets via Kubernetes ConfigMaps or external secrets per environment.
4. **Platform DNS Resolution (Production & Container Profiles)**:
   - When profiles `prod`, `staging`, or `docker` are active, formats URL as:
     `http://hirrapp-<canonical-name>:8080` (or `http://hirrapp-<canonical-name>-svc.hirrapp.svc.cluster.local:8080`).
5. **Local Development Fallback**:
   - When running in `dev`, `test`, or default profile, resolves to `http://localhost:<server.port>` (defaulting to port 8080).

---

## 4. Integration with API Gateway Route Registry

The edge entry point (`hyrrapp-gateway`) maintains 68 enterprise routes mapped via `GatewayRouteRegistry`.

During the staged migration:
- **Canary Cutover Flags** (e.g. `gateway.cutover.billing-service=false`) direct traffic to `hirrapp-monolith` (`http://hirrapp-monolith:8080`).
- When an extracted microservice is certified and deployed, the cutover toggle is switched to `true` (e.g. `gateway.cutover.billing-service=true`), transparently diverting traffic to `http://hirrapp-billing:8080` without client code changes or DNS redeployment.

All outbound gateway requests sanitize untrusted client headers, strip unauthorized `X-Internal-*` headers, inject correlation tracking (`X-Correlation-Id`, W3C `traceparent`), and attach HMAC-SHA256 internal authentication tokens.

