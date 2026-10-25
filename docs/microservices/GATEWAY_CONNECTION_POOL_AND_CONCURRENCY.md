# Gateway Connection Pool & Concurrency Management

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal Platform Architect & Performance Engineer  
**Status:** ACTIVE  
**Enforcement Component:** `hyrrapp-gateway` (`GatewayConcurrencyManager`)

---

## 1. Bulkhead Architecture & Outbound Concurrency Bounds

To prevent slow or degraded downstream microservices from consuming all gateway resources, HirrApp implements a dual-tier bulkhead pattern:

```
[Inbound Traffic]
        |
        v
[Total Gateway Concurrency Guard] (Max: 200 active permits)
        |
        v
[Per-Target Service Concurrency Guard] (Max: 50 active permits per target)
        |
        +---> Target: 'core' (max 50)
        +---> Target: 'billing' (max 50)
        +---> Target: 'notification' (max 50)
        +---> Target: 'jobs' (max 50)
        v
[Outbound RestClient Forwarding]
```

### 1.1 Configured Concurrency Limits (`hyrrapp.gateway.concurrency.*`)
- **`maxTotalConcurrentRequests` (Default: 200):** Global ceiling for concurrent outbound requests from the API gateway across all destinations.
- **`maxConcurrentRequestsPerTarget` (Default: 50):** Maximum concurrent requests allowed to any individual downstream service (e.g. `core`, `billing`).
- **`acquisitionTimeoutMs` (Default: 1,000 ms):** Maximum time a request thread is allowed to wait to acquire a concurrency permit before triggering fast failure.

---

## 2. Capacity Exhaustion & HTTP 503 Rejection

When downstream latency spikes cause concurrency to saturate (e.g. all 50 permits for `core` are occupied and the 1,000 ms acquisition window expires):
1. The gateway rejects the request with **`HTTP 503 Service Unavailable`**.
2. An RFC-compliant **`Retry-After: 2`** header is returned to throttle client retries.
3. The response payload uses HirrApp's standardized `GatewayErrorResponse`:

```json
{
  "timestamp": "2026-10-24T14:27:41.010Z",
  "status": 503,
  "error": "Service Unavailable",
  "code": "GATEWAY_CAPACITY_EXHAUSTED",
  "message": "Gateway concurrency capacity exhausted for target: core",
  "path": "/api/auth/login",
  "correlationId": "req_concurrency_guard_001"
}
```

---

## 3. Leak-Free Lifecycle & Resource Release

The permit mechanism is strictly governed by `AutoCloseable`:
- Permits are acquired immediately prior to forwarding.
- Permits are released inside a mandatory `finally` block:
  ```java
  GatewayConcurrencyManager.Permit permit = concurrencyManager.acquirePermit(route.getTarget());
  try {
      return forwardingService.forward(...);
  } finally {
      if (permit != null) {
          permit.close(); // Releases both target and total semaphores
      }
  }
  ```
- Guaranteed release occurs across:
  1. Successful responses (`2xx`).
  2. Business error responses (`4xx`).
  3. Upstream service timeouts (`504`).
  4. Connection failures (`502`).
  5. Abrupt client TCP disconnections.
