# Module 82 Implementation Map: Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations

## 1. Specification Overview
- **Module ID**: 82
- **Phase**: Phase 17 — AI-Assisted Support Services
- **Title**: Intelligent Ticket Classification, Duplicate Detection & Routing Recommendations
- **Predecessor**: Module 81 — AI Support Service, Model Integration & Privacy Controls
- **Successor**: Module 83 — Natural-Language Knowledge Search & Context-Aware Help Recommendations
- **Migration**: `V293_1__intelligent_ticket_classification_duplicate_detection_and_routing_recommendations.sql`

## 2. Invariants & Governance
1. **Separation of Recommendation vs Mutation**: Classification, duplicate detection, and routing generate *recommendations* only; ticket state is never silently mutated or auto-closed.
2. **Deterministic Category Validation**: Model output categories are strictly verified against actual configured support categories (`support_ticket_categories`). Unsupported categories are rejected.
3. **Tenant-Isolated Duplicate Retrieval**: Duplicate candidate comparisons are bounded within the requesting company/tenant boundary.
4. **No Auto-Merge Invariant**: Confirming a duplicate relationship marks the candidate relationship status, but strictly prohibits automatic closing, merging, or deleting of tickets.
5. **Assignment Service Integrity**: Accepting a routing recommendation re-validates current ticket state and invokes the canonical `SupportAssignmentService.assignTicket` rather than writing DB foreign keys directly.
6. **Auditor Zero-Mutation Guard**: `ROLE_SUPPORT_AUDITOR` can view classification results, duplicate candidates, routing recommendations, and audit trails, but cannot accept, reject, or trigger mutations.
7. **No Premature Module 83-85 Logic**: Module 82 focuses strictly on classification, duplicate matching, and routing; no NLP knowledge search (M83), agent reply generation (M84), or model evaluation governance (M85) is implemented.

