# Event Contract Testing Guide

### 1. Overview
HirrApp uses automated in-memory contract testing via `Module22DomainEventCatalogAndContractTest.java`. This guarantees fast execution in Maven and CI without requiring a live Kafka broker or database connections.

### 2. Running Contract Tests
Execute the contract test suite via Maven wrapper:
```bash
.\mvnw.cmd test -Dtest=Module22DomainEventCatalogAndContractTest
```

### 3. Adding a New Domain Event
To add a new event to HirrApp:
1. Create the strongly typed payload class in `com.hyrrapp.common.event.catalog.payload`.
2. Annotate the payload with `@JsonIgnoreProperties(ignoreUnknown = true)` and `@JsonInclude(JsonInclude.Include.NON_NULL)`.
3. Register the event descriptor in `DomainEventCatalog.java` with its unique `EVT-XXX-NNN` code.
4. Register the Kafka topic in `KafkaTopicRegistry.java` if not already present.
5. Add corresponding producer and consumer contract test cases in `Module22DomainEventCatalogAndContractTest.java`.
6. Run the test suite to verify 100% pass before opening a PR.\n