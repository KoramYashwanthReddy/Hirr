# SRUI-09 — Support Team Membership, Ticket Assignment & Organizational Scope Integration Report

## 1. Executive Summary

This report establishes the implementation and architectural governance for **MODULE SRUI-09: Support Team Membership, Ticket Assignment & Organizational Scope Integration** in the HirrApp recruitment platform.

SRUI-09 establishes the enterprise organizational relationships and scope boundaries connecting authenticated support identities to teams, queues, ticket assignments, and tenant resources. Building on the foundational role catalogs (SRUI-03, SRUI-05), relational schema migrations (SRUI-06), role seeding/lifecycle engines (SRUI-07), and fine-grained permission catalogs (SRUI-08), this module enforces the structural distinction between:
- **Identity**: The authenticated platform user account (`users`).
- **Role**: Support authorization role definitions (`SUPPORT_AGENT`, `SUPPORT_SPECIALIST`, `SUPPORT_MANAGER`, `SUPPORT_ADMIN`, `SUPPORT_AUDITOR`).
- **Permission**: 29 granular functional permissions (`support.<domain>.<action>`).
- **Team Membership**: Operational departmental grouping (`support_teams`, `support_team_memberships`) with explicit membership lifecycle and roles (`LEAD`, `SPECIALIST`, `MEMBER`).
- **Ticket Assignment**: Direct responsibility over customer tickets (`assignedAgentId`, `assignedTeamId`, `assignedQueueId`).
- **Scope**: Access context (`GLOBAL`, `COMPANY`, `TEAM`), preventing multi-tenant data leakage and enforcing fail-closed tenant isolation.

---

## 2. Inventory of Reused Identity & Ticket Components

| Component | Repository Path | Reuse Strategy |
| :--- | :--- | :--- |
| **User Entity** | [User.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/entity/User.java) | Reused as foreign key anchor (`user_id` in memberships and audit logs). Zero schema mutation. |
| **Company Entity** | [Company.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/entity/Company.java) | Reused as tenant boundary reference for company-scoped teams and tickets. |
| **Ticket DTO** | [TicketDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/dto/TicketDto.java) | Extended with `assignedTeamId` and `assignedTeamName` while maintaining full backward compatibility. |
| **Assignment DTOs** | [AssignTicketRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/assignment/dto/AssignTicketRequest.java), [TransferTicketRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/assignment/dto/TransferTicketRequest.java), [CurrentAssignmentDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/assignment/dto/CurrentAssignmentDto.java), [TicketOwnershipRecordDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/assignment/dto/TicketOwnershipRecordDto.java) | Extended with target team parameters, previous/new team identifiers, and overloaded constructors to preserve existing tests. |
| **Queue & History Services** | [SupportQueueService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/queue/service/SupportQueueService.java), [TicketHistoryService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/ticket/history/service/TicketHistoryService.java) | Reused for cross-queue validation, routing, workload balancing, and auditable history logging. |

---

## 3. Scope Architecture & Access Boundaries

The platform enforces three distinct scope types without ambiguity:

```mermaid
graph TD
    subgraph "Scope Hierarchy & Isolation"
        GLOBAL["GLOBAL Scope<br/>(Platform-wide, scope_id IS NULL)"]
        COMPANY["COMPANY Scope<br/>(Dedicated Tenant, scope_id = companyId)"]
        TEAM["TEAM Scope<br/>(Departmental Functional Unit)"]
    end

    GLOBAL -->|Permits operations on| GT[Global Intake, Security, Escalations]
    COMPANY -->|Strictly isolated to| CT[Acme Corp Dedicated, Beta Co Support]
    TEAM -->|Requires active membership for| AG[Target Assigned Agents]
```

### Scope Isolation Rules:
1. **GLOBAL Scope**: Platform-level support teams (e.g., Tier 1 Intake, Technical Escalations, Billing Operations, Compliance). Explicitly set with `scope_type = 'GLOBAL'` and `scope_id = NULL`. Global teams can handle platform-wide tickets.
2. **COMPANY Scope**: Dedicated customer-tenant support teams. Explicitly set with `scope_type = 'COMPANY'` and `scope_id = <companyId>`. A team with `COMPANY` scope **strictly requires** a non-blank company identifier. Any ticket or team lacking an explicit company ID **fails closed** and is never assumed to be global.
3. **Cross-Tenant Guardrail**: An agent assigning or transferring a ticket cannot assign it to a team belonging to a different company (`targetTeam.getScopeId().equalsIgnoreCase(ticket.getCompanyId())`). Violation raises `AccessDeniedException`.

---

## 4. Support Team Persistence Model & Schema Parity

### Relational Entity Mappings:
1. [SupportTeamEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamEntity.java):
   - Maps to `support_teams` table (`V234_1`).
   - Fields: `id`, `teamId` (unique business key), `name`, `description`, `department`, `scopeType` (`SupportScopeType`), `scopeId`, `managerUserId`, `managerEmail`, `status`, `createdBy`, `createdAt`, `updatedAt`.
   - Constraints: `@UniqueConstraint(name = "uk_support_team_name_scope", columnNames = {"name", "scope_type", "scope_id"})`.
2. [SupportTeamMembershipEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamMembershipEntity.java):
   - Maps to `support_team_memberships` table (`V234_1`).
   - Fields: `id`, `membershipId` (unique key), `teamId`, `userId`, `userEmail`, `teamRole` (`LEAD`, `SPECIALIST`, `MEMBER`), `status` (`ACTIVE`, `SUSPENDED`, `REMOVED`), `effectiveFrom`, `expiresAt`, `addedBy`, `reason`, `createdAt`, `updatedAt`.
   - Constraints: `@UniqueConstraint(name = "uk_support_team_member", columnNames = {"team_id", "user_id"})`.
