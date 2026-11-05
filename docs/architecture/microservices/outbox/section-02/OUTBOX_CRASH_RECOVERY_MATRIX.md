# OUTBOX CRASH RECOVERY MATRIX

## Module 19: Failure Windows, Behavioral Guarantees & Recovery Mechanisms

---

| Failure Scenario | Timing / Window | State in Postgres | State in Kafka | Recovery Action & Result |
| :--- | :--- | :--- | :--- | :--- |
| **Scenario A** | Relay crashes after claiming record | `status = PROCESSING`, `claim_until` set | No message sent | Lease expires after 30s. `recoverExpiredClaims()` resets status to `PENDING`. Event is cleanly claimed by peer. |
| **Scenario B** | Kafka broker rejects send | `status = PROCESSING` | Message rejected | Worker catches exception, records failure, increments attempt, reschedules with backoff. |
| **Scenario C** | Relay crashes after Kafka ack before DB outcome record | `status = PROCESSING`, `claim_until` set | Message committed in Kafka | Lease expires. Next worker re-claims and re-sends. **Downstream consumers deduplicate via consumer inbox on stable `eventId` (at-least-once delivery).** |
| **Scenario D** | DB connection drops during outcome record | `status = PROCESSING` | Message committed in Kafka | Handled identically to Scenario C. Re-dispatched upon lease recovery; consumer idempotency prevents duplicate effects. |
| **Scenario E** | Stale worker resumes after lease was stolen by peer | `status = PROCESSING` (new token) | Potentially published | Stale worker's outcome write fails because `claim_token` does not match active lease. Stale worker is fenced. |
| **Scenario F** | Full cluster restart | Various | Messages safe | `recoverExpiredClaims()` reclaims all abandoned `PROCESSING` records on scheduler startup. |\n