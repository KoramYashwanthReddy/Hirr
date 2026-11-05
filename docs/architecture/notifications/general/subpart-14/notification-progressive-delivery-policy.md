# Progressive Delivery Policy & Canary Rollout Framework

## 1. Principles of Progressive Delivery

In HirrApp's microservices architecture, progressive delivery gates high-impact notification features behind deterministic, incremental stages. By validating functional correctness, system telemetry, and tenant experience at each increment, the platform prevents blast-radius propagation of bugs or performance regressions.

---

## 2. Canary Rollout Progression Model

Features classified as `PERCENTAGE_ROLLOUT` follow a standardized 4-stage rollout plan:

```
    [Stage 0: Internal Canary] ──► [Stage 1: 5% Pilot] ──► [Stage 2: 25% Cohort] ──► [Stage 3: 50% Expansion] ──► [Stage 4: 100% GA]
           (0% Global)                   (5% Hash)                 (25% Hash)                   (50% Hash)                 (100% GA)
      Whitelisted Tenants            Selected Tenants          High-volume Sample            All Enterprises            Fully Active
```

### Stage Details

1. **Stage 0 — Internal Whitelist (0% global rollout)**
   - Global rollout is `0%`.
   - Feature is verified exclusively through targeted tenant overrides (`notification_tenant_flag_overrides`) for internal testing tenants (e.g., Tenant `10` internal QA).
   - Telemetry verification: Zero unexpected error logs, zero memory/CPU spikes.
2. **Stage 1 — Canary Pilot (5% cohort)**
   - Global rollout percentage updated to `5%`.
   - Tenants whose deterministic SHA-256 bucket falls between `0` and `4` are enrolled.
   - Soak period: 24 hours minimum.
   - Metric health check: Notification delivery failure rate < 0.1%, latency p99 unchanged.
3. **Stage 2 — Controlled Cohort (25% cohort)**
   - Rollout percentage increased to `25%` (buckets `0` to `24`).
   - Monitored metrics: Throughput, DB query latency, queue depth, downstream provider HTTP response codes.
4. **Stage 3 — Broad Multi-Tenant Exposure (50% cohort)**
   - Rollout percentage increased to `50%`.
   - Ensures balanced distribution across multi-tenant partitions.
5. **Stage 4 — General Availability (100% GA)**
   - Rollout percentage set to `100%` or flag converted to `RELEASE` category with `enabledByDefault = true`.
   - Once stable across 2 release cycles, code gating can be cleaned up in accordance with deprecation policy.

---

## 3. Deterministic Cohort Hashing Specification

To prevent "canary hopping" (tenants switching between enabled and disabled states across requests or server restarts), cohort assignment is strictly deterministic:

$$\text{Cohort Bucket} = \left( \sum_{i=0}^{3} B_i \cdot 256^{3-i} \right) \pmod{100}$$

Where $B_0, B_1, B_2, B_3$ are the first 4 bytes of $\text{SHA-256}(\text{flagKey} + ":" + \text{tenantId})$.

### Properties:
1. **Consistency**: Given the same `flagKey` and `tenantId`, the cohort bucket remains identical indefinitely across all cluster nodes.
2. **Uniform Distribution**: Buckets `0..99` exhibit uniform statistical spread across tenant identifiers.
3. **Monotonic Inclusivity**: A tenant in bucket `15` enabled at `20%` rollout will remain enabled at `25%`, `50%`, and `100%`.
4. **Orthogonality**: Buckets are independent across different flag keys; a tenant in bucket 2 for Flag A may be in bucket 84 for Flag B.

