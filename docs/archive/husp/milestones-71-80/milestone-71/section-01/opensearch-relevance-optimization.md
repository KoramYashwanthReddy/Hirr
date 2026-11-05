# Hirr Unified Search Platform (HUSP) — Module 71
## OpenSearch Query Generation and Relevance Optimization

### 1. Hybrid Execution: OpenSearch Function Score & Post-Retrieval Reranking

Relevance optimization can be applied in two complementary tiers:
1. **Query-Time Soft Boosting (OpenSearch `function_score`)**:
   - In low-latency single-phase queries, preference terms are injected into OpenSearch `function_score` queries as optional should-clauses with bounded decay/weights.
2. **Post-Retrieval Deterministic Re-ranking**:
   - For multi-entity unified search (Jobs, Candidates, Companies, Posts) orchestrated by `SearchRelevanceRankingEngine`, post-retrieval reranking is applied to top candidate batches.
   - This ensures absolute consistency with cross-profile skill analysis (Module 69) and candidate match explanations (Module 68).

### 2. Additive Score Adjustment Formula

Let $S_{\text{base}}$ be the canonical baseline score in range $[0.0, 100.0]$.
For each active preference category $c \in \{\text{loc}, \text{emp}, \text{exp}, \text{skill}, \text{ind}\}$:
$$B_c = W_c \cdot M_c \cdot \text{scale}_c$$
Where:
- $W_c \in [0.0, 1.0]$ is the user-configured weight for category $c$.
- $M_c \in [0.0, 1.0]$ is the match fraction for category $c$.
- $\text{scale}_c$ is the maximum contribution ceiling for category $c$ (e.g. 5.0 points for skills, 4.0 points for location).

The aggregate boost is strictly bounded:
$$B_{\text{pers}} = \min\left(20.0, \sum_{c} B_c\right)$$
The final score is:
$$S_{\text{final}} = \min\left(100.0, S_{\text{base}} + B_{\text{pers}}\right)$$

### 3. Preserving Deterministic Tie-Breaking

When candidates or jobs yield identical final scores ($S_{\text{final}}$), deterministic tie-breaking rules established in Module 21 and Module 61 are preserved:
1. `S_final` descending.
2. `S_base` descending (higher organic relevance wins).
3. Verification/Recency timestamp descending.
4. Entity ID ascending (lexicographical/numerical tie-breaker).

