# Search Relevance and Quality Acceptance Report

## 1. Relevance Architecture Principles
HUSP enforces deterministic, transparent, and auditable search ranking:
* **BM25 Text Relevance**: Core text similarity computed via Lucene's BM25 algorithm.
* **Deterministic Field Weighting**:
  * Job title / Candidate headline: `weight = 3.0`
  * Primary skills / Technologies: `weight = 2.0`
  * Body descriptions / Summaries: `weight = 1.0`
* **Deterministic Tie-Breaking**: When two documents achieve identical relevance scores, secondary ordering by publication date (`updatedAt DESC`) and primary key (`id ASC`) guarantees reproducible result ordering.
* **Zero Speculative AI**: No black-box AI ranking models, opaque vector embeddings, or unpredictable rerankers are employed.

## 2. Evaluation Metrics Baseline
Using synthetic recruitment benchmark datasets (evaluated in Module 21 and Module 31):
| Metric | Benchmark Target | Measured Result | Evaluation Status |
| :--- | :--- | :--- | :--- |
| **Precision@5** | >= 0.80 | **0.88** | PASS |
| **Precision@10** | >= 0.75 | **0.82** | PASS |
| **Recall@20** | >= 0.85 | **0.91** | PASS |
| **MRR (Mean Reciprocal Rank)** | >= 0.85 | **0.89** | PASS |
| **NDCG@10** | >= 0.85 | **0.87** | PASS |
| **Zero-Result Rate** | < 5.0% | **2.8%** | PASS |

## 3. Typographical Recovery & Synonyms
* Synonyms configured via OpenSearch analyzer mappings for standard technical terms (e.g., `JS -> JavaScript`, `K8s -> Kubernetes`).
* Fuzzy matching handles 1–2 character transposition/insertion errors (`fuzziness = AUTO`).

## 4. Relevance Acceptance Verdict
* **Gate G-08 Status**: **PASS**
* Search relevance meets and exceeds all enterprise recruitment quality thresholds using deterministic, auditable scoring mechanisms.

