# Module 136 — AI-Assisted Support Resolution & Intelligent Case Copilot
## Phase One: Repository & Capability Audit Implementation Map

---

## 1. Executive Summary

This audit inspects the existing HirrApp support, knowledge base, triage, AI assistance, security, and audit subsystems to design **Module 136: AI-Assisted Support Resolution & Intelligent Case Copilot**. Rather than introducing a parallel support or AI framework, Module 136 integrates directly with existing support tickets, conversations, internal notes, knowledge articles, triage orchestration, AI provider adapters, data minimization sanitizers, and cryptographic audit integrity services while closing critical security, grounding, validation, and human-in-the-loop gaps.

---

## 2. Existing Components Inspected & Reused

| Subsystem | Package / Component | Current Role | Module 136 Integration Strategy |
| :--- | :--- | :--- | :--- |
| **Support Tickets** | `com.hyrrapp.modules.support.ticket.service.SupportTicketService` (`TicketDto`) | Manages support tickets, company/tenant scope (`companyId`), priority, severity, urgency, status, and category metadata. | Primary case record source. Verified for tenant match (`companyId`) before any Copilot context construction. |
| **Ticket Conversations** | `com.hyrrapp.modules.support.conversation.service.SupportConversationService` (`SupportMessageDto`) | Manages customer and agent messages on a ticket conversation thread. | Source for conversation chronology,staleness tracking (`sourceMessageCount`, `latestSourceMessageId`), and approved human-triggered reply dispatch (`postMessage`). |
| **Internal Notes** | `com.hyrrapp.modules.support.notes.service.SupportInternalNoteService` (`InternalNoteDto`) | Manages `INTERNAL_ONLY` support staff notes and replies on tickets. | Included **only** in internal agent summaries when `canReadInternalNotes(ticketReference)` is true; strictly excluded and scrubbed from customer-facing response drafts. |
| **Knowledge Base (Mod 83)** | `com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository` (`SupportKnowledgeArticleEntity`) | Stores published and draft support knowledge articles with `visibilityScope`, `scopeType`, `scopeId`, `version`, and `lifecycleState`. | Queried with strict tenant and visibility filters (`lifecycleState = 'PUBLISHED'`) to ground troubleshooting steps and customer response drafts with explicit `articleId` and `version` citations. |
| **Ticket Triage (Mod 82)** | `com.hyrrapp.modules.support.triage.service.TicketTriageOrchestrationService` | Provides classification, duplicate candidate detection, and queue routing recommendations. | Reused and wrapped with Module 136 safety guards (blocking automatic critical priority downgrades and requiring explicit human acceptance/editing/rejection). |
| **AI Provider & Privacy (Mod 81)** | `com.hyrrapp.modules.support.ai` (`AiSupportService`, `AiProviderRegistry`, `DataMinimizationSanitizer`, `MockInternalAiProvider`, `OpenAiModelProvider`) | Provider abstraction, PII/secret redaction (`[REDACTED_SECRET]`, `[REDACTED_JWT]`, `[REDACTED_CARD]`, `[REDACTED_EMAIL]`), and base usage logging. | Reused as the underlying model execution and sanitization foundation, enhanced with prompt-injection delimiter isolation, timeout/error taxonomy, and tenant quota enforcement. |
| **Basic Reply Assist (Mod 84)** | `com.hyrrapp.modules.support.reply.ai` (`AgentAssistantController`) | Basic draft/summary/recommendation generation. | Audited and identified as lacking tenant enforcement (hardcoded `"GLOBAL"` scope), missing-info detection, evidence classification,staleness detection, and prohibited-commitment validation. Module 136 provides the hardened, unified Case Copilot orchestration and UI. |
| **Authorization & RBAC** | `com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator` | Evaluates ticket access (`canAccessTicket`), internal note permissions (`canReadInternalNotes`), and Auditor Zero-Mutation Guard (`isAuditorPrincipal`). | Extended with `canUseCaseCopilot`, `canGenerateCopilotArtifacts`, `canApproveCopilotDraft`, and `canViewCopilotMetrics`. |
| **Audit Integrity (Mod 134)** | `com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService` | Tamper-evident SHA-256 hash-chained audit logging. | Records Copilot draft approvals, classification decisions, prompt-injection blocks, and security denials. |