3. [SupportTeamAuditLogEntity.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/team/entity/SupportTeamAuditLogEntity.java):
   - Maps to `support_team_audit_log` table (`V234_1`).
   - Fields: `id`, `auditId`, `entityType`, `entityId`, `teamId`, `userId`, `action`, `previousState`, `newState`, `actingAdmin`, `reason`, `timestamp`.

### Database Schema Parity (`schema.sql`):
Appended full DDL with standard `^^^` batch delimiters in [schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/db/schema.sql) matching Flyway migrations `V234_1`, `V237_1`, and `V246_1`:
- `support_teams`
- `support_team_memberships`
- `support_team_audit_log`
- `support_tickets`
- `support_ticket_audits`
- `support_ticket_ownership_history`

---

## 5. Team Membership Lifecycle & Rules

1. **Addition**: New members are registered with `ACTIVE` status and valid reason. Duplicate active memberships in the same team are rejected with `IllegalArgumentException`.
2. **Suspension**: Members may be transitioned to `SUSPENDED` during internal audits or leaves. Suspended members cannot receive ticket assignments.
3. **Removal**: Transitioning to `REMOVED` is a terminal state that revokes all team routing eligibility.
4. **Active Validation**: `isUserMemberOfTeam(userId, teamId)` verifies that the user has an existing membership record with `status = 'ACTIVE'` and non-expired window (`expiresAt == null || expiresAt.isAfter(now)`).

---

## 6. Ticket Assignment & Team Membership Integration

In [SupportAssignmentServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/assignment/service/impl/SupportAssignmentServiceImpl.java):
1. **Team Existence & Status**: When `targetTeamId` is specified during assignment or transfer, the service validates that the team exists and has `ACTIVE` status.
2. **Tenant Matching**: If `targetTeam.getScopeType() == 'COMPANY'`, `targetTeam.getScopeId()` must strictly equal `ticket.getCompanyId()`. Cross-company assignments are blocked.
3. **Membership Enforcement**: The target assignee must be an active member of the specified team (`supportTeamService.isUserMemberOfTeam(targetAgent.getUserId(), targetTeamId)`). Assigning a ticket to an agent outside their designated team raises `AccessDeniedException`.
4. **Ownership History & Operation Tracking**: Cross-team transfers record `opType = "TRANSFER_TEAM"` along with `previousTeamId` and `newTeamId` in [TicketOwnershipRecordDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/support/assignment/dto/TicketOwnershipRecordDto.java).

---

## 7. Audit Trail & Event Streaming

All mutations trigger auditable records:
1. **Team Creation / Update**: Recorded in `support_team_audit_log` with before/after state diffs and acting administrator identities.
2. **Membership Status Changes**: Recorded with timestamp, previous state, new state, acting manager, and justification reason.
3. **Ticket Ownership Changes**: Persisted both to in-memory history tracking and `TicketHistoryService.recordFieldChange` for immutable platform-wide auditability.

---

## 8. Backward Compatibility & Invariant Verification

- **Zero Regressions**: Existing service constructors (`new SupportTeamServiceImpl(...)` and `new SupportAssignmentServiceImpl(...)`) remain 100% functional without Spring context injection for lightning-fast unit testing.
- **Repository Null Safety**: In environments where Spring Data JPA repositories are not injected, services gracefully fall back to the validated in-memory catalog, ensuring legacy tests pass untouched.
- **Fail-Closed Default**: Unknown scopes or null scope IDs for company resources never default to global access.

---

## 9. Verification & Test Results

### 1. Frontend Governance Test Suite:
`frontend/tests/srui09-team-scope-governance.test.mjs`
- Suite 1: JPA Entities for Support Teams, Memberships, and Audit Logs — **PASSED**
- Suite 2: Spring Data JPA Repositories for Team Domain — **PASSED**
- Suite 3: Database Schema Parity in schema.sql for V234_1 Tables — **PASSED**
- Suite 4: DTO Scoping & Team Assignment Extensions — **PASSED**
- Suite 5: Scope Validation & Fail-Closed Boundaries in Services — **PASSED**
Total: 5/5 passed (100%).

All SRUI governance tests (`node --test frontend/tests/srui*.mjs`):
Total: 18/18 passed (100%).

### 2. Backend Integration Test Suite:
`src/test/java/com/hyrrapp/modules/support/team/SupportTeamAndOrganizationalScopeTest.java`
- Team Creation & Scope Validation (Global success, Company success, Fail-closed company scope, Fail-closed global scope, Duplicate name prevention, Multi-tenant scope name allowance) — **PASSED**
- Team Membership Lifecycle (Add member, Prevent duplicate active member, Suspended/removed member exclusion) — **PASSED**
- Scope & Access Boundaries (Global role grants, Company role grants, Cross-tenant isolation denial, Inactive role denial) — **PASSED**
- Ticket Assignment Integration (Valid team and member assignment, Non-member assignment rejection, Cross-company mismatch rejection, Cross-team transfer history recording, Unassign team preservation) — **PASSED**

---

## 10. Transition Contract for SRUI-10

SRUI-09 completes the organizational data model and resource-access boundaries required for **SRUI-10: Support Controller Security, Global Resource Authorization & Method Security Integration**.
- Controllers in SRUI-10 will consume `SupportAuthorizationService`, `SupportSecurityEvaluator`, and `SupportTeamService` to enforce `@PreAuthorize` method-level policies across all 42 REST controllers.
- Parameterized expressions such as `@PreAuthorize("@supportSecurity.hasTeamAccess(#teamId, 'support.team.manage')")` can now resolve live team and membership boundaries deterministically.

