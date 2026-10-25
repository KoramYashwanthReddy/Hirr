# KAFKA PRODUCER CONFIGURATION POLICY

## Module 20: Standardized Producer Durability & Performance Settings

---

## 1. Producer Settings Standard

| Configuration Key | Governed Value | Production Justification |
| :--- | :--- | :--- |
| `acks` | `all` (`-1`) | Requires confirmation from all in-sync replicas before acknowledgement |
| `enable.idempotence` | `true` | Prevents broker-side message duplication during transient producer retries |
| `retries` | `10` | Bounded retries for transient broker/network anomalies |
| `max.in.flight.requests.per.connection` | `5` | Maximum supported with idempotence enabled to preserve strict partition ordering |
| `delivery.timeout.ms` | `120000` (2 mins) | Upper bound for complete produce request pipeline |
| `request.timeout.ms` | `30000` (30s) | Bounded socket request timeout |
| `linger.ms` | `20` | Bounded batch delay to improve throughput and compression |
| `batch.size` | `32768` (32 KB) | High-throughput batching window |
| `compression.type` | `snappy` | Low-CPU, high-throughput payload compression |
| `buffer.memory` | `33554432` (32 MB)| Bounded memory pool for unsent producer buffers |
| `key.serializer` | `StringSerializer` | Standard UTF-8 string serializer for partition keys |
| `value.serializer` | `StringSerializer` | Standard UTF-8 string serializer for CloudEvents JSON payloads |

---

## 2. Dual-Write Elimination

Producers in HirrApp do NOT send directly to Kafka inside database business methods. All events are written to PostgreSQL `outbox_events` table (Module 18) and published via `ReliableOutboxEventPublisher` (Module 19), eliminating dual-write failure modes.\n