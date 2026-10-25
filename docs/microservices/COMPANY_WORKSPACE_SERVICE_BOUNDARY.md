# COMPANY & WORKSPACE SERVICE BOUNDARY SPECIFICATION

**Service Name:** `hyrrapp-company-service`  
**Port:** 8086  
**Authoritative Domain:** Company & Workspace Operations  
**Package:** `com.hyrrapp.company`  

---

## 1. Domain Ownership Scope

The Company & Workspace Service is the **sole authoritative owner** of the company and workspace domain within the HirrApp enterprise platform.

### 1.1 Owned Entities and Capabilities
1. **Company Profiles & Settings:**
   - Legal company name, slug, domain, website, logo URL, description, industry, company size, headquarters address.
   - Company verification status (`UNVERIFIED`, `PENDING`, `VERIFIED`, `REJECTED`).
   - Company lifecycle state (`ACTIVE`, `SUSPENDED`, `DEACTIVATED`).
2. **Workspaces & Recruiting Partitions:**
   - Workspace creation, naming, slugification, and settings.
   - Workspace lifecycle state (`ACTIVE`, `SUSPENDED`, `ARCHIVED`).
   - Default workspace auto-provisioning and designation (`isDefault = true`).
3. **Company Memberships:**
   - Binding between authenticated user identities (`userId`) and companies (`companyId`).
   - Authoritative company-level role assignment:
     - `COMPANY_OWNER`: Supreme tenant authority, ownership transfer, destructive actions.
     - `COMPANY_ADMIN`: Administrative operations, settings, invitations, workspace management.
     - `RECRUITER`: Recruiting workflows across assigned workspaces.
     - `HIRING_MANAGER`: Reviewing candidates and participating in hiring workflows.
     - `INTERVIEWER`: Scorecard evaluation and interview participation.
4. **Workspace Memberships:**
   - Binding between company members and specific workspaces with `WorkspaceRole`:
     - `WORKSPACE_ADMIN`: Full administrative control over the workspace.
     - `RECRUITER`: Sourcing and managing jobs/applications within the workspace.
     - `HIRING_MANAGER`: Reviewing workspace applications and candidates.
     - `MEMBER`: General read/participatory access.
5. **Invitations & Onboarding:**
   - Creating member invitations with role pre-assignment.
   - Cryptographic token generation (raw token sent to user, SHA-256 hash stored in DB).
   - Expiration validation (7 days default), revocation, and acceptance.
6. **Company Ownership Transfer:**
   - Formal, auditable transfer of the `COMPANY_OWNER` role from one active member to another.
   - Demotion of the previous owner to `COMPANY_ADMIN` to preserve operational continuity.
7. **Audit Trail:**
   - Immutable records of company and workspace administrative events.

---

## 2. Explicitly Excluded Responsibilities

The Company & Workspace Service **must never** absorb responsibilities owned by other microservices:

| Domain | Excluded Responsibility | Authoritative Owner | Cross-Service Interaction Pattern |
|:---|:---|:---|:---|
| **Identity** | User credentials, password hashing, token issuance, user profile | `hyrrapp-identity-service` & `hyrrapp-profile-service` | User identity referenced purely via scalar `userId` (Long). |
| **Jobs** | Job postings, job descriptions, publication status, quotas, dynamic form engine | `hyrrapp-job-service` (Module 31) | Job Service queries `/internal/v1/company/{companyId}/workspaces/{workspaceId}/validate` to ensure tenant validity. |
| **Applications** | Candidate applications, answers, review stages, pipeline movement | `hyrrapp-application-service` (Module 32) | Application Service references `companyId` and `workspaceId` as scalar IDs. |
| **Interviews** | Interview schedules, participant availability, meeting rooms | `hyrrapp-interview-service` (Module 34) | References company/workspace scalars. |
| **Billing** | Subscription tiers, payment records, posting allowances, plan limits | `hyrrapp-billing-service` | Company Service does not calculate billing quotas. Authoritative limits (Free: 1, Premium: 15, Pro: 30) are checked by Job Service against Billing. |
| **Notifications** | Sending transactional emails, SMS, in-app push | `hyrrapp-notification-service` | Async domain events published via Kafka or transactional outbox. |

---

## 3. Communication Boundaries

```mermaid
flowchart TD
    Client[Browser / Client SPA] -->|HTTPS Bearer JWT| Gateway[API Gateway :8080]
    Gateway -->|Routes /api/company/**
/api/v1/workspaces/**| CompanySvc[Company Service :8086]
    
    subgraph Internal Domain Services
        JobSvc[Job Service :8087] -->|GET /internal/v1/company/.../validate
X-Internal-Service-Key| CompanySvc
        AppSvc[Application Service] -->|GET /internal/v1/company/.../members/.../role
X-Internal-Service-Key| CompanySvc
    end

    CompanySvc -.->|Kafka / Outbox
company.events.v1| NotificationSvc[Notification Service]
```

### 3.1 Synchronous Ingress APIs
- **Client Endpoints:** Bearer JWT required, authenticated via `CompanyJwtAuthenticationFilter`.
- **Internal S2S Endpoints:** `X-Internal-Service-Key` HMAC authentication required, authenticated via `InternalCompanyAuthFilter`.

### 3.2 Asynchronous Egress Events
Published to Kafka topic `company.events.v1`:
- `CompanyCreatedEvent`
- `CompanyUpdatedEvent`
- `WorkspaceCreatedEvent`
- `MemberInvitedEvent`
- `OwnershipTransferredEvent`

---

## 4. Tenant Isolation Assumptions
1. **Tenant Anchor:** `companyId` is the supreme tenant anchor. All workspaces, members, and invitations must be explicitly bound to a `companyId`.
2. **Zero Ambient Tenancy:** Tenancy is never inferred from path parameters without verifying that the authenticated caller is an active member of that company.
3. **Workspace Boundary:** A workspace member must first be an active member of the parent company. A user cannot belong to a workspace without company membership.
