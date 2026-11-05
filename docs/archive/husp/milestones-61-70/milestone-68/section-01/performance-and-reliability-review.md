# Module 68: Candidate Match Explanation — Performance & Reliability Review

## 1. Performance SLAs & Benchmarks

The Match Explanation and Scoring subsystem operates on the critical path of recruiter workflows and candidate evaluation.

### Production SLAs
| Operation | Target p95 Latency | Target p99 Latency | Max Candidates / Batch |
| :--- | :--- | :--- | :--- |
| Single Candidate Evaluation (`/evaluate`) | **< 8 ms** | **< 15 ms** | 1 |
| Candidate Comparison (`/compare`) | **< 20 ms** | **< 35 ms** | 5 |
| Batch Evaluation (`/batch`) | **< 75 ms** | **< 120 ms** | 50 |
| Config Retrieval (`/config`) | **< 2 ms** | **< 5 ms** | N/A |

---

## 2. Computational Complexity & Algorithmic Efficiency

1. **Pure In-Memory Evaluation**:
   `MatchExplanationScoringEngine` executes exclusively in CPU registers and L1/L2 cache without intermediate database queries or remote RPC calls.
2. **Algorithmic Complexity**:
   - Evidence normalization: $O(R)$ where $R$ is the total count of required and preferred criteria on the requisition (typically $R \le 30$).
   - Dimension score calculation: $O(D)$ where $D = 5$ dimensions.
   - Batch evaluation of $K$ candidates: $O(K \times R) + O(K \log K)$ for sorting.
   - For $K = 50, R = 30$, total operations are $\approx 1,500$ iterations, completing in under $10$ ms on standard server hardware.
3. **Memory Footprint**:
   - Zero state retention: all DTOs and intermediate lists are short-lived, allocated on the young generation (Eden space), and collected in minor GC cycles.
   - No ThreadLocal leaks or static collection accumulation.

---

## 3. Reliability & Thread Safety

- **Stateless Architecture**: `MatchExplanationScoringEngine` is a Spring `@Component` with no mutable instance variables. Multiple concurrent HTTP threads execute methods simultaneously without synchronization locks.
- **Fail-Safe Fallbacks**: If an auxiliary qualification or skill record has missing or unparseable fields, the engine gracefully maps it to `INSUFFICIENT_INFORMATION` or `UNVERIFIED` rather than throwing unhandled exceptions.

