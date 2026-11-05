# HirrApp Notification Service — Capacity Planning & Service Level Objectives (SLOs)

## 1. Capacity Planning Methodology & Formulas
The HirrApp notification capacity framework uses evidence-based formulas grounded in active worker concurrency, measured processing times, and arrival rates:

### 1.1 Estimated Processing Capacity
$$\text{Total Processing Capacity} = W_{\text{active}} \times R_{\text{worker}}$$
Where:
- $W_{\text{active}}$ = Active concurrent worker threads (default: 8 per pod).
- $R_{\text{worker}}$ = Average completed notification dispatches per worker per second (measured: 25.0 items/sec).
- *Baseline Pod Capacity*: $8 \times 25.0 = 200.0\text{ items/sec}$.

### 1.2 Estimated Queue Drain Time
$$\text{Queue Drain Time} = \frac{Q_{\text{pending}}}{\max(0.0, R_{\text{processing}} - R_{\text{arrival}})}$$
Where:
- $Q_{\text{pending}}$ = Total backlog depth in queue (`QUEUED` state).
- $R_{\text{processing}}$ = Aggregate processing capacity across all active replicas.
- $R_{\text{arrival}}$ = Ingestion rate of incoming notification creation requests.
- If $R_{\text{arrival}} \ge R_{\text{processing}}$ and $Q_{\text{pending}} > 0$, drain time is **$\infty$** (saturation / backlog explosion).

### 1.3 Cost Per 1,000 Notifications
$$\text{Cost per 1k} = \left(\frac{\text{Total Allocated Notification Operating Cost}}{\text{Delivered Notifications}}\right) \times 1000$$

---

## 2. Performance & Capacity SLOs

| Service Metric / Operation | Measurement Standard | Target SLO | Warning Saturation Threshold | Critical Incident Threshold |
| :--- | :--- | :--- | :--- | :--- |
| **API Ingestion p50 Latency** | Timer (HTTP POST) | $\le 10\text{ ms}$ | $> 25\text{ ms}$ | $> 100\text{ ms}$ |
| **API Ingestion p95 Latency** | Timer (HTTP POST) | $\le 30\text{ ms}$ | $> 75\text{ ms}$ | $> 250\text{ ms}$ |
| **API Ingestion p99 Latency** | Timer (HTTP POST) | $\le 80\text{ ms}$ | $> 150\text{ ms}$ | $> 500\text{ ms}$ |
| **Queue Backlog Age** | DB Timestamp diff | $\le 5\text{ seconds}$ | $> 30\text{ seconds}$ | $> 120\text{ seconds}$ |
| **Queue Drain Time** | Net processing formula | $\le 15\text{ seconds}$ | $> 60\text{ seconds}$ | $\infty$ (arrival > capacity) |
| **Hikari Connection Pool** | Active / Max | $\le 60\%$ | $> 80\%$ | $> 95\%$ |
| **JVM Heap Utilization** | Used / Max | $\le 70\%$ | $> 85\%$ | $> 95\%$ |
| **Delivery Cost per 1k** | FinOps summary | $\le \$1.20 / 1\text{k}$ | $> \$1.50 / 1\text{k}$ | $> \$2.50 / 1\text{k}$ |
| **Error Rate (5xx)** | Failed / Total | $\le 0.05\%$ | $> 0.50\%$ | $> 2.00\%$ |

---

## 3. Growth Scenarios & Forecasting
- **1x Workload (Current Baseline)**: 15 req/sec avg, peak 45 req/sec. Handled by 2 replicas with < 30% CPU.
- **2x Workload (Near-Term Growth)**: 30 req/sec avg, peak 90 req/sec. Sustained by 2–3 replicas; queue drain time < 2 seconds.
- **5x Workload (Enterprise Expansion)**: 75 req/sec avg, peak 225 req/sec. Requires 4–5 replicas; aggregate Hikari pool consumes 40–50 connections (50% of PostgreSQL 100-connection limit).
- **10x Workload (Peak Spike / Promo Campaign)**: 150 req/sec avg, peak 450 req/sec. Clamped at 8–9 replicas by downstream database pool budget. Requires expanding PostgreSQL `max_connections` to 250 or placing PgBouncer in front of the database cluster.

