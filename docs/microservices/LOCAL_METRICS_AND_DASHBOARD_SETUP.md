# LOCAL METRICS AND DASHBOARD SETUP
## Local Verification, Prometheus Scrape Config, and Grafana Visualization

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### 1. Prometheus Scrape Configuration
To scrape HirrApp metrics locally without touching protected production infrastructure, add the following job to `prometheus.yml`:

```yaml
scrape_configs:
  - job_name: 'hirrapp-service'
    metrics_path: '/actuator/metrics'
    scrape_interval: 10s
    scrape_timeout: 5s
    static_configs:
      - targets: ['localhost:8080']
    basic_auth:
      username: 'admin@hyrrapp.com'
      password: '${ADMIN_PASSWORD}'
```

*Note on Prometheus Formatter:* When using Prometheus scrape format (`/actuator/prometheus`), metrics are scraped as standard OpenMetrics plaintext.

---

### 2. Local Verification Commands

```powershell
# 1. Verify Public Liveness Probe
curl -s http://localhost:8080/actuator/health/liveness | jq .

# 2. Verify Public Readiness Probe
curl -s http://localhost:8080/actuator/health/readiness | jq .

# 3. Verify Basic Health Summary (Public)
curl -s http://localhost:8080/actuator/health | jq .

# 4. Verify Metric Endpoint (Authenticated)
curl -s -u admin@hyrrapp.com:password http://localhost:8080/actuator/metrics | jq .

# 5. Inspect HTTP Request Metrics
curl -s -u admin@hyrrapp.com:password http://localhost:8080/actuator/metrics/hyrrapp.http.requests.total | jq .

# 6. Inspect Database Connection Pool Utilization (Zero-SQL)
curl -s -u admin@hyrrapp.com:password http://localhost:8080/actuator/metrics/hyrrapp.db.pool.utilization.percent | jq .
```

---

### 3. Grafana Dashboard Panels
The dashboard definition in `dashboards/hyrrapp-observability-dashboard.json` features:
1. **Critical User Journey SLO Burn Rates:** PromQL gauge tracking 14.4x (fast burn) and 6.0x (slow burn) rates.
2. **HTTP Request Throughput & Errors:** Stacked rate graph of 2xx, 4xx, and 5xx responses.
3. **P95 / P99 Latency Heatmaps:** Latency distribution for `/api/auth/login`, `/api/jobs/search`, and `/api/applications/submit`.
4. **Database Pool Saturation:** Active vs Idle vs Pending connections in HikariCP.
5. **Kafka Outbox Backlog & Lag:** Pending outbox event count and oldest event age in seconds.
6. **Kafka Consumer DLQ Quarantine:** Counter tracking dead letter handoffs.
