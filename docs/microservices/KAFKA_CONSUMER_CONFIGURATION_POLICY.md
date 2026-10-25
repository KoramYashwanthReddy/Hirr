# KAFKA CONSUMER CONFIGURATION POLICY

## Module 20: Consumer Group Conventions & At-Least-Once Delivery

---

## 1. Consumer Settings Standard

| Configuration Key | Governed Value | Production Justification |
| :--- | :--- | :--- |
| `enable.auto.commit` | `false` | Strictly disabled; offsets must be committed only after processing success |
| `auto.offset.reset` | `earliest` | Prevents event loss on consumer group initialization |
| `max.poll.records` | `100` | Bounded batch size preventing long GC pauses |
| `max.poll.interval.ms` | `300000` (5 mins)| Max time between polls before broker triggers group rebalance |
| `session.timeout.ms` | `45000` (45s) | Heartbeat timeout for dead consumer detection |
| `heartbeat.interval.ms` | `15000` (15s) | Periodic consumer liveness signal |
| `key.deserializer` | `StringDeserializer` | UTF-8 string deserializer |
| `value.deserializer` | `StringDeserializer` | UTF-8 string deserializer |

---

## 2. Consumer Group Naming Convention

Consumer group IDs must follow the format:
```
hyrrapp-<service>-<topic-short-name>-cg
```
*Example:* `hyrrapp-notification-job-lifecycle-cg`

Independent services must NEVER share consumer group IDs when both require independent delivery of the same event stream.\n