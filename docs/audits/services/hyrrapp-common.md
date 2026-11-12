# hyrrapp-common service audit

**Project:** `hyrrapp-common`  
**Static source:** 101 Java files; **service-local tests:** 12 Java files.  
**Compose profile:** not found by exact project name in docker-compose.microservices.yml  
**Runtime status:** **UNVERIFIED**; a Maven project is not proof of production traffic.

## Current service boundary (static hypothesis)

```mermaid
flowchart LR
    Caller[Gateway / authorized service caller] --> API[hyrrapp-common API]
    API --> Policy[Identity, tenant and input policy]
    Policy --> Logic[Owning hyrrapp-common domain rules]
    Logic --> DB[(Configured data store)]
    Logic -. durable event / provider call .-> SideEffect[Downstream work]
    SideEffect --> Recovery[Retry, reconciliation and alert]
    DB --> Response[Stable API response]
```

This is a boundary hypothesis, not a source-derived transaction trace. Verify exact controllers, security configuration, repositories, Compose, gateway routes, Kubernetes manifests and CI. Shared database usage or gateway presence must not be confused with independent ownership.

## Source, config and test evidence

- Source root: `services/hyrrapp-common/src/main/java/` (101 Java files).
- Test root: `services/hyrrapp-common/src/test/` (12 Java test files).
- Relevant manifests:
- `services/hyrrapp-common/pom.xml`
- Local test files:
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/architecture/ZeroPersistenceArchitectureTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/CommonContractsAndCommunicationTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/communication/Module06ResilienceAndDiscoveryTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/communication/Module11InternalServiceAuthenticationTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/config/ExternalizedConfigurationAndSecretHygieneTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/contract/api/ApiContractAndErrorResponseTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/contract/event/CanonicalEventEnvelopeAndPayloadsTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/contract/form/DynamicJobFormContractTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/runtime/ServiceRuntimeAndHealthContractsTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/search/kafka/HuspKafkaKeyBuilderTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/search/kafka/HuspKafkaTopicCatalogTest.java`
- `services/hyrrapp-common/src/test/java/com/hyrrapp/common/search/outbox/SearchOutboxEventContractTest.java`

## Improved enterprise service flow

**Target work:** Keep only stable shared contracts/utilities; version compatibly; avoid service-specific business logic and hidden global security assumptions.

```mermaid
flowchart LR
    User[Public client or trusted caller] --> Edge[Gateway route + correlation]
    Edge --> Auth[Authenticated service identity]
    Auth --> Scope[Resource, role and tenant authorization]
    Scope --> Contract[Validated, versioned request]
    Contract --> Domain[Idempotent hyrrapp-common operation]
    Domain --> Store[(Authoritative store + migration history)]
    Domain --> Outbox[Durable event intent]
    Outbox --> Consumer[Retry-safe consumer / provider adapter]
    Store --> Telemetry[Trace, metrics, audit and SLO]
    Consumer --> Telemetry
    Telemetry --> Operator[Alert, runbook, replay / rollback]
```

## Required service gates

- Route, auth, schema/data owner and on-call owner are recorded; gateway/ingress/proxy/compose/Kubernetes agree.
- Test authorized, anonymous, wrong-role, cross-tenant, malformed, concurrent, duplicate, timeout, downstream-outage and replay paths.
- Apply least-privilege database identity; define tenant predicates, migration compatibility, retention and restore owner.
- Bound outbound calls and workers; make side effects idempotent; monitor queue lag, error rate, latency and dependency health.
- Publish immutable artifact digest/SBOM/provenance; enforce image/dependency vulnerability policy; rehearse deployment and rollback.

**Target focus:** Keep only stable shared contracts/utilities; version compatibly; avoid service-specific business logic and hidden global security assumptions.

