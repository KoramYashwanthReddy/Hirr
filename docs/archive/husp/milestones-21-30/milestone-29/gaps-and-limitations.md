# HUSP Module 29 — Gaps and Limitations Report

## 1. Intentional Architectural Boundaries

Module 29 is strictly bounded to cross-domain relevance ordering, diversification, and identity-based deduplication. In accordance with the canonical 60-module roadmap, the following areas are intentionally deferred:

1. **Search Ranking Configuration and Feature Management (Module 30)**:
   - Dynamic administrative dashboard controls for adjusting `MAX_CONSECUTIVE_PER_DOMAIN`, enabling/disabling diversification per tenant, or overriding domain priority weights are assigned to Module 30.
2. **Search Relevance Benchmarking and Ranking Regression Testing (Module 31)**:
   - Offline evaluation metrics (NDCG@10, MAP, MRR), test harnesses for ranking regression, and golden test sets belong to Module 31.
3. **Machine Learning / AI Similarity Deduplication**:
   - HirrApp search is deterministic and non-AI; fuzzy text clustering and embedding similarity are excluded by architectural mandate.

---

## 2. Technical Limitations

1. **Heterogeneous Raw BM25 Scores**:
   - Because raw BM25 scores are not calibrated across separate index families, HUSP applies deterministic Round-Robin Rank-Priority Interleaving rather than fabricating ad-hoc score conversion formulas.
2. **Bounded Lookahead for Diversification**:
   - The lookahead window for finding alternative domain or organization hits is bounded to 6 items (`MAX_LOOKAHEAD_WINDOW = 6`) to maintain strict $O(N)$ computational bounds.

