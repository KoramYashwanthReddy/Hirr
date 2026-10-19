# HirrApp Module 43: Tamper Evidence & Cryptographic Hash Chain Engine

## 1. Threat Model & Design Goals

### Threat Model
1. **Malicious Actor / Rogue Operator**: Attempts to modify historical audit records (e.g., changing refund amounts, erasing unauthorized actions, altering payment timestamps) via direct SQL or compromised application endpoints.
2. **Record Deletion**: Deleting individual audit rows to conceal fraudulent activity.
3. **Record Insertion / Reordering**: Inserting retroactive audit records to fake administrative approval.

### Protections Provided
* **Partitioned SHA-256 Hash Chaining**: Each audit entry links to its predecessor in the same partition (`tenantId` or `GLOBAL`) via `previousHash`. The record's `integrityHash` is computed over its canonical payload concatenated with `previousHash`.
* **Immutability Barriers**: JPA `@PreUpdate` and `@PreRemove` lifecycle callbacks reject write/delete operations at the ORM layer.
* **Deterministic Verification Engine**: Verifies record integrity on demand, identifying exact payload alterations, sequence gaps, or broken previous hash links.

---

## 2. Canonical Serialization & Hash Computation

The integrity hash $H_n$ for record $n$ is computed as:

$$H_n = \text{SHA-256}(E_n \parallel H_{n-1})$$

Where $E_n$ is the canonical string concatenation:
```
eventId|action|actorEmail|billingAccountId|targetEntity|targetEntityId|outcome|safeSummary|createdAt
```

And $H_{n-1}$ is `previousHash`. For the genesis record of a partition ($n=1$), $H_0 = \text{"GENESIS"}$.

```java
public String calculateRecordHash(BillingAuditLogEntity entity, String previousHash) {
    String canonical = String.format("%s|%s|%s|%s|%s|%s|%s|%s|%s|%s",
            entity.getEventId() != null ? entity.getEventId() : "",
            entity.getAction() != null ? entity.getAction() : "",
            entity.getActorEmail() != null ? entity.getActorEmail() : "",
            entity.getBillingAccountId() != null ? entity.getBillingAccountId().toString() : "",
            entity.getTargetEntity() != null ? entity.getTargetEntity() : "",
            entity.getTargetEntityId() != null ? entity.getTargetEntityId() : "",
            entity.getOutcome() != null ? entity.getOutcome() : "",
            entity.getSafeSummary() != null ? entity.getSafeSummary() : "",
            entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : "",
            previousHash != null ? previousHash : "GENESIS"
    );
    return computeSha256(canonical);
}
```

---

## 3. Concurrency & Partitioning Strategy

* Instead of a single global chain that would cause database contention across high-volume multi-tenant writes, chains are partitioned by `partitionKey` (e.g., `tenantId` or account ID).
* If `tenantId` is absent (such as for platform-wide administrative actions), a fallback partition `GLOBAL` is used.
* Sequence numbers increment monotonically within each partition, preventing concurrent insertion conflicts between distinct tenants.

---

## 4. Verification & Incident Generation

When `verifyPartitionChain(partitionKey, fromSeq, toSeq)` is triggered:
1. Records are retrieved in ascending order of `chainSequence`.
2. For each record:
   - Validates that `previousHash` matches the prior record's `integrityHash`.
   - Recomputes the expected `integrityHash` from canonical fields and compares it against the stored value.
3. If an anomaly is detected:
   - Records the violation with failure type (`PAYLOAD_TAMPERING`, `CHAIN_BREAK`, or `SEQUENCE_GAP`).
   - Logs an immediate `ERROR` level security alert.
   - Persists a durable `BillingAuditIntegrityRunEntity` with status `TAMPERING_DETECTED` and detailed violation logs.
   - **Critical Rule**: Verification *never* silently heals or rewrites the hash chain. All historical evidence is preserved for security investigation.
