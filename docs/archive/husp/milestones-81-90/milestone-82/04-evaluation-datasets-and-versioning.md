# HUSP Module 82: Evaluation Datasets and Versioning

## 1. Dataset Architecture and Controlled Governance

Evaluation datasets provide an immutable, versioned reference standard for measuring search relevance across recruitment search domains without exposing real recruiter searches or candidate PII.

```
EvaluationDataset
   ├── datasetVersion: "eval_v2026_q4"
   ├── name: "Production Benchmark Set Q4 2026"
   ├── queries:
   │     ├── Q-PEOPLE-01: "Senior Java Spring Boot Engineer" (PEOPLE)
   │     ├── Q-PEOPLE-02: "Full Stack React Node Developer" (PEOPLE)
   │     ├── Q-PEOPLE-03: "Data Engineer Spark PostgreSQL" (PEOPLE)
   │     ├── Q-JOB-01: "Backend Software Engineer" (JOB)
   │     ├── Q-JOB-02: "Technical Product Manager" (JOB)
   │     └── Q-SKILL-01: "Kubernetes Docker AWS" (SKILL)
   └── createdAt: 2026-10-20
```

## 2. Versioning Lifecycle and Migration Invariants

1. **Immutable Snapshots**: Once an evaluation dataset version is published (e.g. `eval_v2026_q4`), query texts and expected document judgments cannot be mutated in place. Any adjustments require minting a new dataset version identifier.
2. **Ranking Configuration Pairing**: Every evaluation run explicitly records the active `rankingConfigVersion` (e.g. `rank_cfg_v80_2`) alongside the dataset version, ensuring that relevance differences can be attributed definitively to ranking configuration updates vs. dataset evolution.
3. **Cross-Category Diversity**: Evaluation sets must maintain representative coverage across:
   - Specific role titles (`PEOPLE`)
   - Job opportunity discovery (`JOB`)
   - Skill and competency multi-match queries (`SKILL`)
   - Boolean combinations and filter sets

