# Module 30 — Event Envelope & Schema Validation

## 1. CloudEvents 1.0 Compliance & Canonical Envelope Structure

HirrApp enforces strict adherence to CloudEvents 1.0 JSON-compatible event envelopes across all recruitment inter-service communications. The canonical envelope class `com.hyrrapp.common.event.EventEnvelope<T>` encapsulates every domain event.

### Envelope Attributes Specification

| Field Name | Type | Constraint | CloudEvents Mapping | Description |
| :--- | :--- | :--- | :--- | :--- |
| `eventId` | `String` | Non-null, UUIDv4 | `id` | Universally unique message identifier for deduplication |
| `eventType` | `String` | Non-null | `type` | Canonical event type identifier (e.g. `JOB_OFFER_ACCEPTED`) |
| `eventVersion` | `int` | `>= 1` | Custom extension | Schema version of the event payload |
| `occurredAt` | `Instant` | Non-null, UTC | `time` | Timestamp when the domain fact occurred |
| `producer` | `String` | Non-null | `source` | Originating domain service or bounded context |
| `tenantId` | `Long` | Nullable (null = global) | Custom extension | Company/Tenant isolation identifier |
| `aggregateType` | `String` | Non-null | Custom extension | Target aggregate type (e.g. `JobApplication`, `JobOffer`) |
| `aggregateId` | `String` | Non-null | `subject` | Aggregate identifier used for Kafka partitioning |
| `correlationId` | `String` | Nullable | Custom extension | Root distributed trace correlation identifier |
| `causationId` | `String` | Nullable | Custom extension | Identifier of the command or parent event |
| `traceId` | `String` | Nullable | `traceparent` | W3C distributed trace context identifier |
| `payload` | `T` (Map) | Non-null | `data` | Domain payload attributes |
| `metadata` | `Map<String, String>` | Nullable | Extensions | Extensible key-value metadata (e.g. `aggregateVersion`) |

---

## 2. Structural & Semantic Validation Pipeline

The `EventSchemaValidator` executes the following pre-flight validation steps before any consumer processing is initiated:

1. **Mandatory Invariants Check**:
   - Rejects null envelopes immediately.
   - Requires non-blank `eventId`, `eventType`, `producer`, `aggregateId`, and `occurredAt`.
   - Requires non-null `payload`.
2. **Canonical Catalog Registration**:
   - Looks up `eventType` in `DomainEventCatalog`.
   - If unmapped, flags as unrecognized and prevents silent misrouting.
   - If marked `DEPRECATED`, logs telemetry warnings for migration tracking.
3. **Schema Major Version Compatibility**:
   - Asserts that envelope `eventVersion` matches the catalog descriptor's major version.
   - Rejects breaking schema discrepancies.
4. **Sensitive Data Leakage Prevention**:
   - Scans payload keys against forbidden sensitive tokens (`password`, `passwordhash`, `secret`, `accesstoken`, `refreshtoken`, `creditcard`, `cvv`, `ssn`, `apikey`, `privatekey`).
   - If sensitive credentials are detected, the event is immediately flagged as invalid to prevent persistence of secrets in logs and inbox records.

---

## 3. CloudEvents JSON Representation Example

```json
{
  "id": "c7a8b920-56d1-4e89-9a1b-3f4e5d6c7b8a",
  "source": "hyrrapp-job-offer-service",
  "specversion": "1.0",
  "type": "JOB_OFFER_ACCEPTED",
  "time": "2026-10-29T03:48:05.531Z",
  "datacontenttype": "application/json",
  "tenantid": "500",
  "subject": "1001",
  "traceparent": "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
  "data": {
    "applicationId": 1001,
    "candidateId": 2002,
    "offerId": 3003,
    "offerVersion": 1,
    "acceptedAt": "2026-10-29T03:48:05.520Z"
  },
  "extensions": {
    "aggregateType": "JobApplication",
    "aggregateVersion": "2",
    "correlationId": "corr-8899-aabb"
  }
}
```
