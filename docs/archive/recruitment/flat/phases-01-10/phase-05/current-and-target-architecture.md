# HirrApp — Module 05 Deliverable F: Current & Target Architecture Specifications

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable F — Current & Target Architecture Specifications
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Enterprise Systems Architect
- **Status:** APPROVED / CANONICAL ARCHITECTURE VISUALIZATIONS

### Executive Overview
This document delivers the architectural schematics and transition blueprints for HirrApp's recruitment system. It documents the verified current codebase architecture, defines the target modular monolith architecture, models data ownership, maps the conceptual application-to-hiring lifecycle, and outlines the phased future service extraction path.

---

## 2. Diagram 1: Domain Context Map

```mermaid
graph TD
    subgraph Candidate Facing
        CandidateBC[Candidate Profile Context]
        AppSubmissionBC[Application Submission Context]
        CandidateCommsBC[Candidate Portal Context]
    end

    subgraph Core ATS & Workflow
        PipelineBC[Recruitment Pipeline Context]
        AppLifecycleBC[Application Lifecycle Context]
        ScreeningBC[Screening & Assessment Context]
        InterviewCoordBC[Interview Coordination Context]
        ScorecardBC[Evaluation & Scorecard Context]
        DecisionBC[Hiring Decision Context]
        OfferBC[Offer Management Context]
        PreHireBC[Pre-Hire Verification Context]
    end

    subgraph Enterprise Governance & Analytics
        TenantBC[Company & Tenant Context]
        OutboxBC[Transactional Outbox Context]
        AnalyticsBC[Recruitment Analytics Context]
        AuditBC[Compliance & Audit Context]
    end

    CandidateBC -->|Submits to| AppSubmissionBC
    AppSubmissionBC -->|Creates| AppLifecycleBC
    AppLifecycleBC -->|Organized by| PipelineBC
    AppLifecycleBC -->|Screened by| ScreeningBC
    AppLifecycleBC -->|Scheduled in| InterviewCoordBC
    InterviewCoordBC -->|Evaluated in| ScorecardBC
    ScorecardBC -->|Synthesized in| DecisionBC
    DecisionBC -->|Triggers| OfferBC
    OfferBC -->|Accepted triggers| PreHireBC
    PreHireBC -->|Clears final hire on| AppLifecycleBC
    AppLifecycleBC -->|Publishes to| OutboxBC
    OutboxBC -->|Feeds| AnalyticsBC
    OutboxBC -->|Feeds| AuditBC
    TenantBC -.->|Enforces isolation on| Core ATS & Workflow
```

---

## 3. Diagram 2: Current Architecture (Verified in Repository)

```mermaid
graph TD
    subgraph Client Layer (Browser)
        UI_Recruiter[Recruiter Kanban static/app/recruiter]
        UI_Interviewer[Interviewer static/app/interviewer]
        UI_HM[Hiring Manager static/app/hiring-manager]
        UI_Candidate[Candidate static/app/user]
    end

    subgraph Spring Boot 3.3.3 Modular Monolith (Port 8080)
        SecFilter[SecurityConfig & JwtAuthenticationFilter]
        RateLimit[RateLimitingFilter]
        
        subgraph Direct Web Controllers
            Ctrl_App[JobApplicationController]
            Ctrl_Pipe[ApplicationPipelineController]
            Ctrl_HM[HiringManagerController - DIRECT STATUS MUTATION]
            Ctrl_Int[InterviewController - RECRUITER SEARCH BUG]
            Ctrl_Screen[ScreeningCriteriaController]
        end

        subgraph In-Memory Service Implementations
            Svc_App[JobApplicationServiceImpl]
            Svc_Int[InterviewServiceImpl]
            Svc_Collab[HiringCollaborationServiceImpl]
            AccessPolicy[CompanyAccessPolicyService]
        end

        subgraph Shared JPA Layer (Hibernate 6)
            Entity_App[JobApplication @ManyToOne User, Job, Company]
            Entity_Int[Interview @ManyToOne JobApplication]
            Entity_Stages[RecruitmentStage]
            Entity_Screen[JobScreeningCriteria]
            Entity_Decision[HiringDecision V88_1 - BYPASSED]
            Note_Offer[CRITICAL GAP: JobOffer Entity MISSING]
        end
    end

    subgraph Persistence Layer
        PG[(PostgreSQL 16 on Port 5432)]
        Redis[(Redis 7 on Port 6379)]
    end

    UI_Recruiter --> SecFilter
    UI_Interviewer --> SecFilter
    UI_HM --> SecFilter
    UI_Candidate --> SecFilter
    SecFilter --> RateLimit
    RateLimit --> Direct Web Controllers
    Ctrl_App --> Svc_App
    Ctrl_Pipe --> Svc_App
    Ctrl_HM --> Svc_App
    Ctrl_Int --> Svc_Int
    Ctrl_Screen --> Svc_Collab
    Svc_App --> Entity_App
    Svc_Int --> Entity_Int
    Entity_App --> PG
    Entity_Int --> PG
    Entity_Stages --> PG
    RateLimit --> Redis
```

