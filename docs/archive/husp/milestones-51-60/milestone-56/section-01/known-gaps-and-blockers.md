# Module 56 — Known Gaps, Blockers, and Residual Privacy Risks

## 1. Known Analytics Limitations

1. **Client-Side Event Delivery Reliability**:
   - Interaction events (`SEARCH_RESULT_SELECTED`) rely on asynchronous client fetch requests. In scenarios where a user rapidly navigates away or loses network connectivity, interaction events may occasionally be dropped.
   - *Design Choice*: Preferable to dropping events than blocking client navigation or using aggressive tracking beacons.
2. **Session Masking Collision Probability**:
   - One-way session hashing (`Integer.toHexString(sessionRef.hashCode())`) is compact and non-reversible, but carries a theoretical hash collision possibility across millions of sessions.
   - *Impact*: Negligible for high-level aggregate refinement analysis.
3. **Absence of Dedicated Analytics OLAP Warehouse**:
   - Analytics events are currently stored in PostgreSQL. While properly indexed and bounded by 90-day retention, scaling to tens of millions of monthly events will eventually require an asynchronous Kafka topic exporting to an OLAP store (e.g. ClickHouse or BigQuery).
   - *Current Mitigation*: Bounded indexes and automated 90-day retention pruning prevent table bloat.

---

## 2. Blockers and Environmental Constraints
- **Multi-Tenant Cross-Company Benchmarking**: Industry-wide anonymized search benchmarks (e.g. comparing Company A's zero-result rate to industry averages) are deferred until formal legal and customer consent frameworks are established.

