# Rate Limit Observability, Telemetry & Alerts

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal SRE & Telemetry Architect  
**Status:** ACTIVE  
**Metrics System:** Micrometer, Prometheus, OpenTelemetry

---

## 1. Metrics Specification

Rate-limiting operations at the gateway export production-grade metrics via Micrometer to Prometheus and OpenTelemetry collectors.

### 1.1 Metric Inventory
| Metric Name | Type | Description | Dimension Tags |
|---|---|---|---|
| `hyrrapp.gateway.ratelimit.requests.total` | Counter | Total requests evaluated by the edge rate limiter | `tier` (auth, search, upload, admin, standard, exempted), `outcome` (allowed, rejected) |
| `hyrrapp.gateway.ratelimit.degraded.total` | Counter | Total times rate limiting fell back to in-memory degraded mode | `tier`, `reason` (redis_unavailable, redis_not_configured) |
| `hyrrapp.gateway.ratelimit.evaluation.seconds` | Timer | Latency distribution of rate-limiting evaluations (Lua script or local) | `tier`, `status` (success, failure) |
| `hyrrapp.gateway.ratelimit.local.buckets` | Gauge | Number of active in-memory buckets in `BoundedLocalRateLimiter` | `limiter` ("gateway_local") |

### 1.2 Strict Cardinality Rules
To protect Prometheus and OpenTelemetry from metric cardinality explosion and memory exhaustion:
- **FORBIDDEN TAGS:** User IDs, IP addresses, JWT tokens, tenant IDs, email addresses, request URIs, query strings, and correlation IDs are **STRICTLY PROHIBITED** as metric tags.
- **PERMITTED TAGS:** Only bounded enum-like strings are allowed: `tier` (5 values), `outcome` (2 values), `reason` (2 values). Maximum dimension cardinality across all metrics is strictly bounded to < 30 time-series.

---

## 2. Structured Operational Logging

Operational events are emitted with structured JSON context via SLF4J / Logback:

### 2.1 Edge Throttling Event (WARN)
Emitted when a caller exceeds their quota:
```json
{
  "timestamp": "2026-10-24T14:15:30.125Z",
  "level": "WARN",
  "logger": "com.hyrrapp.gateway.ratelimit.GatewayRateLimiter",
  "message": "Edge rate limit EXCEEDED for key [hirr:rate:edge:auth:ip:198.51.100.20] on path: /api/auth/login (tier: auth, limit: 10/60s, retryAfter: 60s)",
  "tier": "auth",
  "limit": 10,
  "retryAfter": 60,
  "path": "/api/auth/login"
}
```

### 2.2 Degraded Mode Transition Event (WARN / ERROR)
Emitted when Redis connection fails and degraded mode is triggered:
```json
{
  "timestamp": "2026-10-24T14:15:32.400Z",
  "level": "WARN",
  "logger": "com.hyrrapp.gateway.ratelimit.DefaultRedisRateLimitOperations",
  "message": "Redis rate limit operation failed for key [hirr:rate:edge:standard:ip:10.0.0.1]. Falling back to degraded local limiter. Error: RedisConnectionFailureException",
  "key": "hirr:rate:edge:standard:ip:10.0.0.1",
  "tier": "standard"
}
```

---

## 3. Recommended Prometheus Alerting Rules

```yaml
groups:
  - name: hyrrapp-gateway-ratelimit-alerts
    rules:
      - alert: HighRateLimitRejections
        expr: sum(rate(hyrrapp_gateway_ratelimit_requests_total{outcome="rejected"}[5m])) > 100
        for: 2m
        labels:
          severity: warning
        annotations:
          summary: "Abnormal spike in HTTP 429 rate-limit rejections on gateway"
          description: "Rejection rate is {{ $value }} req/s over the last 5 minutes. Check for potential DDoS or scraping."

      - alert: AuthBruteForceDetected
        expr: sum(rate(hyrrapp_gateway_ratelimit_requests_total{tier="auth", outcome="rejected"}[2m])) > 20
        for: 1m
        labels:
          severity: critical
        annotations:
          summary: "Authentication endpoint brute-force attack detected"
          description: "Auth tier rate-limit rejections exceeded 20/s. Potential credential stuffing in progress."

      - alert: RedisRateLimitDegradedModeActive
        expr: sum(rate(hyrrapp_gateway_ratelimit_degraded_total[2m])) > 0
        for: 1m
        labels:
          severity: critical
        annotations:
          summary: "Gateway rate limiting is running in DEGRADED mode"
          description: "Redis is unavailable. Sensitive routes are failing closed, standard routes using in-memory local fallback."
```
