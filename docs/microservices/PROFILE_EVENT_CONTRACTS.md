# PROFILE EVENT CONTRACT SPECIFICATION

**Service:** `hyrrapp-profile-service`
**Topic:** `profile.events.v1`

---

## 1. Domain Event Types

| Event Type | Trigger | Payload Summary | Consumers |
|:---|:---|:---|:---|
| `PROFILE_CREATED` | Initial profile provisioning | `userId`, `city`, `state`, `country`, `timestamp` | Search, Recommendations |
| `PROFILE_UPDATED` | Intro / about / preferences update | `userId`, `headline`, `industry`, `timestamp` | Search, Recommendations |
| `SKILL_ADDED` | Candidate adds technical skill | `userId`, `skillName`, `proficiencyLevel` | Matching Engine |
| `VISIBILITY_CHANGED`| Candidate updates privacy flag | `userId`, `publicVisibility` | Search (indexing / de-indexing)|

---

## 2. Outbox Reliability Pattern

Profile events are recorded transactionally into `profile_audit_events` or the transactional outbox table within the same database transaction, ensuring atomicity and zero phantom events.\n