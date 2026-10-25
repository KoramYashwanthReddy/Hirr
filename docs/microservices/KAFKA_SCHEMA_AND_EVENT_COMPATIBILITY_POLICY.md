# KAFKA SCHEMA & EVENT COMPATIBILITY POLICY

## Module 20: CloudEvents Contract Evolution & Backward Compatibility

---

## 1. Envelope Standard

All messages adhere to CloudEvents v1.0 specifications via `com.hyrrapp.common.event.EventEnvelope<T>`:
* Required attributes: `eventId`, `eventType`, `eventVersion`, `occurredAt`, `aggregateType`, `aggregateId`, `tenantId`.

---

## 2. Compatibility Rules

1. **Additive Changes:** New optional fields with default values are permitted within the same schema version (`eventVersion = 1`).
2. **No Field Deletions:** Existing fields must not be renamed or removed within the same major version.
3. **Breaking Changes:** Require incrementing `eventVersion` or deploying a new versioned topic (`.v2`).
4. **Consumer Lenience:** Consumers must configure `@JsonIgnoreProperties(ignoreUnknown = true)` to tolerate newer additive fields.\n