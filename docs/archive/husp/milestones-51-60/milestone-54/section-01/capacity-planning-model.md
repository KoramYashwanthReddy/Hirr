# HUSP Module 54 — Capacity Planning Model

## 1. Dimensional Planning Inputs

The HUSP capacity model projects infrastructure demands across three operational scenarios based on measured baseline telemetry:

```
[ Input Drivers ]
- Active Candidates: 50,000 (Baseline) -> 250,000 (Growth) -> 1,000,000 (Stress)
- Active Job Postings: 5,000 (Baseline) -> 25,000 (Growth) -> 100,000 (Stress)
- Interactive Search QPS: 25 QPS (Baseline) -> 150 QPS (Growth) -> 600 QPS (Stress)
- Event Ingestion Rate: 5 events/s (Baseline) -> 50 events/s (Growth) -> 250 events/s (Stress)
- Avg Search Document Size: 4 KB (Jobs/Candidates) / 15 KB (Documents)
```

---

## 2. Three-Scenario Planning Model

### Scenario 1: Current Baseline (Measured Reality)
- **Workload**: 25 QPS average, 75 QPS peak.
- **Application Instances**: 2 pods behind load balancer.
- **OpenSearch Capacity**: 3 nodes (2 vCPU, 4GB RAM each). Total disk: ~ 2.5 GB.
- **PostgreSQL Pool Demand**: $2 \text{ pods} \times 10 = 20 \text{ connections}$ (20% of DB limit).
- **Behavior**: Nominal operation. Median latency ~ 18 ms, p95 ~ 110 ms. Bulkhead permits > 80% available.

### Scenario 2: Growth Scenario (Enterprise Expansion — 1 Year)
- **Workload**: 150 QPS average, 350 QPS peak.
- **Application Instances**: 4–5 pods.
- **OpenSearch Capacity**: 3 nodes upgraded to 4 vCPU, 8GB RAM (4GB heap). Total disk: ~ 15 GB.
- **PostgreSQL Pool Demand**: $5 \text{ pods} \times 10 = 50 \text{ connections}$ (50% of DB limit).
- **Behavior**: Requires increasing Kafka partition count from 3 to 6 to enable horizontal consumer scaling across all 5 pods.

### Scenario 3: Stress Scenario (Peak Recruitment Campaign / High Concurrency)
- **Workload**: 600 QPS sustained burst.
- **Application Instances**: 8–10 pods (Approaching the 10-pod database limit).
- **OpenSearch Capacity**: 5 data nodes + 2 dedicated master nodes.
- **PostgreSQL Pool Demand**: $10 \text{ pods} \times 10 = 100 \text{ connections}$ (100% saturation!).
- **Required Action**: Deploy PgBouncer database connection pooling to decouple application instance scaling from PostgreSQL physical connection limits.

---

## 3. Mathematical Resource Sizing Formulas

1. **OpenSearch Disk Sizing**:
   $$\text{Storage Required} = \text{Doc Count} \times \text{Avg Doc Size} \times (1 + \text{Indexing Overhead}) \times (1 + \text{Replicas}) \times 1.3 \text{ (Safety)}$$
   For 250,000 candidates @ 4KB with 1 replica:
   $$\text{Storage} = 250,000 \times 4\text{ KB} \times 1.25 \times 2 \times 1.3 \approx 3.25\text{ GB}$$

2. **Pod Scaling by Concurrency**:
   $$\text{Required Pods} = \frac{\text{Peak QPS} \times \text{Avg Latency (seconds)}}{\text{Max Concurrent Bulkhead per Pod} \times \text{Target Saturation (0.7)}}$$
   For 350 Peak QPS @ 0.05s latency:
   $$\text{Required Pods} = \frac{350 \times 0.05}{50 \times 0.7} = \frac{17.5}{35} = 0.5 \implies \mathbf{2\text{ to }3\text{ pods are sufficient for 350 QPS}}.$$

