# HUSP Module 53 — Contract Migration Strategy

## 1. Migration Strategy Principles

When an incompatible breaking change is unavoidable, HUSP employs a **Staged Phased Migration Strategy** (Expand and Contract pattern) to guarantee continuous availability and prevent breaking consumers.

---

## 2. The Expand and Contract Migration Pattern

```
Phase 1: EXPAND
+-------------------------------------------------------------------+
| - Deploy new optional fields or versioned endpoint (/v2)         |
| - Producers begin dual-writing or consumer supports both schemas   |
| - Mark older contract as DEPRECATED                               |
+-------------------------------------------------------------------+
                                  |
                                  v
Phase 2: MIGRATE CONSUMERS
+-------------------------------------------------------------------+
| - Update frontend clients and downstream consumers to new schema  |
| - Verify zero traffic to deprecated fields via audit metrics       |
+-------------------------------------------------------------------+
                                  |
                                  v
Phase 3: CONTRACT (RETIREMENT)
+-------------------------------------------------------------------+
| - Remove deprecated contract after deprecation window expires      |
| - Decommission legacy endpoints / topics                           |
+-------------------------------------------------------------------+
```

---

## 3. Real Migration Scenario: Event Schema Evolution (v1 to v2)

### Context:
Upstream domain services (`hyrrapp-jobs-service`) introduce structured compensation attributes (`salaryMin`, `salaryMax`, `currency`) in job events.

### Step-by-Step Migration Plan:
1. **Consumer Preparation (Module 53)**:
   - `SearchIngestionWorker` is updated to accept both schema version 1 and 2.
   - If version 2 arrives, `SearchIngestionWorker` parses both legacy `department` and new compensation attributes.
   - If version 1 arrives, compensation defaults to null without error.
2. **Producer Rollout**:
   - Upstream services begin emitting events with `X-Schema-Version: 2` and new payload fields.
   - Older events in Kafka retention partitions (version 1) continue to be consumed without failure during replay.
3. **Verification**:
   - `SearchContractCompatibilityTest.testEventSchemaEvolution_SupportedVersions()` verifies version 2 processing.
4. **Rollback Safety**:
   - If upstream producer rolls back to version 1, `SearchIngestionWorker` seamlessly continues processing version 1 events.

---

## 4. Rollback and Disaster Recovery Compatibility

- All contract migrations must be reversible without data corruption.
- In the event of a rollback, old application pods must be able to read events written during the migration window.
- The use of `FAIL_ON_UNKNOWN_PROPERTIES = false` ensures that rolling back an application version while Kafka topics contain version 2 payloads will not trigger poison-pill crashes.

