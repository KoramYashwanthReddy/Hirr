# Module 137 — Customer Self-Service Portal, Knowledge Base & Guided Troubleshooting
## Phase One: Repository Audit & Implementation Map

---

## 1. Executive Summary

Before modifying any files, we audited the HirrApp repository across `com.hyrrapp.modules.support.knowledge`, `com.hyrrapp.modules.support.selfservice`, `com.hyrrapp.modules.support.ticket`, `com.hyrrapp.modules.support.copilot` (Module 136), and `frontend/app/`.

HirrApp already contains foundational entities and services for knowledge articles (`SupportKnowledgeArticleEntity`), categories (`SupportKnowledgeCategoryEntity`), revisions (`SupportKnowledgeArticleRevisionEntity`), approvals (`SupportKnowledgeApprovalRequestEntity`), feedback (`SupportKnowledgeArticleFeedbackEntity`), search events (`KnowledgeSearchEventEntity`), and troubleshooting flows/sessions (`SupportTroubleshootingFlowEntity`, `SupportTroubleshootingSessionEntity`).

Module 137 builds directly on these existing components—without creating a duplicate knowledge base or ticket system—while fixing critical security/isolation bugs discovered during the audit and adding the missing self-service portal capabilities.

---

## 2. Existing Components Audited & Reused

| Domain | Existing Package / Classes | Current Capabilities | Reused in Module 137 |
| :--- | :--- | :--- | :--- |
| **Knowledge Articles & Lifecycle** | `com.hyrrapp.modules.support.knowledge` (`SupportKnowledgeArticleEntity`, `SupportKnowledgeCategoryEntity`, `SupportKnowledgeArticleRevisionEntity`, `SupportKnowledgeApprovalRequestEntity`, `KnowledgeBaseServiceImpl`, `KnowledgeGovernanceServiceImpl`) | CRUD for articles, categories, revisions, and approval requests. | Reused as the canonical article, category, revision, and approval store; enhanced with strict lifecycle state transitions (`DRAFT` -> `IN_REVIEW` -> `APPROVED` -> `PUBLISHED` -> `NEEDS_REVISION` / `ARCHIVED`), audience/role/company scoping, and review dates. |
| **Knowledge Quality & Feedback** | `com.hyrrapp.modules.support.knowledge.quality` (`SupportKnowledgeArticleFeedbackEntity`, `SupportKnowledgeContentGapEntity`, `SupportKnowledgeReviewScheduleEntity`, `KnowledgeQualityServiceImpl`) | Article helpful/not-helpful feedback, content gaps, and review schedules. | Reused for article feedback deduplication, version-tagged feedback recording, and real effectiveness reporting. |
| **Knowledge Search & Context** | `com.hyrrapp.modules.support.knowledge.search` (`NaturalLanguageKnowledgeSearchServiceImpl`, `ContextAwareHelpRecommendationServiceImpl`, `KnowledgeSearchEventEntity`) | Keyword & optional AI-assisted query expansion, search event logging. | Reused and hardened with strict visibility + tenant (`companyId`) + role pre-filtering and multi-signal ranking (relevance + category/feature match + freshness + helpfulness, never raw views alone). |
| **Guided Troubleshooting** | `com.hyrrapp.modules.support.selfservice` (`SupportTroubleshootingFlowEntity`, `SupportTroubleshootingSessionEntity`, `TroubleshootingServiceImpl`) | Node-based diagnostic flows, active sessions, answer submission, escalation to `SupportTicketService`. | Reused and strengthened with flow safety validation (blocking secret solicitation & security-disabling steps) and session-level version snapshot pinning. |
| **Support Tickets** | `com.hyrrapp.modules.support.ticket.service.SupportTicketService` | Creates and manages support tickets. | Reused for idempotent self-service ticket escalation carrying forward category, viewed articles, flow ID/version, user answers, and attempted steps. |
| **AI Case Copilot (Mod 136)** | `com.hyrrapp.modules.support.copilot.service.SupportCaseCopilotService` | Authorized knowledge retrieval & case context preparation. | Optional integration for related-article discovery and escalation summary preparation, with full fallback when AI is unavailable. |

---

## 3. Critical Security & Functional Gaps Identified in Audit

1. **Privilege Escalation Bug in `KnowledgeBaseServiceImpl.determineAllowedVisibilities(String role)`**:
   - In `KnowledgeBaseServiceImpl.java` (lines 365–377), only `ROLE_ANONYMOUS`, `ROLE_USER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, and support agent roles were explicitly matched; `ROLE_CANDIDATE`, `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, and `ROLE_INTERVIEWER` fell through to the default `return KNOWN_VISIBILITY_SCOPES`, inadvertently granting customer roles access to `INTERNAL_SUPPORT` and `RESTRICTED_SPECIALISTS` articles!
   - **Fix (`INV-SSP-01`)**: Explicitly restrict all non-support roles (`ROLE_CANDIDATE`, `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_INTERVIEWER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_USER`) to `PUBLIC` and `AUTHENTICATED_CUSTOMERS`/`AUTHENTICATED_USERS` (plus authorized `ROLE_SCOPED` and `COMPANY_SCOPED` matches), and never allow `INTERNAL_SUPPORT` or `RESTRICTED_SPECIALISTS` for non-support users.
2. **Missing Tenant Isolation (`companyId`) in Article Retrieval & Search**:
   - `getPublishedArticleBySlug` and `getPublishedArticleById` did not check `article.getScopeType()` / `article.getScopeId()` against the caller's `companyId`.
   - **Fix (`INV-SSP-01`)**: Enforce strict company match whenever `scopeType == 'COMPANY'` or `visibilityScope == 'COMPANY_SCOPED'`, and role match whenever `visibilityScope == 'ROLE_SCOPED'`.
3. **Mid-Session Mutation Vulnerability in Guided Troubleshooting**:
   - `SupportTroubleshootingSessionEntity` stored `flowVersion`, but `submitAnswer` and `getSession` deserialized nodes from the live `SupportTroubleshootingFlowEntity` rather than a pinned snapshot.
   - **Fix (`INV-SSP-03`)**: Store `nodes_snapshot_json` on the session (and/or in `app_self_service_session_snapshots`) at session start so active sessions always execute against the exact flow version they started with.
4. **Missing Safety Validation on Troubleshooting Flows**:
   - Flow validation checked graph connectivity and cycles, but did not block nodes that ask users for passwords, API tokens, or private keys, or instruct users to disable MFA/security controls.
   - **Fix (`INV-SSP-03`)**: Reject any troubleshooting flow node containing credential solicitation, security-disabling instructions, or executable `<script>` markup.
5. **Uncontextualized Article Escalation & Duplicate Ticket Prevention**:
   - Users reading an article or finishing an unsuccessful search had no direct, idempotent escalation endpoint that carried forward viewed article IDs, search query context, and troubleshooting session history while preventing duplicate tickets from repeated clicks.
   - **Fix (`INV-SSP-05`)**: Implement `app_self_service_escalations` with unique `idempotency_key` and full context preservation into `SupportTicketService.createTicket(...)`.
6. **Unified Customer Self-Service Portal Frontend**:
   - Build `frontend/app/self-service-portal/` (`index.html`, `portal.css`, `portal.js`, `portal.api.js`) and `frontend/app/self-service-portal.html` serving candidates, recruiters, company admins, hiring managers, interviewers, and content administrators with strict `textContent` rendering and WCAG 2.2 AA accessibility.

