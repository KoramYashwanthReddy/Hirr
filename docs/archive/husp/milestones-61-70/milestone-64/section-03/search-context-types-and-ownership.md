# HirrApp Unified Search Platform (HUSP) — Module 64
## Search Context Types, Scopes, and Ownership Model

### 1. Overview
HUSP search context encompasses multiple orthogonal dimensions that together define the caller's search session.

### 2. Supported Context Categories

```mermaid
classDiagram
    class SearchContextStateDto {
        +String sessionId
        +Integer contextVersion
        +SearchEntityType domain
        +List~String~ skills
        +List~String~ jobTitles
        +List~String~ locations
        +List~String~ excludedSkills
        +ExperienceConditionDto experience
        +String workMode
        +String seniority
        +ContextRefinementOperation lastOperation
        +Map activeFilters
        +Map userPreferences
        +LocalDateTime expiresAt
    }

    class DomainContext {
        +SearchEntityType domain (JOB, CANDIDATE, COMPANY, DOCUMENT)
        +boolean preserveOnRefinement
    }

    class QueryContext {
        +List~String~ skills
        +List~String~ excludedSkills
        +String seniority
    }

    class FilterContext {
        +List~String~ locations
        +ExperienceConditionDto experience
        +String workMode
    }

    class SessionContext {
        +String sessionId
        +Long userId
        +Long tenantId
        +Integer version
        +LocalDateTime expiresAt
    }

    SearchContextStateDto --> DomainContext
    SearchContextStateDto --> QueryContext
    SearchContextStateDto --> FilterContext
    SearchContextStateDto --> SessionContext
```

#### 2.1. Search Domain Context
- Maintains the active entity domain across follow-up queries.
- If a user performs an initial candidate search ("Java developers in Hyderabad"), subsequent follow-ups ("Only senior profiles") retain the `CANDIDATE` search domain without resetting to `UNIVERSAL` or `JOB`.

#### 2.2. Query Context
- Tracks textual criteria and Boolean constraints.
- Retains positive keywords and skills (e.g. `["Java", "Spring Boot"]`) as well as negative exclusions (e.g. `["Android"]`).

#### 2.3. Filter Context
- Preserves faceted constraints (location, work mode, experience range, company) unless explicitly cleared or replaced.
- Changing location ("Change location to Bengaluru") alters only the location filter, preserving active skills and experience filters.

#### 2.4. Session Context
- Binds search continuity to an active session ID.
- Scoped strictly to the authenticated user and tenant.
- Automatically expires after 2 hours of inactivity.

#### 2.5. User Preference Context
- Stores explicitly authorized defaults (e.g., preferred work location, default search domain).
- Prohibited from inferring or persisting sensitive personal profiling attributes.

#### 2.6. Role and Permission Context
- Runtime security context verified on every search execution.
- Stored context records cannot bypass backend access controls; if a user loses recruiter status, privileged candidate fields in active context are immediately rejected upon execution.

### 3. Ownership and Multi-Tenant Isolation Invariants
1. **Tenant Scoping**: All context lookups strictly require matching `tenant_id`.
   ```sql
   SELECT c FROM SearchSessionContext c
   WHERE c.tenantId = :tenantId AND c.userId = :userId AND c.sessionId = :sessionId
   ```
2. **User Ownership**: A context created by User A cannot be inspected, modified, or restored by User B, even within the same tenant.
3. **Session Expiration**: Context records older than `expiresAt` are treated as non-existent and purged asynchronously by the scheduled cleanup task.

