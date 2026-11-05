# Module 08 — Service Inventory, Runnable Verification & Registration Boundary

## 1. Service Classification & Verification Inventory

To eliminate architectural fiction, all software components in the HirrApp repository have been inspected and classified according to their actual build, artifact, and runtime capability:

| Component / Artifact | Path in Repository | Classification | Artifact Type & Port | Runnable & Verified? | Routing Destination |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **`hyrrapp-gateway`** | `services/hyrrapp-gateway` | **Standalone Microservice** | Executable Spring Boot JAR (44.18 MB), Port 8080 | **Yes (Verified)** | Edge Entry Point (routes to internal targets) |
| **`hirrapp-monolith` / `hyrrapp-core`** | Root repository (`src/main`) | **Monolith Application** | Executable Spring Boot JAR, Port 8081 (or 8080 standalone) | **Yes (Verified)** | Authoritative target for all 68 business domains |
| **`hyrrapp-common`** | `services/hyrrapp-common` | **Shared Architecture Library** | Standard JAR library (Non-executable) | **Yes (Verified Library)** | Included as dependency; not an independent network node |
| **`hyrrapp-billing-service`** | `services/hyrrapp-billing-service` | **Extracted Service Target** | Maven Module (Spring Boot JAR) | **Build artifact verified** | Cutover canary target (`cutover.billing-service`) |
| **`hyrrapp-notification-service`**| `services/hyrrapp-notification-service`| **Extracted Service Target** | Maven Module (Spring Boot JAR) | **Build artifact verified** | Cutover canary target (`cutover.notification-service`) |
| **`hyrrapp-jobs-service`** | `services/hyrrapp-jobs-service` | **Extracted Service Target** | Maven Module (Spring Boot JAR) | **Build artifact verified** | Cutover canary target (`cutover.jobs-service`) |
| **Internal Domain Modules** (e.g. `com.hyrrapp.modules.*`) | `src/main/java/com/hyrrapp/modules/` | **Internal Domain Packages** | In-process Monolith classes | **Yes (In-Process)** | Executed within `hirrapp-monolith` JVM |

---

## 2. Prohibition Against Fictitious Registration

An essential mandate of Module 08 is that **unverified or non-existent services must never be registered in routing registries, platform DNS, or discovery mechanisms**.

### 2.1 Governance Rules Enforced

1. **Strict Canonical Whitelist**:
   `InternalServiceEndpointResolver` strictly restricts service names to:
   - `auth`, `identity`, `company`, `jobs`, `billing`, `notification`, `monolith`, `gateway`, `user`, `profile`.
2. **Rejection of Arbitrary Service Identifiers**:
   Any invocation requesting an unrecognized service (e.g., `fictitious-external-registry`, `crypto-miner-daemon`) triggers an immediate `IllegalArgumentException` and increments the Micrometer counter `hyrrapp.discovery.resolution.failures`.
3. **No Phantom Heartbeats**:
   Because explicit platform routing is used instead of a dynamic discovery daemon, instances only exist when backed by a concrete Kubernetes Pod and Service. Phantom or zombie registrations resulting from network partitions or ungraceful terminations cannot occur.

---

## 3. Gateway Canary Cutover & Route Registry

The API Gateway (`hyrrapp-gateway`) maintains an in-memory route registry of 68 routes initialized at startup. Each route specifies:
- `pathPattern` (e.g., `/api/billing/**`, `/api/jobs/**`)
- `target` (e.g., `local` for monolith or `remote` for extracted services)
- `cutoverProperty` (e.g., `gateway.cutover.billing-service`)
- `rateLimitTier` (e.g., `auth`, `standard`, `sensitive`)

```mermaid
flowchart LR
    REQ[Inbound Client Request\n/api/billing/subscribe] --> GW[hyrrapp-gateway]
    GW --> CUTOVER{Is gateway.cutover.billing-service\nenabled (true)?}
    CUTOVER -- false (Current Monolith State) --> MONO[Forward to hirrapp-monolith:8081\nvia HMAC-SHA256 Token]
    CUTOVER -- true (Extracted Microservice) --> EXT[Forward to hirrapp-billing:8080\nvia HMAC-SHA256 Token]
```

### 3.2 Cutover Safety Guarantees

- **Zero-Downtime Rollback**: Reverting a cutover requires only toggling the environment variable (e.g., `GATEWAY_CUTOVER_BILLING_SERVICE=false`) and reloading or restarting gateway pods.
- **Fail-Closed Forwarding**: If the extracted service cannot be reached, the gateway fails closed (returning 502/503 with standardized RFC 7807 problem details) rather than silently corrupting state.
- **Contract Parity**: Both extracted services and monolith domains implement identical REST contracts, authentication filters, and error models.