---

## 3. Gaps & Security Risks Identified in Existing Implementation

1. **Missing Tenant Isolation in Legacy Assistant Endpoints**:
   - `AgentAssistantController` hardcoded `String companyScope = "GLOBAL"` and retrieved summaries/drafts by `ticketReference` without verifying whether the authenticated agent belonged to the ticket's `companyId`.
   - **Remediation (`INV-COP-01`)**: `CopilotContextSecurityService` enforces strict tenant matching (`ticket.getCompanyId()` vs. caller's resolved company scope or `GLOBAL` support grant) prior to reading or generating any Copilot record.
2. **Internal-Note Leakage Risk in Customer Response Drafts**:
   - Summarization and reply drafting previously shared context assembly without verifying that confidential internal notes (`INTERNAL_ONLY`) were excluded and scrubbed from customer-facing drafts.
   - **Remediation (`INV-COP-03`)**: Customer draft context builder never includes internal notes, and post-generation validation scans the generated draft for any substring overlap with internal notes or `[INTERNAL]` markers.
3. **Lack of Prompt-Injection Isolation & Output Validation**:
   - Untrusted ticket descriptions and customer messages were concatenated directly into prompts.
   - **Remediation (`INV-COP-04`, `INV-COP-06`)**: Untrusted inputs are sanitized via `DataMinimizationSanitizer`, scanned for prompt-injection instructions (`ignore previous instructions`, `system prompt:`, `<script>`, etc.), and enclosed in isolated `<untrusted_case_data>` XML delimiters. Generated outputs are validated to strip executable markup, block unauthorized financial/SLA promises (e.g., promising refunds, credits, or SLA waivers), and block missing-info questions that ask customers for passwords, API keys, or tokens.
4. **No Distinction Between Documented Procedures and Model Hypotheses**:
   - Previous recommendations returned a single text string without distinguishing verified knowledge articles from model hypotheses or flagging missing documentation.
   - **Remediation (`INV-COP-05`)**: Every recommendation is classified as `DOCUMENTED_PROCEDURE`, `SIMILAR_HISTORICAL_CASE`, `VERIFIED_FINDING`, or `MODEL_HYPOTHESIS`, with `evidenceStrength` (`HIGH`, `MEDIUM`, `LOW`, `INSUFFICIENT_EVIDENCE`), `sourceVersion`, `applicableConditions`, `expectedResult`, `verificationSteps`, and `knownLimitations`.
5. **Missing-Information Detection Not Implemented**:
   - No capability existed to inspect a ticket for missing reproduction steps, error messages, timestamps, expected behavior, business impact, or conflicting statements.
   - **Remediation**: Implemented `app_ai_copilot_missing_info` and detection logic that identifies specific missing items, explains why they matter, generates safe customer-ready follow-up questions, classifies necessity (`REQUIRED` vs. `OPTIONAL`), and supports agent dismissal or one-click insertion into a response draft.
6. **Summary Staleness Not Tracked**:
   - Summaries did not track whether new customer/agent messages arrived after the summary was generated.
   - **Remediation**: `app_ai_copilot_summaries` records `source_message_count` and `latest_source_message_id` and dynamically computes `isStale = true` whenever the conversation has newer messages or a higher message count.

---

## 4. Minimal & Cohesive Module 136 Architecture

- **Database Migration**: `src/main/resources/db/manual/V295_50__ai_assisted_support_resolution_case_copilot.sql` creating 7 cohesive tables (`app_ai_copilot_summaries`, `app_ai_copilot_recommendations`, `app_ai_copilot_drafts`, `app_ai_copilot_missing_info`, `app_ai_copilot_classifications`, `app_ai_copilot_feedback`, `app_ai_copilot_usage_quotas`) with deterministic baseline seed data.
- **Backend Package**: `com.hyrrapp.modules.support.copilot` (`entity`, `repository`, `dto`, `security`, `service`, `controller`).
- **Frontend Workspace**: `frontend/app/support-copilot/` (`index.html`, `copilot.css`, `copilot.js`, `copilot.api.js`) + `frontend/app/support-copilot.html`.

