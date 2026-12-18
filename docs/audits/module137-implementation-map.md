# Module 137 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/customer-self-service-knowledge-portal-catalog.json`
```json
{
  "system": "HirrApp Ultimate Enterprise Support Platform",
  "phase": 32,
  "module": {
    "id": 137,
    "code": "MODULE-137",
    "name": "Customer Self-Service Portal, Knowledge Base & Guided Troubleshooting",
    "status": "ACTIVE",
    "version": "1.0.0",
    "mission": "Empower candidates, recruiters, company owners, company admins, hiring managers, interviewers, and support users to discover approved answers, follow version-pinned guided troubleshooting flows, access contextual help, and escalate unresolved issues into the existing support ticket workflow with full context and strict tenant isolation."
  },
  "governance": {
    "invariants": [
      {
        "code": "INV-SSP-01",
        "title": "Strict Visibility, Role & Tenant Isolation Across Search, Detail & Related Articles",
        "description": "Every article retrieval, search query, contextual help lookup, and related-article recommendation must enforce publication status (PUBLISHED only for customers), visibility scope (PUBLIC, AUTHENTICATED_USERS, ROLE_SCOPED, COMPANY_SCOPED, INTERNAL_SUPPORT), and tenant match (companyId). Internal support articles and operational runbooks are never exposed to ordinary users."
      },
      {
        "code": "INV-SSP-02",
        "title": "Controlled Content Lifecycle, Approval Gate & Version History Preservation",
        "description": "Articles follow a controlled lifecycle (DRAFT -> IN_REVIEW -> APPROVED -> PUBLISHED -> NEEDS_REVISION / ARCHIVED). Unapproved drafts cannot be published to customers, every published change preserves an immutable revision snapshot, and separation of duties prevents authors from self-approving without admin authority."
      },
      {
        "code": "INV-SSP-03",
        "title": "Guided Troubleshooting Safety & Session Version Pinning",
        "description": "Troubleshooting flows are validated against secret solicitation (passwords, tokens, keys), security-disabling instructions, and executable scripts. Active troubleshooting sessions pin the flow's nodes snapshot and version at session start so mid-flight flow edits never corrupt an in-progress user session."
      },
      {
        "code": "INV-SSP-04",
        "title": "Resolution Integrity & Non-Fabrication of Deflection",
        "description": "Viewing an article or starting a flow is never treated as proof of issue resolution and never automatically closes an existing support ticket. User-confirmed self-service resolution is tracked distinctly from agent-verified technical ticket resolution."
      },
      {
        "code": "INV-SSP-05",
        "title": "Idempotent Context-Preserving Escalation into Existing Support Ticket System",
        "description": "When self-service does not resolve an issue, escalation creates a ticket through the existing SupportTicketService, preserving category, viewed article IDs, troubleshooting flow ID/version, user-selected answers, and steps attempted, while enforcing idempotency keys to prevent duplicate tickets."
      },
      {
        "code": "INV-SSP-06",
        "title": "Multi-Signal Search Ranking & Bounded Query Execution",
        "description": "Knowledge search ranks published, authorized articles using text relevance (title, summary, body, tags), category/feature match, freshness, and validated helpfulness—never raw view counts alone—with bounded query lengths and pagination."
      },
      {
        "code": "INV-SSP-07",
        "title": "Resilient Optional Module 136 AI Integration Without Visibility Bypass",
        "description": "Optional AI-assisted article recommendations and ticket context preparation respect all visibility and tenant boundaries, never fabricate article IDs, honestly distinguish deterministic metadata matches from AI-assisted retrieval, and degrade gracefully if AI services are unavailable."
      },
      {
        "code": "INV-SSP-08",
        "title": "Abuse-Protected Feedback, Real Effectiveness Analytics & Auditor Read-Only Guard",
        "description": "Article and troubleshooting feedback enforces per-user idempotency/deduplication, records article/flow version, and drives real effectiveness metrics (zero-result searches, high-escalation flows, overdue reviews, negative-feedback articles) without fabricated statistics."
      }
    ],
    "visibilityScopes": [
      "PUBLIC",
      "AUTHENTICATED_CUSTOMERS",
      "AUTHENTICATED_USERS",
      "ROLE_SCOPED",
      "COMPANY_SCOPED",
      "INTERNAL_SUPPORT",
      "RESTRICTED_SPECIALISTS"
    ],
    "lifecycleStates": [
      "DRAFT",
      "IN_REVIEW",
      "APPROVED",
      "PUBLISHED",
      "NEEDS_REVISION",
      "UNPUBLISHED",
      "ARCHIVED"
    ],
    "supportedCategories": [
      "ACCOUNT_ACCESS",
      "PROFILE_MANAGEMENT",
      "RESUME_DOCUMENTS",
      "JOB_SEARCH",
      "JOB_APPLICATIONS",
      "RECRUITMENT_WORKFLOWS",
      "COMPANY_MANAGEMENT",
      "COMPANY_VERIFICATION",
      "SUBSCRIPTION_BILLING",
      "INTERVIEW_SCHEDULING",
      "NOTIFICATIONS",
      "PRIVACY_SETTINGS",
      "SUPPORT_TROUBLESHOOTING"
    ]
  },
  "capabilities": [
    {
      "id": "CAP-SSP-HOME",
      "name": "Self-Service Portal Home & Category Discovery",
      "endpoint": "/api/v1/support/self-service-portal/home"
    },
    {
      "id": "CAP-SSP-SEARCH",
      "name": "Permission-Aware Multi-Signal Knowledge Search",
      "endpoint": "/api/v1/support/self-service-portal/articles/search"
    },
    {
      "id": "CAP-SSP-ARTICLE",
      "name": "Authorized Article Detail & Related Articles",
      "endpoint": "/api/v1/support/self-service-portal/articles/{identifier}"
    },
    {
      "id": "CAP-SSP-CONTEXTUAL",
      "name": "Contextual In-App Help & Guided Flow Discovery",
      "endpoint": "/api/v1/support/self-service-portal/contextual-help"
    },
    {
      "id": "CAP-SSP-TROUBLESHOOT",
      "name": "Version-Pinned Guided Troubleshooting Flows & Sessions",
      "endpoint": "/api/v1/support/self-service-portal/troubleshooting/sessions"
    },
    {
      "id": "CAP-SSP-ESCALATE",
      "name": "Idempotent Context-Preserving Support Ticket Escalation",
      "endpoint": "/api/v1/support/self-service-portal/escalate"
    },
    {
      "id": "CAP-SSP-GOVERNANCE",
      "name": "Article Lifecycle Governance, Review Scheduling & Effectiveness Analytics",
      "endpoint": "/api/v1/support/self-service-portal/admin/effectiveness"
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_51__customer_self_service_portal_knowledge_troubleshooting.sql` (tables: app_self_service_article_metadata, app_self_service_session_snapshots, app_self_service_escalations)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/knowledge/search/service/impl/NaturalLanguageKnowledgeSearchServiceImpl.java`
  - Constants: STOP_WORDS = Pattern.compile("\\b(a|an|the|is|in|at|of|on|and|or|to|for|with|by|from|about|my|i|we|you|how|why|can|what|where)\\b", Pattern.CASE_INSENSITIVE); SANITIZE_QUERY = Pattern.compile("[^a-zA-Z0-9\\s\\-_]")
  - Methods: searchArticles
- `src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/ContextualKnowledgeDiscoveryServiceImpl.java`
  - Constants: SUPPORTED_CONTEXTS = Set.of(
            "USER_PROFILE",
            "COMPANY_SETTINGS",
            "TEAM_MANAGEMENT",
            "JOB_MANAGEMENT",
            "CANDIDATE_REVIEW",
            "INTERVIEW_WORKSPACE",
            "SUPPORT_TICKET",
            "BILLING_WORKSPACE",
            "KNOWLEDGE_MANAGEMENT"
    ); FEATURED_TOPICS = List.of(
            "Account Credentials & Access",
            "Billing, Invoices & Subscriptions",
            "Candidate Review & Verification",
            "Support Ticket Operations SOP",
            "Security & Compliance Protocols"
    )
  - Methods: getHelpCenterLanding, discoverContextualArticles, getRoleRelevantArticles, searchHelpArticles, getSupportedContexts, listContextMappings, getContextMappingById, createContextMapping, updateContextMapping, updateContextMappingStatus, deleteContextMapping
- `src/main/java/com/hyrrapp/modules/support/knowledge/service/impl/KnowledgeBaseServiceImpl.java`
  - Constants: KNOWN_VISIBILITY_SCOPES = Set.of(
            "PUBLIC", "AUTHENTICATED_CUSTOMERS", "INTERNAL_SUPPORT", "RESTRICTED_SPECIALISTS"
    ); KNOWN_ARTICLE_TYPES = Set.of(
            "GENERAL_GUIDE", "FAQ", "TROUBLESHOOTING_GUIDE", "PROCEDURE_HOWTO", "POLICY_INFORMATION"
    )
  - Methods: getOverview, searchPublishedArticles, getPublishedArticleBySlug, getPublishedArticleById, listManagementArticles, getManagementArticleById, createArticle, updateArticle, previewArticle, publishArticle, unpublishArticle, archiveArticle
- `src/main/java/com/hyrrapp/modules/support/selfservice/portal/controller/CustomerSelfServicePortalController.java`
  - Endpoints: /api/v1/support/self-service-portal/api/v1/support/self-service-portal, /api/v1/support/self-service-portal/catalog, /api/v1/support/self-service-portal/home, /api/v1/support/self-service-portal/articles/search, /api/v1/support/self-service-portal/articles/{identifier}, /api/v1/support/self-service-portal/articles/{articleId}/related, /api/v1/support/self-service-portal/articles/{articleId}/feedback, /api/v1/support/self-service-portal/contextual-help, /api/v1/support/self-service-portal/troubleshooting/sessions, /api/v1/support/self-service-portal/troubleshooting/sessions/{sessionId}, /api/v1/support/self-service-portal/troubleshooting/sessions/{sessionId}/answers, /api/v1/support/self-service-portal/troubleshooting/sessions/{sessionId}/resolution, /api/v1/support/self-service-portal/escalations, /api/v1/support/self-service-portal/governance/articles, /api/v1/support/self-service-portal/governance/articles/lifecycle, /api/v1/support/self-service-portal/governance/articles/{articleId}/revisions, /api/v1/support/self-service-portal/governance/effectiveness
  - Methods: getCatalog, getPortalHome, searchArticles, getArticleDetail, getRelatedArticles, submitArticleFeedback, getContextualHelp, startTroubleshootingSession, getTroubleshootingSession, submitTroubleshootingAnswer, recordTroubleshootingResolution, escalateToSupportTicket, listGovernanceArticles, manageArticleLifecycle, getArticleRevisions, getEffectivenessReport
- `src/main/java/com/hyrrapp/modules/support/selfservice/portal/service/impl/CustomerSelfServicePortalServiceImpl.java`
  - Constants: MAX_QUERY_LENGTH = 250; MAX_PAGE_SIZE = 50; SUPPORTED_FEATURES = List.of(
            "ACCOUNT_ACCESS",
            "PROFILE_MANAGEMENT",
            "RESUME_DOCUMENTS",
            "JOB_SEARCH",
            "JOB_APPLICATIONS",
            "RECRUITMENT_WORKFLOWS",
            "COMPANY_MANAGEMENT",
            "COMPANY_VERIFICATION",
            "SUBSCRIPTION_BILLING",
            "INTERVIEW_SCHEDULING",
            "NOTIFICATIONS",
            "PRIVACY_SETTINGS",
            "SUPPORT_TROUBLESHOOTING"
    ); UNSAFE_SECRET_SOLICITATION_PATTERN = Pattern.compile(
            "(?i)(enter\\s+your\\s+password|share\\s+your\\s+password|paste\\s+your\\s+(api\\s+token|secret\\s+key|private\\s+key|access\\s+token|jwt)|send\\s+us\\s+your\\s+password|provide\\s+your\\s+mfa\\s+recovery\\s+key)"
    ); UNSAFE_SECURITY_BYPASS_PATTERN = Pattern.compile(
            "(?i)(disable\\s+mfa|turn\\s+off\\s+2fa|bypass\\s+authentication|disable\\s+sso\\s+verification|turn\\s+off\\s+tenant\\s+isolation|run\\s+as\\s+root)"
    ); SCRIPT_INJECTION_PATTERN = Pattern.compile(
            "(?i)(<script\\b|javascript:|onerror\\s*=|onload\\s*=)"
    )
  - Methods: getCatalog, getPortalHome, searchArticles, getArticleDetail, getRelatedArticles, getContextualHelp, submitArticleFeedback, validateFlowSafety, startVersionPinnedSession, getVersionPinnedSession, submitVersionPinnedAnswer, recordSessionResolution, escalateToSupportTicket, manageArticleLifecycle, getArticleRevisions, listGovernanceArticles, getEffectivenessReport
