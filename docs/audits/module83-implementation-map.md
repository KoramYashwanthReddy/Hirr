# Module 83 — Architectural Compliance & Implementation Map

## Natural-Language Knowledge Search & Context-Aware Help Recommendations

**Roadmap Location:** Phase 17 (AI-Assisted Support Services), Module 83 of 120  
**Status:** IMPLEMENTED & AUDITED  
**Database Migration Target:** `V293_2__natural_language_knowledge_search_and_context_aware_help_recommendations.sql`  

---

### Invariants & Architectural Rules

1. **Knowledge Base Reuse (AC-01):**
   - Reuses existing `SupportKnowledgeArticleEntity` and `SupportKnowledgeArticleRepository` from Modules 56–60.
   - Enforces publication state (`PUBLISHED`), lifecycle checks, and role-based visibility scoping (`allowedVisibilities`).

2. **Natural-Language Interpretation & Graceful Fallback (AC-02, AC-10, AC-11):**
   - Integrates with Module 81's `AiSupportService` using operation `SEARCH_QUERY_EXPANSION`.
   - When AI is disabled, times out, or fails, gracefully falls back to deterministic tokenized keyword search with zero service interruption.

3. **Relevance Ranking & Explainability (AC-03, AC-14):**
   - Weighted scoring: Title Match (0.40) + Summary Match (0.25) + Content/Body Match (0.15) + Category/Tag Match (0.15) + Context Affinity (0.05).
   - Brief factual explanation returned with each result without leaking prompts or internal models.

4. **Context-Aware Recommendations & Ticket Creation Integration (AC-08, AC-16, AC-17, AC-18):**
   - Supports contexts: `HELP_CENTER_SEARCH`, `TICKET_CREATION`, `TICKET_CATEGORY_SELECTION`, `SUPPORT_DIAGNOSTICS`, `GENERAL_SUPPORT`.
   - Integrated into frontend help center and ticket creation modal without clearing form state or forcing deflection.

5. **Security, Privacy & Auditor Zero-Mutation Guard (AC-06, AC-09, AC-21, AC-22, AC-24):**
   - All searches respect tenant isolation and caller visibility.
   - Auditors (`ROLE_SUPPORT_AUDITOR`) can search and receive recommendations, but are strictly blocked from submitting feedback or mutating search analytics.
   - Queries and ticket bodies are minimized and redacted before AI processing; raw sensitive text is never logged to analytics tables.

6. **Roadmap Boundary Enforcement (AC-26, AC-29):**
   - Module 83 migration is strictly `V293_2`.
   - Max manual migration remains 293. No migration $\ge 294$ is introduced.
   - No premature Module 84 (Agent Replies/Summarization) or Module 85 (AI Evaluation) code is included.

