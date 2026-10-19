# Module 53: Revenue Movements & Historical Metric Snapshots Specification

## 1. Revenue Movements Engine

The revenue movements engine classifies changes in recurring revenue commitments over specified reporting periods (`current_month`, `last_month`, `last_30_days`, `last_7_days`, `today`, or custom date bounds):

### 1.1 Net New MRR Formula
$$\text{Net New MRR} = \text{New MRR} + \text{Expansion MRR} - \text{Contraction MRR} - \text{Churned MRR}$$

### 1.2 Movement Categories

| Movement Type | Classification Rule | Source Records |
|---|---|---|
| **New MRR** | Subscriptions created during the reporting period (`createdAt` $\in [T_{\text{start}}, T_{\text{end}}]$). | `billing_subscriptions.created_at` |
| **Expansion MRR** | Tier upgrades, seats added, or recurring add-on increments from existing customers. | Plan upgrade audit logs / version history |
| **Contraction MRR** | Tier downgrades, seat reductions, or add-on removals from continuing customers. | Plan downgrade audit logs |
| **Churned MRR** | Subscriptions that were canceled or expired during the reporting period (`updatedAt` $\in [T_{\text{start}}, T_{\text{end}}]$ with status `CANCELED` or `EXPIRED`). | `billing_subscriptions.updated_at` |

---

## 2. Historical Revenue Metric Snapshots

### 2.1 Storage Model
Historical snapshots are persisted in the `billing_revenue_snapshots` table with a composite unique constraint:
`CONSTRAINT uq_billing_rev_snapshot UNIQUE (snapshot_date, period_type, currency)`

### 2.2 Snapshot Fields
- `snapshot_date`: Target cutoff date.
- `period_type`: Aggregation horizon (`DAILY`, `MONTHLY`, `QUARTERLY`, `ANNUAL`).
- `currency`: Isolated currency code (`INR`, `USD`, `EUR`, `GBP`).
- `mrr`: Normalized Monthly Recurring Revenue at cutoff.
- `arr`: Annualized Recurring Revenue ($\text{MRR} \times 12$).
- `new_mrr`, `expansion_mrr`, `contraction_mrr`, `churned_mrr`, `net_new_mrr`: Period movements.
- `active_subscriptions_count`: Eligible active subscription volume.
- `active_accounts_count`: Distinct active billing account volume.
- `arpa`: Average revenue per billing account.
- `data_completeness`: `COMPLETE`, `ESTIMATED`, or `PARTIAL`.
- `calculation_version`: Engine version (`v1`).

### 2.3 Idempotency and Deduplication
Generating a snapshot for an existing `(snapshot_date, period_type, currency)` tuple performs an idempotent update rather than failing with duplicate key errors, ensuring scheduled batch runners can safely retry without manual cleanup.
