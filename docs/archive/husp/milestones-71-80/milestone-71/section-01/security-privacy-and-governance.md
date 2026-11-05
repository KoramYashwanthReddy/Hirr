# Hirr Unified Search Platform (HUSP) — Module 71
## Security, Privacy, and Governance Assessment

### 1. Data Protection & Principal Scoping

- **Zero Information Leakage Across Accounts**:
  - Every search preference query and mutation checks the authenticated principal via `SecurityContextHolder`.
  - The repository lookup always conditions on `findByUserId(authenticatedUserId)`.
  - No user can view, infer, or modify another user's preference record.
- **Tenant Isolation**:
  - Personalization preferences never alter recruiter tenant filters, candidate visibility barriers, or data partitioning keys.
  - Multi-tenant enterprise boundaries established in Module 20 and Module 42 remain strictly intact.

### 2. Guardrails Against Manipulation

- **No AI / Unpredictable Black-Box Models**:
  - The boosting logic uses pure deterministic algebra.
  - No LLMs, embedding projections, or self-updating neural weights are introduced.
- **Upper-Bound Cap (20.0 Points)**:
  - Even if a candidate perfectly matches all 5 active preference categories with weight 1.0, the total boost is clamped to 20.0 points.
  - A low-quality or irrelevant result (baseline score 20) can never surpass a highly qualified organic match (baseline score 85).
- **Mandatory Recruitment Constraints**:
  - Disqualification criteria, licensing requirements, and hard geographic boundaries can never be overcome by personalization boosts.

