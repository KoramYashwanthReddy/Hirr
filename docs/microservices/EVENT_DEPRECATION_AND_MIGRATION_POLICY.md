# Event Deprecation & Migration Policy

### 1. Deprecation Lifecycle
Events and schema versions transition through four defined states:
```
[ACTIVE] -> [DEPRECATED] -> [SUNSET] -> [RETIRED]
```
1. **ACTIVE:** Fully supported canonical event contract.
2. **DEPRECATED:** A new canonical event type or version exists. Marked in `DomainEventCatalog` with `EventContractStatus.DEPRECATED`. Emits logging warning.
3. **SUNSET:** Deprecated event receives no new features. Consumers must migrate within a 90-day grace period.
4. **RETIRED:** Traffic discontinued. Consumer handlers removed.

### 2. Dual-Writing Migration Protocol
When migrating from legacy event types (e.g., `job_posting_published` -> `job.published`):
1. **Phase 1 (Dual Publish):** Outbox relay publishes both old and new event types to Kafka topics.
2. **Phase 2 (Consumer Migration):** Consumers are upgraded to listen to the new canonical topic and event type.
3. **Phase 3 (Deprecation Verification):** Monitor metrics to confirm zero traffic on the legacy event type.
4. **Phase 4 (Legacy Decommission):** Stop emitting legacy event; mark as RETIRED in the catalog.\n