---

## 4. Diagram 3: Target Logical Architecture (Modular Monolith)

```mermaid
graph TD
    subgraph Client Web Applications
        UI_Candidate[Candidate Portal & Offer Signing]
        UI_Recruiter[Recruiter Kanban & Pipeline Workflow]
        UI_Interviewer[Interviewer Scorecard & Blind Review]
        UI_HM[Hiring Manager Committee & Decision Desk]
    end

    subgraph Edge & Security Gate
        Gateway[API Gateway / Namespace Routing]
        AuthPolicy[CompanyAccessPolicyService & Redis Session Cache]
    end

    subgraph Core Domain Bounded Contexts (Java Packages)
        subgraph Application Domain
            WorkflowSvc[RecruitmentWorkflowService - SINGLE WRITER]
            AppAggregate[JobApplication Aggregate - Scalar IDs]
        end

        subgraph Screening Domain
            ScreenSvc[ScreeningRulesEngine]
            ScreenAggregate[ScreeningCriteria Aggregate]
        end

        subgraph Interview Domain
            InterviewSvc[InterviewSchedulingService]
            InterviewAggregate[Interview Aggregate with companyId]
            ScorecardAggregate[Scorecard Aggregate with is_locked]
        end

        subgraph Decision & Offer Domain
            DecisionSvc[HiringDecisionConsensusEngine]
            OfferSvc[JobOfferService - V91_1 Entity]
            PreHireSvc[PreHireVerificationService]
        end

        subgraph Infrastructure & Events
            OutboxSvc[TransactionalOutboxService]
        end
    end

    subgraph Shared Physical Infrastructure
        PostgreSQL[(PostgreSQL 16 Single Schema)]
        RedisCache[(Redis 7 Sliding TTL Cache)]
        Worker[Outbox Background Poller / Dispatcher]
    end

    Client Web Applications --> Gateway
    Gateway --> AuthPolicy
    AuthPolicy --> WorkflowSvc
    AuthPolicy --> ScreenSvc
    AuthPolicy --> InterviewSvc
    AuthPolicy --> DecisionSvc
    AuthPolicy --> OfferSvc
    WorkflowSvc --> AppAggregate
    WorkflowSvc --> OutboxSvc
    InterviewSvc --> InterviewAggregate
    InterviewSvc --> ScorecardAggregate
    DecisionSvc --> OfferSvc
    OfferSvc --> PreHireSvc
    AppAggregate --> PostgreSQL
    InterviewAggregate --> PostgreSQL
    OutboxSvc --> PostgreSQL
    PostgreSQL -.->|Poll| Worker
    Worker --> RedisCache
```

---

## 5. Diagram 4: Future Service Extraction Map (Phased Strangler Fig)

```mermaid
graph LR
    subgraph Monolith Core (Phases 1 - 4)
        MonolithCore[HirrApp Core Monolith: Applications, Pipelines, Requisitions, Users]
    end

    subgraph Phase 4 Extraction (Edge Read/IO Services)
        WorkerNotification[Notification Service - Asynchronous Outbox Worker]
        WorkerAnalytics[Recruitment Analytics Service - Read-Model Replica]
    end

    subgraph Phase 5 Extraction (Isolated Lifecycle Domain)
        ServiceOffer[Offer & Contract Service - JobOffer & PreHire]
    end

    subgraph Phase 6 Extraction (Independent Bounded Contexts)
        ServiceInterview[Interview & Calendar Coordination Service]
        ServiceCandidate[Candidate Career Passport Service]
    end

    MonolithCore -.->|Outbox Events| WorkerNotification
    MonolithCore -.->|CDC / Outbox| WorkerAnalytics
    MonolithCore -.->|Rest Contract| ServiceOffer
    MonolithCore -.->|Domain Events| ServiceInterview
    MonolithCore -.->|OAuth / OIDC| ServiceCandidate
```

---

