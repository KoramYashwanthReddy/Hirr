# Module 87 Implementation Map — Company Onboarding, Adoption Monitoring & Proactive Support

**Product:** HirrApp Enterprise  
**System:** Ultimate Enterprise Support System  
**Phase:** Phase 18 — Customer Success & Quality Assurance  
**Module:** 87 of 120  
**Migration:** `V295_1`

---

## 1. Scope and Canonical Grounding

1. **Canonical Company Grounding**: Every onboarding instance references `companies.id`. No duplicate company tables are created.
2. **Module 86 Integration**: Where a Customer Success relationship exists (`cs_company_relationships.relationship_id`), onboarding links directly to it. Reuses Module 86 follow-up creation when proactive recommendations produce tasks.
3. **Template Versioning**: Onboarding templates define ordered milestones with required/optional flags and target offsets. Published versions are immutable to avoid altering inflight workflows.
4. **Milestone Progression & Blockers**: Progress percentage is computed strictly by the backend (`completed_required / total_required * 100`). Required milestones cannot be bypassed without authorized exceptions. Blockers track severe impediments with controlled resolution.
5. **Authoritative Adoption Signals**: Product activity is collected idempotently (`idempotency_key`), aggregating team activation (`company_members`), job publication, and application flow.
6. **Proactive Support Engine**: Bounded rules evaluate onboarding stalls, overdue milestones, low adoption, and support escalations, generating explainable recommendations with cooldown deduplication.
7. **Auditor Zero-Mutation Guard**: Compliance auditors (`ROLE_SUPPORT_AUDITOR`) can inspect onboarding, adoption, and proactive support data in read-only mode, with mutations strictly blocked.
8. **Roadmap Boundaries**: Strictly Module 87. No premature implementation of Module 88 (Agent Scorecards), Module 89 (CSAT), or Module 90 (Coaching).

