# BULKHEAD AND CAPACITY ISOLATION POLICY
## Concurrency Bounding, Resource Isolation, and Thread Starvation Prevention

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Status:** PASS  

---

## 1. Bulkhead Architecture Rationale

When a downstream service degrades or responds slowly, callers accumulate in-flight requests waiting for responses. Without isolation, these pending requests consume all available threads in the calling service's web container (Tomcat/Netty worker pool), causing the entire calling service to become unresponsive to other healthy workloads.

HirrApp implements **Semaphore Bulkheads** at the communication layer:
- **Low Overhead:** Zero additional thread-context switching or thread lifecycle overhead compared to ThreadPool bulkheads.
- **Direct Concurrency Limit:** Limits simultaneous in-flight HTTP requests to a specific downstream service.
- **Bounded Wait Queue:** Permitted wait time is tightly capped (default 250ms); once exceeded, the request is immediately rejected with `BulkheadFullException`.

---

## 2. Bulkhead Allocation Matrix

| Downstream Target | Max Concurrent Calls | Max Wait Duration | Rejection Action | Rationale |
|---|---|---|---|---|
| **job-service** | 50 | 250 ms | `BulkheadFullException` -> 503 | Core read/write path; high baseline capacity |
| **company-service** | 30 | 250 ms | `BulkheadFullException` -> 503 | Medium traffic volume |
| **application-service** | 30 | 250 ms | `BulkheadFullException` -> 503 | High business criticality |
| **interview-service** | 25 | 250 ms | `BulkheadFullException` -> 503 | Moderate traffic volume |
| **recommendation-service** | 15 | 100 ms | Degraded Fallback / Empty list | Computationally heavy; non-critical path |
| **search-service** | 20 | 150 ms | Fallback to DB or 503 | Bounded to protect search cluster |
| **billing-service** | 15 | 500 ms | `BulkheadFullException` -> 503 | Strict capacity to protect payment gateway |
| **notification-service** | 20 | 100 ms | Defer to Outbox | Asynchronous delivery can be deferred |

---

## 3. Metric Instrumentation

Bulkhead saturation events are instrumented in Micrometer:
- `internal.bulkhead.rejections`: Counter tagged with `caller` and `target_service` recording rejected requests.
- `bulkhead.available_permits`: Gauge tracking instantaneous available permits per service.
