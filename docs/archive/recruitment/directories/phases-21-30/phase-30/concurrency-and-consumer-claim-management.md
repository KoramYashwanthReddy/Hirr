# Module 30 — Concurrency & Consumer Claim Management

## 1. Concurrency Challenges Across Clustered Nodes

When multiple backend application instances run concurrently:
- Multiple consumers may ingest the same message or duplicate partition messages simultaneously.
- Without distributed claiming, two workers could concurrently modify the same candidate application or send duplicate offer acceptance emails.

---

## 2. Time-Bounded Leases & Worker Fencing

HirrApp avoids external distributed lock managers (e.g. ZooKeeper) by utilizing PostgreSQL ACID transactional leases directly on `outbox_consumer_inbox`:

1. **Lease Duration**: Configured to 5 minutes by default (`Duration.ofMinutes(5)`).
2. **Claim Acquisition**:
   - Setting `status = 'PROCESSING'`
   - Setting `processing_started_at = now()`
   - Setting `lease_until = now() + 5 minutes`
3. **Worker Fencing**:
   - If Worker A holds an active lease (`lease_until > now()`), any attempt by Worker B to process the identical event is rejected with `CONCURRENT_PROCESSING_ACTIVE`.
   - Worker B skips execution and allows Worker A to finish.

---

## 3. Stale Lease Recovery Sweeps

If Worker A crashes (OOM, network disconnect, SIGKILL) while processing an event, the lease remains set in PostgreSQL. HirrApp provides automated and on-demand recovery sweeps:

```java
@Transactional(propagation = Propagation.REQUIRES_NEW)
public int recoverStaleProcessingClaims(Duration leaseDuration) {
    LocalDateTime now = LocalDateTime.now();
    List<ConsumerInboxEntity> stale = consumerInboxRepository
            .findByStatusAndLeaseUntilBefore(ConsumerInboxStatus.PROCESSING.name(), now);

    int count = 0;
    for (ConsumerInboxEntity record : stale) {
        record.setStatus(ConsumerInboxStatus.RETRY_PENDING.name());
        record.setLeaseUntil(null);
        consumerInboxRepository.save(record);
        count++;
    }
    return count;
}
```

- Any record where `status = 'PROCESSING'` and `lease_until < now` is reset to `RETRY_PENDING`.
- Surviving worker nodes re-claim the event and resume processing automatically.
