# Module 36 — Consumer Backpressure & Overload Protection

## 1. Overview

In asynchronous event processing, consumer overload can destabilize shared infrastructure, causing database connection pool exhaustion, Redis buffer bloat, and thread starvation. Module 36 introduces adaptive backpressure and manual circuit breaker controls to protect the platform.

---

## 2. In-Flight Tracking & Saturation Metrics

The backpressure engine continuously tracks:
- `globalInFlightCount`: Total concurrent worker threads actively executing event handlers across the node.
- `consumerInFlightMap`: Per-consumer group active message counters (e.g. `notifications`, `automation_rules`, `billing_sync`).
- `maxConcurrencyLimit`: Dynamically tuneable ceiling (default: 200).
- `loadFactor`: Current saturation ratio $\frac{InFlight}{MaxLimit}$.

When `loadFactor` $\ge 0.85$ (85% capacity), the system engages throttling, causing outbox poller threads to yield and defer claiming new batches.

---

## 3. Dependency Probes & Circuit Breakers

Module 36 evaluates health probes for core infrastructure dependencies before worker processing:
1. **PostgreSQL Connection Pool**: Probed via `Connection.isValid(2)`. If connection acquisition fails or times out, all outbox dispatching halts immediately.
2. **Redis Buffer & Lock Health**: Probed via `PING` ping-pong checks.

---

## 4. Operator Pause & Resume Controls

Through the Super Admin interface or REST endpoints (`/backpressure/pause`, `/backpressure/resume`), administrators can instantly suspend message consumption for any specific consumer group (e.g., when SendGrid or Twilio is down) without stopping the whole application.
- When paused, worker threads skip pulling messages for that group.
- All pause/resume actions generate mandatory security audit log records with actor email and justification.

