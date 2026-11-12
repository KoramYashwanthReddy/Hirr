# hyrrapp-jobs-service service audit

**Project:** `hyrrapp-jobs-service`  
**Static source:** 54 Java files; **service-local tests:** 8 Java files.  
**Compose profile:** not found by exact project name in docker-compose.microservices.yml  
**Runtime status:** **UNVERIFIED**; a Maven project is not proof of production traffic.

## Current service boundary (static hypothesis)

```mermaid
flowchart LR
    Caller[Gateway / authorized service caller] --> API[hyrrapp-jobs-service API]
    API --> Policy[Identity, tenant and input policy]
    Policy --> Logic[Owning hyrrapp-jobs-service domain rules]
    Logic --> DB[(Configured data store)]
    Logic -. durable event / provider call .-> SideEffect[Downstream work]
    SideEffect --> Recovery[Retry, reconciliation and alert]
    DB --> Response[Stable API response]
```

This is a boundary hypothesis, not a source-derived transaction trace. Verify exact controllers, security configuration, repositories, Compose, gateway routes, Kubernetes manifests and CI. Shared database usage or gateway presence must not be confused with independent ownership.

## Source, config and test evidence

- Source root: `services/hyrrapp-jobs-service/src/main/java/` (54 Java files).
- Test root: `services/hyrrapp-jobs-service/src/test/` (8 Java test files).
- Relevant manifests:
- `services/hyrrapp-jobs-service/pom.xml`
- `services/hyrrapp-jobs-service/src/main/resources/application.yaml`
- Local test files:
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/architecture/JobsServiceArchitectureTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/kafka/JobSearchKafkaBrokerIntegrationTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/kafka/JobSearchKafkaProducerConfigTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/kafka/JobSearchOutboxPublisherTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/Module42JobsServiceIntegrationTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/Module43DynamicJobFormIntegrationTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/outbox/JobSearchOutboxFailureInjectionTest.java`
- `services/hyrrapp-jobs-service/src/test/java/com/hyrrapp/jobs/outbox/JobSearchOutboxTransactionAtomicityTest.java`

## Improved enterprise service flow

**Target work:** Own job lifecycle and publication; preserve eligibility/moderation rules, versioned APIs and search/event consistency.

```mermaid
flowchart LR
    User[Public client or trusted caller] --> Edge[Gateway route + correlation]
    Edge --> Auth[Authenticated service identity]
    Auth --> Scope[Resource, role and tenant authorization]
    Scope --> Contract[Validated, versioned request]
    Contract --> Domain[Idempotent hyrrapp-jobs-service operation]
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

**Target focus:** Own job lifecycle and publication; preserve eligibility/moderation rules, versioned APIs and search/event consistency.