## 6. Diagram 5: Data Ownership Map

```mermaid
graph TD
    subgraph Authoritative Data Owners
        UserDomain[User / Identity Domain]
        CandidateDomain[Candidate Domain]
        JobDomain[Jobs Domain]
        AppDomain[Application Domain]
        InterviewDomain[Interview Domain]
        DecisionDomain[Recruitment Domain]
        OfferDomain[Offer Domain - Target]
        PreHireDomain[Pre-Hire Domain - Target]
    end

    subgraph Database Tables (PostgreSQL 16)
        T_Users[(users)]
        T_Profiles[(candidate_profiles, resumes)]
        T_Jobs[(job_postings)]
        T_Apps[(job_applications, submission_ledger, stages)]
        T_Interviews[(interviews, interview_evaluations)]
        T_Decisions[(hiring_decisions, screening_criteria)]
        T_Offers[(job_offers, offer_versions)]
        T_PreHire[(pre_hire_verifications)]
    end

    UserDomain ==>|Sole Writer| T_Users
    CandidateDomain ==>|Sole Writer| T_Profiles
    JobDomain ==>|Sole Writer| T_Jobs
    AppDomain ==>|Sole Writer| T_Apps
    InterviewDomain ==>|Sole Writer| T_Interviews
    DecisionDomain ==>|Sole Writer| T_Decisions
    OfferDomain ==>|Sole Writer| T_Offers
    PreHireDomain ==>|Sole Writer| T_PreHire

    AppDomain -.->|Reads candidateId| UserDomain
    AppDomain -.->|Reads jobId| JobDomain
    InterviewDomain -.->|Reads applicationId| AppDomain
    OfferDomain -.->|Reads applicationId| AppDomain
    PreHireDomain -.->|Reads offerId| OfferDomain
```

---

## 7. Diagram 6: Application-to-Hiring Domain Flow

```mermaid
stateDiagram-v2
    [*] --> APPLIED : Candidate submits via JobApplicationSubmissionService
    APPLIED --> SCREENING : Recruiter advances to initial screening
    SCREENING --> SHORTLISTED : Candidate passes screening rubric (Score >= 70%)
    SCREENING --> REJECTED : Fails screening rubric (No authorized override)
    SHORTLISTED --> INTERVIEW : Recruiter schedules Round 1 interview
    
    state INTERVIEW {
        [*] --> RoundScheduled
        RoundScheduled --> InterviewCompleted : Session conducted
        InterviewCompleted --> ScorecardSubmitted : Evaluator submits score (Locked)
        ScorecardSubmitted --> NextRoundScheduled : Passing evaluation
        ScorecardSubmitted --> ConsensusReady : All rounds completed
    }

    INTERVIEW --> OFFER_PENDING : Hiring Committee approves formal decision
    INTERVIEW --> REJECTED : Unsatisfactory panel evaluation
    
    state OFFER_PENDING {
        [*] --> OfferDrafted
        OfferDrafted --> PendingCompApproval : Salary > band
        PendingCompApproval --> OfferDelivered : Exec approved
        OfferDrafted --> OfferDelivered : Within band
        OfferDelivered --> UnderNegotiation : Candidate counters (v2 created)
        OfferDelivered --> OfferExpired : Expiration timer reaches zero
        OfferDelivered --> OfferAccepted : Candidate signs electronically
    }

    OFFER_PENDING --> PRE_HIRE_VERIFICATION : Candidate accepted offer
    
    state PRE_HIRE_VERIFICATION {
        [*] --> ChecksPending
        ChecksPending --> ChecksCleared : Background/Ref check passed
        ChecksPending --> ChecksFailed : Discrepancy detected
    }

    PRE_HIRE_VERIFICATION --> HIRED : PreHire cleared + Openings decremented (REC-005)
    PRE_HIRE_VERIFICATION --> REJECTED : Pre-hire verification failed
    
    APPLIED --> WITHDRAWN : Candidate voluntarily withdraws
    SCREENING --> WITHDRAWN : Candidate voluntarily withdraws
    SHORTLISTED --> WITHDRAWN : Candidate voluntarily withdraws
    INTERVIEW --> WITHDRAWN : Candidate voluntarily withdraws
    OFFER_PENDING --> WITHDRAWN : Candidate voluntarily withdraws

    HIRED --> [*] : TERMINAL (Immutable)
    REJECTED --> [*] : TERMINAL (180-Day Cooldown REC-001)
    WITHDRAWN --> [*] : TERMINAL (Reapplication Allowed)
```

