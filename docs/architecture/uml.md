# Application UML reference

This guide connects the implemented HirrApp roles, runtime parts, domain records, and major workflows. It is a map for understanding the system, not a replacement for feature contracts. The diagrams are logical views: confirm endpoint ownership and enabled providers against the selected deployment configuration.

## How to read this guide

- **Actors and capabilities** show who uses the system and which capabilities they reach.
- **Component and deployment views** distinguish the core Spring Boot application from the optional service reactor and its infrastructure.
- **Domain model** shows the principal recruitment records and their relationships; it is intentionally not a complete database ERD.
- **Sequence and state views** show the shared request lifecycle and business transitions.
- Feature-specific details are linked in the [feature catalog](../README.md#feature-documentation).

## Actors and capabilities

```mermaid
flowchart LR
    Candidate([Candidate]) --> Identity[Identity and onboarding]
    Candidate --> Profile[Profile and resume]
    Candidate --> Discovery[Job discovery and recommendations]
    Candidate --> Apply[Applications and referrals]
    Candidate --> Social[Following and messaging]

    Poster([Individual job poster]) --> Jobs[Job creation and management]
    Owner([Company owner or admin]) --> Company[Company verification and governance]
    Owner --> Jobs
    Recruiter([Recruiter]) --> Pipeline[Recruitment pipeline]
    Recruiter --> Interview[Interview scheduling and evaluation]
    HiringManager([Hiring manager]) --> Pipeline
    Interviewer([Interviewer]) --> Interview

    Operator([Platform admin or superadmin]) --> Operations[Moderation, fraud, and platform governance]
    Operator --> Analytics[Analytics, audit, and observability]
    Owner --> Billing[Plans, billing, and entitlements]
    Owner --> Integrations[Provider integrations]
    Candidate --> Notifications[Notifications and preferences]
    Recruiter --> Notifications
```

The UI presents role-oriented workspaces. These are navigation and presentation boundaries; the backend remains responsible for authentication, authorization, and tenant scoping. A user may hold multiple roles, and access depends on the authenticated principal and current company membership.

## Logical component view

```mermaid
flowchart TB
    subgraph Client[Browser clients]
      Workspaces[Role workspaces under frontend/app]
      WebApp[Vite React TypeScript app under frontend/src]
      Shared[Shared API clients and browser utilities]
      Workspaces --> Shared
      WebApp --> Shared
    end

    subgraph Edge[Ingress selection]
      FrontProxy[Frontend static server and reverse proxy]
      ApiGateway[Service reactor API gateway]
    end

    subgraph Core[Core Spring Boot application]
      Security[Security, identity, tenant and request context]
      Domains[Domain modules: jobs, company, application, profile, interview, etc.]
      CrossCutting[Persistence, cache, event bus, scheduling, observability]
      Security --> Domains
      Domains --> CrossCutting
    end

    subgraph Reactor[Optional domain service reactor]
      IdentitySvc[Identity]
      ProfileSvc[Profile]
      JobsSvc[Jobs and applications]
      CompanySvc[Company]
      InterviewSvc[Interview]
      BillingSvc[Billing]
      NotificationSvc[Notification]
      SearchSvc[Search]
      OtherSvc[Messaging, social, recommendation, governance]
      Gateway[Gateway routing and access control]
    end

    subgraph Data[Data and infrastructure]
      Pg[(PostgreSQL)]
      Redis[(Redis, when enabled)]
      Kafka[(Kafka, reactor profile)]
      OpenSearch[(OpenSearch, reactor profile)]
      Files[(Configured document and invoice storage)]
    end

    Providers[External email, OAuth, calendar, payment, ATS providers]
    Client --> FrontProxy
    FrontProxy --> Core
    FrontProxy --> ApiGateway
    ApiGateway --> Core
    ApiGateway --> IdentitySvc
    ApiGateway --> JobsSvc
    ApiGateway --> CompanySvc
    ApiGateway --> InterviewSvc
    ApiGateway --> BillingSvc
    ApiGateway --> NotificationSvc
    ApiGateway --> SearchSvc
    ApiGateway --> OtherSvc
    Core --> Pg
    Core --> Redis
    Core --> Files
    Core --> Providers
    IdentitySvc --> Pg
    JobsSvc --> Pg
    CompanySvc --> Pg
    InterviewSvc --> Pg
    BillingSvc --> Pg
    NotificationSvc --> Pg
    SearchSvc --> Pg
    SearchSvc --> Kafka
    SearchSvc --> OpenSearch
    Reactor --> Providers
```

The repository supports both a core application topology (`docker-compose.yml`) and a service reactor topology (`docker-compose.microservices.yml`). The diagrams show the available architectural pieces, not a claim that every route runs through every service in every environment. The core application contains domain modules even where a corresponding reactor service also exists; consult the deployment and gateway configuration before attributing a live request to one implementation.

## Deployment views

### Core compose profile

```mermaid
flowchart LR
    Browser[Browser] -->|HTTP| Frontend[Frontend container: static UI and reverse proxy]
    Frontend -->|HTTP API| Backend[Core backend container: Spring Boot]
    Backend -->|JDBC| PostgreSQL[(PostgreSQL 16)]
    Backend -->|Cache and coordination when enabled| Redis[(Redis 7)]
    Backend -->|Document, branding, invoice paths| Volume[(Application data volume)]
    Backend -->|Configured outbound calls| External[Mail, payment and OAuth providers]
```

This profile is defined in `docker-compose.yml`. PostgreSQL and Redis have health checks; the backend waits for them. Persistent database, Redis, and application-data volumes are declared by compose.

### Service reactor compose profile

```mermaid
flowchart TB
    Browser[Browser] --> Frontend[Frontend reverse proxy]
    Frontend --> Gateway[Gateway :8080]
    Gateway --> Core[Core backend :8081]
    Gateway --> Notify[Notification :8082]
    Gateway --> Billing[Billing :8083]
    Gateway --> Search[Search :8088]
    Gateway -. routes defined in gateway configuration .-> Additional[Identity, profile, jobs, company, interview and other reactor services]
    Core --> DB[(Shared reactor PostgreSQL)]
    Notify --> DB
    Billing --> DB
    Search --> DB
    Core --> Redis[(Redis)]
    Search --> Kafka[(Kafka)]
    Search --> OpenSearch[(OpenSearch)]
    Core --> Providers[Configured external providers]
    Notify --> Providers
    Billing --> Providers
```

This profile is described by `docker-compose.microservices.yml`. The shown gateway environment explicitly configures core, notification, billing, and search URLs. Other reactor projects exist, but their presence in the Maven build does not establish that compose starts or routes to them. The profile uses a shared PostgreSQL database; it should not be read as per-service database isolation.

## Core domain class view

```mermaid
classDiagram
    class User {
      UUID id
      String email
      String status
    }
    class CandidateProfile {
      UUID id
      String headline
      String location
    }
    class Company {
      UUID id
      String name
      String verificationStatus
    }
    class CompanyMembership {
      UUID id
      String role
      String status
    }
    class Job {
      UUID id
      String title
      String status
      Instant publishedAt
    }
    class JobApplication {
      UUID id
      String status
      Instant submittedAt
    }
    class PipelineStage {
      UUID id
      String name
      int position
    }
    class ApplicationStageHistory {
      UUID id
      Instant changedAt
      String note
    }
    class Interview {
      UUID id
      Instant startsAt
      String status
    }
    class Evaluation {
      UUID id
      String outcome
      String feedback
    }
    class Subscription {
      UUID id
      String status
      Instant periodEnd
    }
    class Notification {
      UUID id
      String channel
      String deliveryStatus
    }

    User "1" --> "0..1" CandidateProfile : owns
    User "1" --> "0..*" CompanyMembership : participates
    Company "1" --> "0..*" CompanyMembership : grants access
    Company "1" --> "0..*" Job : publishes
    User "1" --> "0..*" Job : may post as individual
    User "1" --> "0..*" JobApplication : candidate
    Job "1" --> "0..*" JobApplication : receives
    JobApplication "1" --> "0..*" ApplicationStageHistory : records
    PipelineStage "1" --> "0..*" ApplicationStageHistory : target stage
    JobApplication "1" --> "0..*" Interview : schedules
    Interview "1" --> "0..*" Evaluation : collects
    Company "1" --> "0..*" Subscription : billed account
    User "1" --> "0..*" Notification : recipient
```

This is a conceptual UML class diagram for the central hiring workflow. Optionality and names are logical, not guarantees of exact JPA cardinalities or column names. The source of truth for exact persistence structure is the owning entity, repository, and SQL migration/schema. Applications and stage histories are separate records so the system can retain a reviewable lifecycle; interviews and evaluations are related workflow records. Company membership carries tenant role context used for authorization.

## Shared authenticated request sequence

```mermaid
sequenceDiagram
    actor User
    participant UI as Role workspace and shared API client
    participant Edge as Front proxy or configured API gateway
    participant Filter as Correlation and authentication filters
    participant Controller as Domain controller
    participant Policy as Authorization and tenant policy
    participant Service as Domain service
    participant Repo as Repository
    participant DB as PostgreSQL
    participant SideEffect as Event, notification or provider boundary

    User->>UI: Submit a workflow action
    UI->>Edge: HTTP request with access token and request context
    Edge->>Filter: Forward request to selected backend
    Filter->>Filter: Validate token and establish principal/correlation context
    Filter->>Controller: Continue authenticated request
    Controller->>Policy: Validate input, role, ownership and tenant membership
    Policy-->>Controller: Allow or deny
    Controller->>Service: Invoke domain operation
    Service->>Repo: Read and/or persist domain state
    Repo->>DB: Execute scoped query or transaction
    DB-->>Repo: Rows and commit result
    Repo-->>Service: Domain records
    Service->>SideEffect: Dispatch configured follow-up work when required
    Service-->>Controller: Result
    Controller-->>UI: DTO and HTTP status
    UI-->>User: Render updated state or actionable error
```

Authentication establishes who is making the request; authorization checks whether that principal can perform the operation on the target resource. The browser is not trusted to choose its own user or tenant scope. Validation or permission failures must not perform the requested mutation. Exact filter order and route ownership are defined by the active Spring Security and gateway configuration.

## Candidate application sequence

```mermaid
sequenceDiagram
    actor Candidate
    participant UI as Candidate workspace
    participant Identity as Identity and profile APIs
    participant Search as Job search API
    participant Applications as Application API
    participant Policy as Eligibility and duplicate checks
    participant Pipeline as Recruitment pipeline
    participant DB as PostgreSQL
    participant Events as Configured event/notification path

    Candidate->>UI: Sign in and complete profile
    UI->>Identity: Authenticate and save profile/resume metadata
    Identity->>DB: Persist account, profile and document references
    Candidate->>UI: Search and open a published job
    UI->>Search: Query with filters and visibility context
    Search->>DB: Retrieve visible matching jobs
    DB-->>Search: Matching job summaries
    Search-->>UI: Results and job detail
    Candidate->>UI: Submit application
    UI->>Applications: Send job ID and application details
    Applications->>Policy: Check job status, eligibility, ownership and duplicates
    Policy-->>Applications: Accept or reject with reason
    Applications->>DB: Persist application and initial status
    Applications->>Pipeline: Initialize stage/history when configured
    Pipeline->>DB: Persist initial stage record
    Applications->>Events: Emit configured follow-up notification/event
    Applications-->>UI: Return persisted application state
```

Application acceptance is a backend decision. The client-provided candidate identity, company, and job state are never sufficient proof of access. A provider or notification failure should be handled by its configured retry/recovery boundary and must not silently rewrite the application result.

## Employer and recruiter lifecycle

```mermaid
sequenceDiagram
    actor Employer
    actor Recruiter
    participant Company as Company and verification APIs
    participant Jobs as Job management APIs
    participant Review as Eligibility/moderation policy
    participant Applications as Candidate application API
    participant Pipeline as Recruitment pipeline
    participant Interview as Interview and evaluation APIs
    participant DB as PostgreSQL

    Employer->>Company: Create company and submit verification evidence
    Company->>DB: Persist tenant, membership and verification case
    Company-->>Employer: Return current verification state
    Employer->>Jobs: Create and submit job draft
    Jobs->>Review: Check poster permission, verification and job policy
    Review->>DB: Persist review/audit decision when applicable
    Review-->>Jobs: Eligibility or review outcome
    Jobs->>DB: Persist allowed job state and publication metadata
    Candidate->>Jobs: Discover published job
    Jobs-->>Candidate: Return published job details
    Candidate->>Applications: Submit eligible application
    Applications->>DB: Persist accepted application
    Recruiter->>Pipeline: Open tenant-scoped application pipeline
    Pipeline->>DB: Read applications and stage history under membership scope
    Recruiter->>Pipeline: Advance application to permitted stage
    Pipeline->>DB: Persist transition and history
    Recruiter->>Interview: Schedule interview and invite participants
    Interview->>DB: Persist interview and participant state
    Recruiter->>Interview: Request evaluation/record hiring decision
    Interview->>DB: Persist evaluation and decision references
```

The complete process includes review queues, configurable screening, fraud checks, subscriptions, invitations, and provider integrations as applicable. A submission or requested transition does not itself mean approval; downstream state is determined by the persisted policy result.

## Application and job state machines

```mermaid
stateDiagram-v2
    [*] --> Draft
    Draft --> Submitted: submit for review
    Draft --> Published: publish when policy permits
    Submitted --> Published: approved / eligible
    Submitted --> Rejected: rejected
    Rejected --> Draft: revise and resubmit
    Published --> Paused: owner pauses
    Paused --> Published: owner resumes when eligible
    Published --> Closed: close or expire
    Paused --> Closed: close or expire
    Closed --> [*]
```

The diagram shows common job lifecycle concepts. Actual allowed transitions, automatic scheduling, moderation requirements, and status names vary by job policy and are implemented in the jobs domain. Always check the current job service and API contract before relying on a transition.

```mermaid
stateDiagram-v2
    [*] --> Received: accepted application
    Received --> Screening: begin review
    Screening --> Interview: advance
    Screening --> Rejected: decline
    Interview --> Decision: evaluations complete
    Interview --> Rejected: decline
    Decision --> Offer: select candidate
    Decision --> Rejected: decline
    Offer --> Hired: offer accepted
    Offer --> Rejected: offer declined/withdrawn
    Received --> Withdrawn: candidate withdraws
    Screening --> Withdrawn: candidate withdraws
    Interview --> Withdrawn: candidate withdraws
    Hired --> [*]
    Rejected --> [*]
    Withdrawn --> [*]
```

This is an explanatory pipeline, not an exhaustive enum. Real pipelines may add, remove, or rename stages, and transitions should be checked against tenant configuration and the application service's transition rules. Stage history is the audit trail for how an application reached its current state.

## Events, notifications, and provider delivery

```mermaid
sequenceDiagram
    participant Domain as Owning domain service
    participant Store as Transactional repository
    participant Bus as Event bus or delivery queue
    participant Worker as Bounded asynchronous worker
    participant Notification as Notification service
    participant Provider as Email, calendar, payment or ATS provider
    participant Recovery as Retry/reconciliation path

    Domain->>Store: Commit business state and delivery intent where supported
    Store-->>Domain: Commit result
    Domain->>Bus: Publish/submit configured event or task
    Bus-->>Worker: Deliver work
    Worker->>Notification: Build recipient-specific notification when applicable
    Notification->>Provider: Call provider using server-side configuration
    Provider-->>Notification: Success or transient/permanent failure
    Notification-->>Worker: Normalized delivery outcome
    Worker->>Store: Record attempt, status and safe diagnostics
    Worker-->>Recovery: Schedule retry or reconciliation on recoverable failure
```

Event and provider delivery are configuration-dependent. The event-bus and notification modules contain their own contracts; use their feature guides for retry limits, deduplication, signature verification, and recovery details. Provider credentials and raw secrets never belong in browser responses or diagnostic payloads.

## Feature module map

The following map groups the documented features by responsibility. Each feature's flow guide contains its local process diagram; this avoids implying that every feature is one synchronous call chain.

| Area | Documented capabilities |
|---|---|
| Identity and access | [Auth](../features/auth/flow.md), [Identity](../features/identity/flow.md), [User](../features/user/flow.md), [Preference](../features/preference/flow.md) |
| Candidate experience | [Candidate](../features/candidate/flow.md), [Resume intelligence](../features/resume-intelligence/flow.md), [Search](../features/search/flow.md), [Recommendation](../features/recommendation/flow.md), [Follow](../features/follow/flow.md), [Referral](../features/referral/flow.md) |
| Hiring | [Company](../features/company/flow.md), [Jobs](../features/jobs/flow.md), [Application](../features/application/flow.md), [Recruiter](../features/recruiter/flow.md), [Recruitment](../features/recruitment/flow.md), [Hiring manager](../features/hiring-manager/flow.md), [Interview](../features/interview/flow.md), [Interviewer](../features/interviewer/flow.md), [Evaluation](../features/evaluation/flow.md), [Screening](../features/screening/flow.md) |
| Platform operations | [Superadmin](../features/superadmin/flow.md), [Fraud queue](../features/fraud-queue/flow.md), [Fraud governance](../features/fraud-governance/flow.md), [Fraud ring](../features/fraud-ring/flow.md), [Anomaly](../features/anomaly/flow.md), [Analytics](../features/analytics/flow.md), [Dashboard](../features/dashboard/flow.md), [Duplicate](../features/duplicate/flow.md), [Velocity](../features/velocity/flow.md) |
| Commerce and integration | [Billing](../features/billing/flow.md), [Integration](../features/integration/flow.md), [Calendar](../features/calendar/flow.md), [Email](../features/email/flow.md), [Webhook](../features/webhook/flow.md), [Notification](../features/notification/flow.md) |
| Shared runtime | [Automation](../features/automation/flow.md), [Cache](../features/cache/flow.md), [Communications](../features/communications/flow.md), [Event bus](../features/event-bus/flow.md), [Feature flags](../features/feature-flags/flow.md), [Messaging](../features/messaging/flow.md), [Persistence](../features/persistence/flow.md), [Websocket](../features/websocket/flow.md) |

## Keeping these diagrams accurate

Update the relevant diagram when a change alters a role boundary, service route, domain relationship, state transition, or integration lifecycle. Link the change to the owning feature's `backend.md`, `contracts-security-data.md`, and flow guide. Verify component and deployment claims against `docker-compose*.yml`, `services/pom.xml`, service configuration, and deployment manifests. The UML is an explanatory view; API DTOs, authorization policies, migrations, and executable configuration remain authoritative.
