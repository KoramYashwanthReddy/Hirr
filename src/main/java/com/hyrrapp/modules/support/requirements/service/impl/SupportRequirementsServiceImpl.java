package com.hyrrapp.modules.support.requirements.service.impl;

import com.hyrrapp.modules.support.requirements.dto.*;
import com.hyrrapp.modules.support.requirements.entity.*;
import com.hyrrapp.modules.support.requirements.repository.*;
import com.hyrrapp.modules.support.requirements.service.SupportRequirementsService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportRequirementsServiceImpl implements SupportRequirementsService {

    private final SupportRequirementRepository requirementRepository;
    private final SupportWorkflowRepository workflowRepository;
    private final SupportRolePermissionRepository rolePermissionRepository;
    private final SupportDecisionRegisterRepository decisionRegisterRepository;

    @PostConstruct
    public void initRequirementsBaselineIfEmpty() {
        try {
            if (requirementRepository.count() == 0) {
                log.info("Initializing Module 2 Enterprise Support Requirements Catalog and Specifications...");
                seedRequirementsCatalog();
            }
            if (workflowRepository.count() == 0) {
                log.info("Initializing Module 2 Support Workflow Catalog...");
                seedWorkflows();
            }
            if (rolePermissionRepository.count() == 0) {
                log.info("Initializing Module 2 Support Role-Permission Matrix...");
                seedRolePermissions();
            }
            if (decisionRegisterRepository.count() == 0) {
                log.info("Initializing Module 2 Support Decision and Conflict Register...");
                seedDecisionRegister();
            }
        } catch (Exception e) {
            log.warn("Could not seed requirements catalog on startup: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public RequirementsSummaryDto getSummaryMetrics() {
        long total = requirementRepository.count();
        long functional = requirementRepository.countByCategory(RequirementCategory.FUNCTIONAL);
        long nonFunctional = requirementRepository.countByCategory(RequirementCategory.NON_FUNCTIONAL);
        long security = requirementRepository.countByCategory(RequirementCategory.SECURITY);
        long businessRules = requirementRepository.countByCategory(RequirementCategory.BUSINESS_RULE);
        long workflows = requirementRepository.countByCategory(RequirementCategory.WORKFLOW);

        List<SupportRequirementEntity> allReqs = requirementRepository.findAllByOrderByIdAsc();

        Map<String, Long> byPriority = allReqs.stream()
                .collect(Collectors.groupingBy(r -> r.getPriority().name(), Collectors.counting()));
        Map<String, Long> byStatus = allReqs.stream()
                .collect(Collectors.groupingBy(r -> r.getStatus().name(), Collectors.counting()));
        Map<String, Long> byDomain = allReqs.stream()
                .collect(Collectors.groupingBy(SupportRequirementEntity::getResponsibleDomain, Collectors.counting()));

        long mapped = allReqs.stream()
                .filter(r -> r.getPrimaryModule() != null && !r.getPrimaryModule().isBlank())
                .count();

        long withCriteria = allReqs.stream()
                .filter(r -> r.getAcceptanceCriteria() != null && !r.getAcceptanceCriteria().isBlank())
                .count();

        long pendingDecisions = decisionRegisterRepository.count();
        long conflicts = decisionRegisterRepository.findByCategoryOrderByIdAsc(DecisionCategory.REQUIREMENT_CONFLICT).size();

        double criteriaCoverage = total > 0 ? ((double) withCriteria / total) * 100.0 : 0.0;
        double roadmapCoverage = total > 0 ? ((double) mapped / total) * 100.0 : 0.0;

        return RequirementsSummaryDto.builder()
                .totalRequirements(total)
                .functionalRequirements(functional)
                .nonFunctionalRequirements(nonFunctional)
                .securityRequirements(security)
                .businessRuleRequirements(businessRules)
                .workflowRequirements(workflows)
                .mappedToRoadmapModules(mapped)
                .missingAcceptanceCriteria(total - withCriteria)
                .awaitingDecisions(pendingDecisions)
                .unresolvedConflicts(conflicts)
                .requirementsByPriority(byPriority)
                .requirementsByStatus(byStatus)
                .requirementsByDomain(byDomain)
                .criteriaCoveragePercentage(Math.round(criteriaCoverage * 10.0) / 10.0)
                .roadmapMappingPercentage(Math.round(roadmapCoverage * 10.0) / 10.0)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SupportRequirementDto> searchRequirements(
            RequirementCategory category,
            RequirementPriority priority,
            RequirementStatus status,
            String role,
            String module,
            String query,
            Pageable pageable
    ) {
        return requirementRepository.searchRequirements(category, priority, status, role, module, query, pageable)
                .map(this::mapRequirementToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public SupportRequirementDto getRequirementById(String reqId) {
        SupportRequirementEntity entity = requirementRepository.findByReqId(reqId)
                .orElseThrow(() -> new IllegalArgumentException("Requirement not found: " + reqId));
        return mapRequirementToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportWorkflowDto> listWorkflows(WorkflowCategory category) {
        List<SupportWorkflowEntity> list = (category != null)
                ? workflowRepository.findByCategoryOrderByIdAsc(category)
                : workflowRepository.findAllByOrderByIdAsc();
        return list.stream().map(this::mapWorkflowToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SupportWorkflowDto getWorkflowById(String workflowId) {
        SupportWorkflowEntity entity = workflowRepository.findByWorkflowId(workflowId)
                .orElseThrow(() -> new IllegalArgumentException("Workflow not found: " + workflowId));
        return mapWorkflowToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportRolePermissionDto> listRolePermissions(String role, String domain, PermissionState state) {
        return rolePermissionRepository.filterPermissions(role, domain, state).stream()
                .map(this::mapRolePermissionToDto)
                .collect(Collectors.toList());
    }

    @Override
    public RoadmapTraceabilityDto get120ModuleTraceability() {
        return buildRoadmapTraceability();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SupportDecisionRegisterDto> listDecisionRegister(String status) {
        List<SupportDecisionRegisterEntity> list = (status != null && !status.isBlank())
                ? decisionRegisterRepository.findByStatusOrderByIdAsc(status)
                : decisionRegisterRepository.findAllByOrderByIdAsc();
        return list.stream().map(this::mapDecisionToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public SupportRequirementDto updateRequirementStatus(String reqId, UpdateRequirementStatusRequest request, String actor) {
        SupportRequirementEntity entity = requirementRepository.findByReqId(reqId)
                .orElseThrow(() -> new IllegalArgumentException("Requirement not found: " + reqId));

        log.info("Updating status of requirement [{}] from [{}] to [{}] by [{}]",
                reqId, entity.getStatus(), request.getStatus(), actor);

        entity.setStatus(request.getStatus());
        entity.setVersion(entity.getVersion() + 1);
        SupportRequirementEntity saved = requirementRepository.save(entity);
        return mapRequirementToDto(saved);
    }

    // =========================================================================
    // SEED DATA INITIALIZERS
    // =========================================================================

    private void seedRequirementsCatalog() {
        List<SupportRequirementEntity> reqs = new ArrayList<>();

        // Functional Requirements
        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0001")
                .title("Role-Aware Support Ticket Creation Portal")
                .description("Provide authenticated users (Candidate, Employer, Recruiter) role-contextualized support request creation with pre-populated company context and guided category trees.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Reduce ticket triage time and capture complete domain context at first submission.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Customer Support Portal")
                .relevantActors("USER, COMPANY_OWNER, COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER")
                .preconditions("User is authenticated via HirrApp JWT.")
                .expectedBehavior("Presents relevant categories (e.g. Application Status for Candidate, Invoicing for Owner). Captures subject, description, priority expectation, and optional attachments.")
                .expectedOutcome("Ticket created in NEW status, assigned tracking reference, and queued for triage.")
                .dependencies("Auth Module, Tenant Context")
                .securityConsiderations("Tenant isolation: Company members can only create tickets within their active company context. Candidate tickets are strictly candidate-owned.")
                .acceptanceCriteria("Given an authenticated Recruiter belonging to Company A, When they submit a support ticket regarding a job posting, Then the ticket is created with company_id = Company A, actor = RECRUITER, status = NEW, and an immutable audit event is posted.")
                .verificationMethod("AUTOMATED_INTEGRATION_TEST")
                .primaryModule("Module 26: Customer Support Portal & Ticket Submission")
                .supportingModules("Module 21, Module 22")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0002")
                .title("Support Agent Queue Management & Skill-Based Routing")
                .description("Intelligent routing of tickets into specialized queues (Billing, Tech, General, Trust & Safety) based on category, tenant tier, and agent availability.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Optimize agent utilization and minimize first-response time.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Queue Management & Routing")
                .relevantActors("SUPPORT_AGENT, SUPPORT_MANAGER, SUPPORT_ADMIN")
                .preconditions("Ticket is in TRIAGED or OPEN state with valid category.")
                .expectedBehavior("Dispatches ticket to appropriate queue. Uses round-robin or least-loaded agent assignment among online agents possessing the required skill tag.")
                .expectedOutcome("Ticket status transitions to ASSIGNED; assigned agent notified via in-app banner and email.")
                .dependencies("SUP-FR-0001, Role Permissions")
                .securityConsiderations("Agents can only be assigned tickets within queues they are explicitly authorized to handle.")
                .acceptanceCriteria("Given a ticket with category 'BILLING_DISPUTE', When queue routing executes, Then the ticket is routed to the Billing Queue and assigned exclusively to an agent with role BILLING_SUPPORT_SPECIALIST.")
                .verificationMethod("AUTOMATED_INTEGRATION_TEST")
                .primaryModule("Module 31: Agent Workspace, Queue Management & Routing Engine")
                .supportingModules("Module 32, Module 33")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0003")
                .title("Threaded Ticket Conversations with Public vs. Internal Note Separation")
                .description("Support threaded bi-directional messaging between customer and support agents with strict segregation of customer-visible replies and internal staff-only notes.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Enable frictionless customer dialogue while preserving confidential agent investigation records.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Conversations & Messages")
                .relevantActors("USER, SUPPORT_AGENT, SUPPORT_MANAGER, TECHNICAL_SUPPORT_ENGINEER")
                .preconditions("Ticket exists and agent has access permissions.")
                .expectedBehavior("Public messages broadcast to customer via email and in-app notification. Internal notes are visible only to support staff and never serialized in customer APIs.")
                .expectedOutcome("Message added to conversation timeline with author, timestamp, visibility tag, and audit record.")
                .dependencies("SUP-FR-0001, Notification Module")
                .securityConsiderations("Data leakage prevention: REST serializer must omit internal notes on any customer-facing endpoint.")
                .acceptanceCriteria("Given an agent posts an internal note on Ticket #1001, When the ticket conversation is requested by the ticket owner (Candidate/Recruiter), Then the response array contains 0 internal notes.")
                .verificationMethod("AUTOMATED_SECURITY_TEST")
                .primaryModule("Module 36: Ticket Conversations, Notes & Attachment Management")
                .supportingModules("Module 37, Module 38")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0004")
                .title("Multi-Tier SLA Tracking & Breach Escalation Engine")
                .description("Real-time tracking of First Response Time (FRT) and Resolution Time (RT) based on tenant tier (Free, Premium, Enterprise) and configurable business hours.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Ensure contractual response commitments are met and automate management escalation on breach.")
                .priority(RequirementPriority.HIGH)
                .responsibleDomain("SLA & Escalations")
                .relevantActors("ESCALATION_MANAGER, SUPPORT_MANAGER, SUPPORT_AGENT")
                .preconditions("SLA policy configured for tenant tier and ticket priority.")
                .expectedBehavior("Calculates remaining time excluding off-hours. Fires warning event at 80% SLA threshold. Transitions ticket to ESCALATED and reassigns upon breach.")
                .expectedOutcome("SLA timers dynamically pause when ticket status is WAITING_FOR_CUSTOMER.")
                .dependencies("SUP-FR-0001, Calendar/Business Hours Service")
                .securityConsiderations("SLA metrics are read-only to customers; internal breach triggers are private.")
                .acceptanceCriteria("Given a P1 Enterprise ticket with a 1-hour FRT SLA, When 48 minutes elapse without agent reply, Then a warning notification is dispatched to the active queue supervisor.")
                .verificationMethod("AUTOMATED_INTEGRATION_TEST")
                .primaryModule("Module 46: SLA Management, Business Hours & Dynamic Escalation Engine")
                .supportingModules("Module 47, Module 48")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0005")
                .title("Self-Service Knowledge Base & Intelligent Ticket Deflection")
                .description("Searchable knowledge base with full-text article indexing, category filtering, and pre-submission article suggestion to deflect common inquiries.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Reduce inbound ticket volume by 25%+ through self-service resolution.")
                .priority(RequirementPriority.NORMAL)
                .responsibleDomain("Knowledge Base & Self-Service")
                .relevantActors("USER, RECRUITER, KNOWLEDGE_BASE_MANAGER")
                .preconditions("Published KB articles exist with indexed tags.")
                .expectedBehavior("As user types ticket subject, auto-queries KB for matching articles. Tracks deflection events when user clicks 'This answered my question'.")
                .expectedOutcome("Deflection logged with article reference; ticket submission bypassed.")
                .dependencies("Search Service (OpenSearch/PostgreSQL)")
                .securityConsiderations("Articles with internal staff visibility must be excluded from public/customer search.")
                .acceptanceCriteria("Given a candidate typing 'reschedule interview', When 3 characters are typed, Then top 3 relevant articles are suggested; if candidate confirms resolution, no ticket is generated.")
                .verificationMethod("UI_E2E_TEST")
                .primaryModule("Module 56: Knowledge Base, FAQs & Deflection Engine")
                .supportingModules("Module 57, Module 58")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0006")
                .title("Billing Support Case Management & Ledger Adjustment Coordination")
                .description("Specialized case lifecycle for invoice discrepancies, payment failures, subscription downgrades, and authorized Hirr Credits wallet adjustments.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Resolve customer financial disputes with complete double-entry ledger auditability.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Billing Support & Finance")
                .relevantActors("COMPANY_OWNER, BILLING_SUPPORT_SPECIALIST, SUPPORT_MANAGER")
                .preconditions("Company owner creates ticket with billing invoice reference.")
                .expectedBehavior("Validates invoice state via Billing Service. If refund/credit authorized by Support Manager, issues double-entry compensating transaction to Hirr Credits wallet.")
                .expectedOutcome("Case updated with ledger transaction ID; invoice status updated.")
                .dependencies("Billing Module, Hirr Credits Wallet")
                .securityConsiderations("Dual control: Credit compensation above 500 Hirr Credits requires secondary approval from SUPPORT_MANAGER.")
                .acceptanceCriteria("Given an invoice dispute on Invoice #INV-2026, When BILLING_SUPPORT_SPECIALIST submits a refund of 1000 credits, Then the action is placed in PENDING_APPROVAL until approved by SUPPORT_MANAGER.")
                .verificationMethod("AUTOMATED_INTEGRATION_TEST")
                .primaryModule("Module 66: Billing, Payments & Subscription Support Management")
                .supportingModules("Module 67, Module 68")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0007")
                .title("Trust & Safety Recruitment Fraud Investigation Case System")
                .description("Secure investigation case management for fake job postings, scam employers, candidate harassment, and identity abuse.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Protect HirrApp marketplace trust and safety with legally defensible evidence preservation.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Trust & Safety Investigations")
                .relevantActors("USER, TRUST_AND_SAFETY_SPECIALIST, SUPPORT_ADMIN")
                .preconditions("Abuse report received or automated fraud anomaly flagged.")
                .expectedBehavior("Creates isolated investigation case. Ingests risk signals from Fraud Ring and Anomaly modules. Restricts visibility strictly to T&S team.")
                .expectedOutcome("Case disposition enforces sanctions (job takedown, employer freeze) with reason and policy version.")
                .dependencies("Fraud Queue, Anomaly Module, Company Verification")
                .securityConsiderations("Restricted evidence: Ordinary support agents and reported users cannot access investigation notes or evidence files.")
                .acceptanceCriteria("Given a fraud report against Employer X, When an ordinary SUPPORT_AGENT queries the case, Then the API returns HTTP 403 Forbidden.")
                .verificationMethod("AUTOMATED_SECURITY_TEST")
                .primaryModule("Module 71: Trust, Safety & Recruitment Fraud Investigation Management")
                .supportingModules("Module 72, Module 73")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-FR-0008")
                .title("Major Incident Declaration & Coordinated Customer Communications")
                .description("Platform-wide incident management system to declare Sev-1/Sev-2 incidents, link affected tickets, update status page, and broadcast customer communications.")
                .category(RequirementCategory.FUNCTIONAL)
                .businessObjective("Provide transparent, unified communication during platform degradations and avoid duplicate ticket flooding.")
                .priority(RequirementPriority.HIGH)
                .responsibleDomain("Major Incident Management")
                .relevantActors("SUPPORT_ADMIN, ESCALATION_MANAGER, SUPPORT_AGENT")
                .preconditions("Platform service degradation or outage detected.")
                .expectedBehavior("SUPPORT_ADMIN declares incident. Displays prominent banner in all user workspaces. Allows agents to link incoming tickets to the incident with bulk updates.")
                .expectedOutcome("Incident resolution automatically notifies all linked ticket submitters.")
                .dependencies("SUP-FR-0001, Notification Module")
                .securityConsiderations("Incident declaration restricted to SUPPORT_ADMIN and SUPER_ADMIN.")
                .acceptanceCriteria("Given an active incident 'Payment Gateway Degradation', When an agent links 25 billing tickets to it, Then resolving the incident automatically resolves all 25 tickets with postmortem notice.")
                .verificationMethod("AUTOMATED_INTEGRATION_TEST")
                .primaryModule("Module 86: Major Incident Management & Service Health Communications")
                .supportingModules("Module 87, Module 88")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        // Security Requirements
        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-SEC-0001")
                .title("Tenant Data Isolation in Support Requests & Attachments")
                .description("Enforce strict multi-tenant boundary checks across all support ticket queries, conversations, diagnostics, and file downloads.")
                .category(RequirementCategory.SECURITY)
                .businessObjective("Prevent cross-company information exposure and maintain GDPR/HIPAA compliance.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Security & Tenant Isolation")
                .relevantActors("ALL_ROLES")
                .preconditions("Authenticated user context with company membership.")
                .expectedBehavior("Queries automatically append tenant predicate (`company_id = :activeCompanyId`). Rejects any request attempting to access another company's tickets.")
                .expectedOutcome("Zero unauthorized cross-tenant data leakage.")
                .dependencies("TenantContextFilter, Spring Security")
                .securityConsiderations("Prevent IDOR (Insecure Direct Object Reference) attacks on ticket numbers.")
                .acceptanceCriteria("Given User A belongs to Company 101, When User A requests GET /api/v1/support/tickets/202 (belonging to Company 102), Then the server responds with HTTP 404 Not Found.")
                .verificationMethod("AUTOMATED_SECURITY_TEST")
                .primaryModule("Module 11: Multi-Tenant Data Isolation & Access Governance")
                .supportingModules("Module 12, Module 21")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-SEC-0002")
                .title("Attachment Malware Scanning, Validation & Secret Redaction")
                .description("Validate all uploaded evidence attachments against permitted MIME types, scan for malware, and redact API keys or credit card numbers before storage.")
                .category(RequirementCategory.SECURITY)
                .businessObjective("Prevent malicious file distribution and accidental credential disclosure.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Security & File Storage")
                .relevantActors("ALL_ROLES")
                .preconditions("User attaches a file to a support ticket or reply.")
                .expectedBehavior("Checks magic bytes (PDF, PNG, JPG, TXT only). Enforces 10MB limit. Scans via antivirus engine. Redacts recognized secrets.")
                .expectedOutcome("Safe attachment stored with immutable hash; infected or invalid files rejected with HTTP 400.")
                .dependencies("Storage Service, Security Config")
                .securityConsiderations("Executable extensions (.exe, .sh, .bat, .jar) strictly prohibited.")
                .acceptanceCriteria("Given a user uploads 'exploit.sh', When the attachment upload endpoint is called, Then the request is rejected with HTTP 400 'Unsupported or unsafe file type'.")
                .verificationMethod("AUTOMATED_SECURITY_TEST")
                .primaryModule("Module 38: Attachment Security, Antivirus Scanning & Storage Governance")
                .supportingModules("Module 36, Module 37")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        // Non-Functional Requirements
        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-NFR-0001")
                .title("API Response Time SLA for Agent Workspace & Customer Portal")
                .description("95th percentile API response time must remain under 250ms for ticket listing and detail endpoints under 1,000 concurrent requests.")
                .category(RequirementCategory.NON_FUNCTIONAL)
                .businessObjective("Ensure high agent productivity and snappy customer UI responsiveness.")
                .priority(RequirementPriority.HIGH)
                .responsibleDomain("Performance & Scalability")
                .relevantActors("SUPPORT_AGENT, USER, RECRUITER")
                .preconditions("Standard server workload with database indexing.")
                .expectedBehavior("Queries execute using composite indexes (`company_id`, `status`, `created_at`). Avoids N+1 query patterns.")
                .expectedOutcome("p95 latency < 250ms; p99 latency < 500ms.")
                .dependencies("PostgreSQL Indexing, HikariCP Pool")
                .securityConsiderations("Rate limiting prevents denial-of-service on search endpoints.")
                .acceptanceCriteria("Under load test of 500 req/sec on GET /api/v1/support/tickets, Then 95% of requests complete in under 250 milliseconds.")
                .verificationMethod("PERFORMANCE_BENCHMARK_TEST")
                .primaryModule("Module 116: Performance Profiling, High-Throughput Benchmarking & Capacity Planning")
                .supportingModules("Module 21, Module 31")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-NFR-0002")
                .title("WCAG 2.1 AA Accessibility & Keyboard Navigation")
                .description("All customer support portals and agent workspaces must adhere to WCAG 2.1 AA standards, supporting full keyboard navigation, screen-readers, and 4.5:1 color contrast.")
                .category(RequirementCategory.NON_FUNCTIONAL)
                .businessObjective("Ensure full accessibility compliance for all users and administrative staff.")
                .priority(RequirementPriority.HIGH)
                .responsibleDomain("Accessibility & Frontend Standards")
                .relevantActors("ALL_ROLES")
                .preconditions("Frontend rendered in modern browser.")
                .expectedBehavior("All controls navigable via Tab/Shift-Tab. Modals trap focus and close on Escape. Form inputs have explicit labels and ARIA descriptors.")
                .expectedOutcome("Zero critical axe-core accessibility violations.")
                .dependencies("Frontend Design System")
                .securityConsiderations("Accessible error messages must not leak internal stack traces.")
                .acceptanceCriteria("Given a screen-reader user navigating the Support Portal, When submitting a ticket with missing fields, Then focus shifts to the first invalid input with an announced error description.")
                .verificationMethod("AUTOMATED_ACCESSIBILITY_TEST")
                .primaryModule("Module 27: Accessible Support Request Forms & Guided Triage Experience")
                .supportingModules("Module 26, Module 31")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        // Business Rules
        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-BR-0001")
                .title("Ticket Reopening Rules & Resolution Cooldown")
                .description("Customers may reopen a resolved ticket within 7 calendar days. After 7 days, ticket transitions permanently to CLOSED, requiring a new ticket.")
                .category(RequirementCategory.BUSINESS_RULE)
                .businessObjective("Prevent stale ticket re-activation while providing reasonable resolution follow-up window.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Ticket Lifecycle Governance")
                .relevantActors("USER, RECRUITER, SUPPORT_AGENT")
                .preconditions("Ticket status is RESOLVED.")
                .expectedBehavior("If customer sends message within 7 days, status transitions to REOPENED. If >7 days, reply creates a linked follow-up ticket.")
                .expectedOutcome("Predictable ticket lifecycle closure; accurate resolution analytics.")
                .dependencies("SUP-FR-0001, SUP-FR-0003")
                .securityConsiderations("Cannot reopen a CANCELLED or COMPLIANCE_LOCKED ticket.")
                .acceptanceCriteria("Given Ticket #1001 resolved 6 days ago, When customer posts a message, Then ticket status becomes REOPENED; If resolved 8 days ago, Then status remains CLOSED and Ticket #1002 is spawned.")
                .verificationMethod("AUTOMATED_INTEGRATION_TEST")
                .primaryModule("Module 24: Ticket Lifecycle State Machine, Transitions & Invariant Enforcement")
                .supportingModules("Module 21, Module 25")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        reqs.add(SupportRequirementEntity.builder()
                .reqId("SUP-BR-0002")
                .title("Prohibited Support Personnel Direct Mutations")
                .description("Support personnel are strictly prohibited from mutating user passwords, company ownership, hiring scorecard decisions, or ledger transactions directly without documented approval workflows.")
                .category(RequirementCategory.BUSINESS_RULE)
                .businessObjective("Eliminate insider threat vectors and prevent unauthorized administrative overrides.")
                .priority(RequirementPriority.MANDATORY)
                .responsibleDomain("Security & Authorization Governance")
                .relevantActors("SUPPORT_AGENT, SUPPORT_MANAGER, TECHNICAL_SUPPORT_ENGINEER")
                .preconditions("Agent has active administrative workspace session.")
                .expectedBehavior("Password resets trigger standard OTP email to customer. Ownership changes require dual-control verification. Scorecard edits are permanently denied.")
                .expectedOutcome("Zero unauthorized administrative tampering.")
                .dependencies("RBAC, Audit Logging")
                .securityConsiderations("Absolute policy rule: any attempt logs a HIGH security alert to audit_logs.")
                .acceptanceCriteria("Given a Support Agent attempting to invoke direct password update on Customer Y, Then the action is rejected by server authorization with HTTP 403 and logged in security audit.")
                .verificationMethod("AUTOMATED_SECURITY_TEST")
                .primaryModule("Module 08: Staff Role Definitions, Separation of Duties & Dual-Control Governance")
                .supportingModules("Module 06, Module 07")
                .status(RequirementStatus.SPECIFIED)
                .version(1)
                .build());

        requirementRepository.saveAll(reqs);
    }

    private void seedWorkflows() {
        List<SupportWorkflowEntity> wfs = new ArrayList<>();

        wfs.add(SupportWorkflowEntity.builder()
                .workflowId("WF-CUST-USER-01")
                .title("Individual Candidate Support Journey")
                .category(WorkflowCategory.CUSTOMER_JOURNEY)
                .participatingRoles("USER, SUPPORT_AGENT")
                .preconditions("Candidate logged in with valid JWT token.")
                .steps("1. Candidate navigates to Help Center in user workspace.\n" +
                       "2. Candidate selects category (e.g., Application Status, Resume Parsing Issue, Interview Access).\n" +
                       "3. Candidate enters subject and details; system displays suggested KB deflection articles.\n" +
                       "4. If unassisted, candidate attaches screenshot (validated <10MB) and submits.\n" +
                       "5. System mints Ticket #REF, queues in General Support, and sends confirmation email.\n" +
                       "6. Agent replies; candidate receives notification and reviews response in portal.\n" +
                       "7. Candidate confirms resolution and completes 1-5 star CSAT survey.\n" +
                       "8. Ticket transitions to RESOLVED.")
                .businessRules("Candidate can only view their own tickets. Reopening allowed within 7 days.")
                .requiredPermissions("ROLE_USER")
                .expectedOutcomes("Issue resolved with verified candidate satisfaction.")
                .errorPaths("File upload virus detected -> 400 error. Session timeout -> re-authenticate with state preserved.")
                .relatedModules("Module 26, Module 27, Module 36")
                .build());

        wfs.add(SupportWorkflowEntity.builder()
                .workflowId("WF-CUST-OWNER-01")
                .title("Company Owner Commercial & Billing Support Journey")
                .category(WorkflowCategory.CUSTOMER_JOURNEY)
                .participatingRoles("COMPANY_OWNER, BILLING_SUPPORT_SPECIALIST, SUPPORT_MANAGER")
                .preconditions("User is verified COMPANY_OWNER of active tenant.")
                .steps("1. Company Owner opens Support in Admin / Company workspace.\n" +
                       "2. Selects 'Billing & Invoicing' category and references Invoice #INV-X.\n" +
                       "3. Submits dispute regarding unapplied credit voucher.\n" +
                       "4. Ticket routed with P1 priority to Billing Queue.\n" +
                       "5. Billing Specialist verifies transaction in Double-Entry Ledger.\n" +
                       "6. Specialist proposes credit adjustment of 500 Hirr Credits; triggers dual-control workflow.\n" +
                       "7. Support Manager approves credit compensation.\n" +
                       "8. Wallet credited; Owner receives confirmation and closes ticket.")
                .businessRules("Credit adjustment >500 credits requires Support Manager approval.")
                .requiredPermissions("ROLE_COMPANY_OWNER")
                .expectedOutcomes("Financial dispute resolved with balanced ledger entry.")
                .errorPaths("Non-owner member attempts billing dispute -> Rejected (HTTP 403).")
                .relatedModules("Module 66, Module 67, Module 68")
                .build());

        wfs.add(SupportWorkflowEntity.builder()
                .workflowId("WF-SPEC-TECH-01")
                .title("Technical Support Diagnostic & Bug Reproduction Workflow")
                .category(WorkflowCategory.SPECIALIST_WORKFLOW)
                .participatingRoles("TECHNICAL_SUPPORT_ENGINEER, SUPPORT_AGENT")
                .preconditions("Escalated ticket indicates system error or API defect.")
                .steps("1. Agent transfers ticket from General Queue to Technical Support Queue.\n" +
                       "2. Tech Engineer inspects error correlation ID and sanitized stack trace.\n" +
                       "3. Engineer reproduces defect in staging environment; records reproduction steps.\n" +
                       "4. If confirmed bug, engineer creates linked Jira/GitHub defect and references ticket.\n" +
                       "5. Engineer posts internal note with engineering issue URL and workaround.\n" +
                       "6. Agent relays workaround to customer with status WAITING_FOR_INTERNAL_TEAM.\n" +
                       "7. Once bug fix deployed, ticket is resolved and customer notified.")
                .businessRules("Production stack traces must have PII and database connection parameters redacted.")
                .requiredPermissions("ROLE_TECHNICAL_SUPPORT_ENGINEER")
                .expectedOutcomes("Defect accurately escalated to engineering with customer updated.")
                .errorPaths("Unable to reproduce -> Request diagnostic bundle from customer.")
                .relatedModules("Module 76, Module 77, Module 78")
                .build());

        wfs.add(SupportWorkflowEntity.builder()
                .workflowId("WF-SPEC-TS-01")
                .title("Trust & Safety Recruitment Fraud Investigation")
                .category(WorkflowCategory.SPECIALIST_WORKFLOW)
                .participatingRoles("TRUST_AND_SAFETY_SPECIALIST, SUPPORT_ADMIN")
                .preconditions("Abuse signal received from candidate report or Fraud Ring detector.")
                .steps("1. Report auto-creates confidential T&S Case #TS-X in isolated queue.\n" +
                       "2. T&S Specialist reviews company verification records, job posting history, and IP velocity.\n" +
                       "3. Specialist flags coordinated scam pattern across 3 linked shell companies.\n" +
                       "4. Specialist drafts enforcement action: Freeze employer account and unpublish 8 jobs.\n" +
                       "5. Support Admin reviews evidence and authorizes enforcement action.\n" +
                       "6. Automated policy action freezes tenant; notices sent to affected job applicants.\n" +
                       "7. Case archived with permanent audit retention.")
                .businessRules("Investigation notes strictly inaccessible to general agents and reported entity.")
                .requiredPermissions("ROLE_TRUST_AND_SAFETY_SPECIALIST")
                .expectedOutcomes("Fraudulent actor neutralized with zero candidate harm.")
                .errorPaths("False positive review -> Account restored with expedited review note.")
                .relatedModules("Module 71, Module 72, Module 73")
                .build());

        wfs.add(SupportWorkflowEntity.builder()
                .workflowId("WF-INCIDENT-01")
                .title("Sev-1 Major Incident Declaration & Customer Triage")
                .category(WorkflowCategory.EMERGENCY_ESCALATION)
                .participatingRoles("SUPPORT_ADMIN, ESCALATION_MANAGER, SUPPORT_AGENT")
                .preconditions("Core database latency spike or authentication outage observed.")
                .steps("1. Escalation Manager declares Sev-1 Platform Incident.\n" +
                       "2. Emergency broadcast banner published to candidate and company workspaces.\n" +
                       "3. Incoming tickets matching symptom auto-linked to Parent Incident.\n" +
                       "4. Engineering deploys hotfix; health checks return to green.\n" +
                       "5. Support Admin updates Incident status to RESOLVED with postmortem link.\n" +
                       "6. Bulk notification resolves all linked child tickets.")
                .businessRules("Declaration restricted to Support Admin or Super Admin.")
                .requiredPermissions("ROLE_SUPPORT_ADMIN")
                .expectedOutcomes("Transparent crisis communication and coordinated incident resolution.")
                .errorPaths("Rollback required -> Update status page with delayed resolution estimate.")
                .relatedModules("Module 86, Module 87, Module 88")
                .build());

        workflowRepository.saveAll(wfs);
    }

    private void seedRolePermissions() {
        List<SupportRolePermissionEntity> perms = new ArrayList<>();

        // Candidate / User
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("USER")
                .roleType("EXISTING_HIRRAPP_ROLE")
                .capability("Create Personal Support Ticket")
                .domain("Customer Portal")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("OWN_TICKETS_ONLY")
                .prohibitedActions("Cannot view other users' tickets, cannot access company tickets unless member")
                .auditRequirements("Logged in user activity log")
                .build());

        perms.add(SupportRolePermissionEntity.builder()
                .roleName("USER")
                .roleType("EXISTING_HIRRAPP_ROLE")
                .capability("View Staff Internal Notes")
                .domain("Conversations")
                .permissionState(PermissionState.DENIED)
                .resourceScope("NONE")
                .prohibitedActions("Strictly prohibited from viewing internal staff notes or agent tags")
                .auditRequirements("Attempt logged as security violation")
                .build());

        // Company Owner
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("COMPANY_OWNER")
                .roleType("EXISTING_HIRRAPP_ROLE")
                .capability("Create Commercial & Billing Support Case")
                .domain("Billing Support")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("COMPANY_SCOPED")
                .ownershipConditions("Must be active owner of the referenced company_id")
                .prohibitedActions("Cannot access another company's billing records or tickets")
                .auditRequirements("Logged in company audit log")
                .build());

        // Recruiter
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("RECRUITER")
                .roleType("EXISTING_HIRRAPP_ROLE")
                .capability("Submit Job Posting Visibility Ticket")
                .domain("Job Support")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("COMPANY_SCOPED")
                .ownershipConditions("Job must belong to recruiter's active employer company")
                .prohibitedActions("Cannot edit billing subscriptions or company ownership via support")
                .auditRequirements("Logged in recruiter action log")
                .build());

        // Support Agent
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("SUPPORT_AGENT")
                .roleType("DEDICATED_SUPPORT_ROLE")
                .capability("Reply to Customer Ticket & Post Internal Notes")
                .domain("Agent Workspace")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("ASSIGNED_QUEUES")
                .ownershipConditions("Ticket must be assigned to agent or present in agent's active queue")
                .prohibitedActions("Cannot directly modify customer passwords or issue financial refunds")
                .auditRequirements("Every message and note logged in ticket audit history")
                .build());

        // Billing Support Specialist
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("BILLING_SUPPORT_SPECIALIST")
                .roleType("DEDICATED_SUPPORT_ROLE")
                .capability("Inspect Invoices & Initiate Credit Compensation")
                .domain("Billing Support")
                .permissionState(PermissionState.CONDITIONALLY_ALLOWED)
                .resourceScope("BILLING_QUEUE")
                .additionalApprovals("Compensations >500 credits require SUPPORT_MANAGER approval")
                .prohibitedActions("Cannot bypass double-entry ledger rules or issue raw database updates")
                .auditRequirements("All credit compensation proposals logged with financial ledger reference")
                .build());

        // Trust & Safety Specialist
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("TRUST_AND_SAFETY_SPECIALIST")
                .roleType("DEDICATED_SUPPORT_ROLE")
                .capability("Investigate Recruitment Fraud & Freeze Employers")
                .domain("Trust & Safety")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("TS_QUEUE")
                .additionalApprovals("Account suspension requires dual control by SUPPORT_ADMIN")
                .prohibitedActions("Cannot disclose confidential reporter identity to reported party")
                .auditRequirements("Immutable case audit trail with evidence hash verification")
                .build());

        // Escalation Manager
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("ESCALATION_MANAGER")
                .roleType("DEDICATED_SUPPORT_ROLE")
                .capability("Reassign Stalled Tickets & Declare Major Incidents")
                .domain("SLA & Escalation")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("GLOBAL_SUPPORT_SCOPE")
                .prohibitedActions("Cannot close tickets without customer confirmation or documented bypass")
                .auditRequirements("All SLA override events logged to executive dashboard")
                .build());

        // Support Quality Auditor
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("SUPPORT_QUALITY_AUDITOR")
                .roleType("DEDICATED_SUPPORT_ROLE")
                .capability("Score Ticket Interactions & Conduct QA Audits")
                .domain("Support QA")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("RESOLVED_TICKETS")
                .prohibitedActions("Cannot audit own tickets if auditor previously acted as support agent")
                .auditRequirements("Scorecard and feedback history permanently recorded")
                .build());

        // Support Admin
        perms.add(SupportRolePermissionEntity.builder()
                .roleName("SUPPORT_ADMIN")
                .roleType("DEDICATED_SUPPORT_ROLE")
                .capability("Configure Queues, SLAs, Teams & Global Policies")
                .domain("Support Administration")
                .permissionState(PermissionState.ALLOWED)
                .resourceScope("GLOBAL_SUPPORT_SCOPE")
                .prohibitedActions("Cannot delete audit history or bypass tenant isolation filters")
                .auditRequirements("All configuration updates logged in platform audit log")
                .build());

        rolePermissionRepository.saveAll(perms);
    }

    private void seedDecisionRegister() {
        List<SupportDecisionRegisterEntity> decs = new ArrayList<>();

        decs.add(SupportDecisionRegisterEntity.builder()
                .decisionId("DEC-SUP-001")
                .title("Numerical SLA Response Targets Awaiting Executive Alignment")
                .category(DecisionCategory.PENDING_BUSINESS_DECISION)
                .description("Specific numerical First Response Time (FRT) and Resolution Time (RT) targets (e.g., P0: 15min vs 30min; P1: 2hr vs 4hr) require commercial stakeholder sign-off.")
                .impact("Affects SLA breach triggers and escalation thresholds in Module 46.")
                .affectedRequirements("SUP-FR-0004")
                .optionsConsidered("Option A: Aggressive (P0: 15m, P1: 1h, P2: 4h). Option B: Conservative (P0: 30m, P1: 2h, P2: 8h).")
                .nextAction("Executive product review scheduled prior to Phase 10 implementation.")
                .status("PENDING")
                .build());

        decs.add(SupportDecisionRegisterEntity.builder()
                .decisionId("DEC-SUP-002")
                .title("Customer Attachment Maximum File Size Boundary")
                .category(DecisionCategory.PENDING_BUSINESS_DECISION)
                .description("Customer attachment maximum limit is currently configured at 10MB in Module 1. Commercial tier requests have proposed 25MB for candidate portfolio PDFs.")
                .impact("Affects virus scanning latency, S3 storage budgets, and memory consumption in Module 38.")
                .affectedRequirements("SUP-SEC-0002")
                .optionsConsidered("Option 1: Fixed 10MB across all tiers. Option 2: 10MB for Free, 25MB for Enterprise tenants.")
                .nextAction("Infrastructure capacity review during Phase 8 attachment service design.")
                .status("PENDING")
                .build());

        decs.add(SupportDecisionRegisterEntity.builder()
                .decisionId("CONF-SUP-001")
                .title("Support Agent Impersonation vs. Customer Privacy Conflict")
                .category(DecisionCategory.REQUIREMENT_CONFLICT)
                .description("Support engineering requested session impersonation to debug candidate UI issues. Legal/privacy team flagged candidate resume and salary data exposure.")
                .impact("Direct conflict between diagnostic convenience and GDPR/data minimization compliance.")
                .affectedRequirements("SUP-SEC-0001, SUP-FR-0001")
                .optionsConsidered("Option A: Deny impersonation completely; rely on redacted telemetry. Option B: Time-bounded (15-min) explicit candidate consent PIN.")
                .nextAction("Implement time-bounded PIN consent with full PII redaction in Module 13.")
                .status("PENDING")
                .build());

        decs.add(SupportDecisionRegisterEntity.builder()
                .decisionId("ADR-SUP-002")
                .title("Dedicated Support Role Enum Migration Timing")
                .category(DecisionCategory.ARCHITECTURAL_TRADEOFF)
                .description("10 dedicated support roles identified in Module 1 and 2 need to be added to Auth module. Adding them immediately to Role.java requires migration across existing JWT minting.")
                .impact("Affects Phase 2 Role & Permission implementation.")
                .affectedRequirements("SUP-BR-0002, SUP-FR-0002")
                .optionsConsidered("Option A: Mutate Role.java now. Option B: Defer enum update to Phase 2 (Module 6) with backward-compatible role mapping.")
                .nextAction("Execute formal migration script during Phase 2 (Module 6).")
                .status("APPROVED")
                .build());

        decisionRegisterRepository.saveAll(decs);
    }

    // =========================================================================
    // MAPPER AND ROADMAP HELPERS
    // =========================================================================

    private SupportRequirementDto mapRequirementToDto(SupportRequirementEntity entity) {
        return SupportRequirementDto.builder()
                .reqId(entity.getReqId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .businessObjective(entity.getBusinessObjective())
                .priority(entity.getPriority())
                .responsibleDomain(entity.getResponsibleDomain())
                .relevantActors(entity.getRelevantActors())
                .preconditions(entity.getPreconditions())
                .expectedBehavior(entity.getExpectedBehavior())
                .expectedOutcome(entity.getExpectedOutcome())
                .dependencies(entity.getDependencies())
                .securityConsiderations(entity.getSecurityConsiderations())
                .acceptanceCriteria(entity.getAcceptanceCriteria())
                .verificationMethod(entity.getVerificationMethod())
                .primaryModule(entity.getPrimaryModule())
                .supportingModules(entity.getSupportingModules())
                .status(entity.getStatus())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private SupportWorkflowDto mapWorkflowToDto(SupportWorkflowEntity entity) {
        return SupportWorkflowDto.builder()
                .workflowId(entity.getWorkflowId())
                .title(entity.getTitle())
                .category(entity.getCategory())
                .participatingRoles(entity.getParticipatingRoles())
                .preconditions(entity.getPreconditions())
                .steps(entity.getSteps())
                .businessRules(entity.getBusinessRules())
                .requiredPermissions(entity.getRequiredPermissions())
                .expectedOutcomes(entity.getExpectedOutcomes())
                .errorPaths(entity.getErrorPaths())
                .relatedModules(entity.getRelatedModules())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private SupportRolePermissionDto mapRolePermissionToDto(SupportRolePermissionEntity entity) {
        return SupportRolePermissionDto.builder()
                .id(entity.getId())
                .roleName(entity.getRoleName())
                .roleType(entity.getRoleType())
                .capability(entity.getCapability())
                .domain(entity.getDomain())
                .permissionState(entity.getPermissionState())
                .resourceScope(entity.getResourceScope())
                .ownershipConditions(entity.getOwnershipConditions())
                .additionalApprovals(entity.getAdditionalApprovals())
                .prohibitedActions(entity.getProhibitedActions())
                .auditRequirements(entity.getAuditRequirements())
                .build();
    }

    private SupportDecisionRegisterDto mapDecisionToDto(SupportDecisionRegisterEntity entity) {
        return SupportDecisionRegisterDto.builder()
                .decisionId(entity.getDecisionId())
                .title(entity.getTitle())
                .category(entity.getCategory())
                .description(entity.getDescription())
                .impact(entity.getImpact())
                .affectedRequirements(entity.getAffectedRequirements())
                .optionsConsidered(entity.getOptionsConsidered())
                .nextAction(entity.getNextAction())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private RoadmapTraceabilityDto buildRoadmapTraceability() {
        // Build all 24 phases with 5 modules each (120 frozen modules total)
        List<RoadmapTraceabilityDto.RoadmapPhaseDto> phases = new ArrayList<>();

        String[] phaseNames = {
                "Architecture Discovery & Service Boundaries", // Phase 1: 1-5
                "Security, Authentication & Role-Based Access Control", // Phase 2: 6-10
                "Support Data Management, Privacy & Compliance", // Phase 3: 11-15
                "Common Infrastructure, SDKs & Shared Libraries", // Phase 4: 16-20
                "Core Ticket Management Service", // Phase 5: 21-25
                "Customer Support Portal & Request Submission", // Phase 6: 26-30
                "Agent Workspace, Queue Management & Routing Engine", // Phase 7: 31-35
                "Ticket Conversations, Notes & Attachment Management", // Phase 8: 36-40
                "Omnichannel Integration: Email, In-App & Webhook Communication", // Phase 9: 41-45
                "SLA Management, Business Hours & Dynamic Escalation Engine", // Phase 10: 46-50
                "Support Administration, Team Hierarchy & Queue Configuration", // Phase 11: 51-55
                "Knowledge Base, FAQs & Deflection Engine", // Phase 12: 56-60
                "Live Chat, Agent Presence & Real-Time Messaging", // Phase 13: 61-65
                "Billing, Payments & Subscription Support Management", // Phase 14: 66-70
                "Trust, Safety & Recruitment Fraud Investigation Management", // Phase 15: 71-75
                "Technical Support, Diagnostics & Problem Management", // Phase 16: 76-80
                "AI-Assisted Support, Copilot & Automated Deflection", // Phase 17: 81-85
                "Major Incident Management & Service Health Communications", // Phase 18: 86-90
                "Workflow Automation, Triggers & Webhook Engine", // Phase 19: 91-95
                "Support Analytics, Executive Dashboards & Operational Reporting", // Phase 20: 96-100
                "Customer Success Management & Proactive Support", // Phase 21: 101-105
                "Support Quality Assurance, CSAT & Continuous Improvement", // Phase 22: 106-110
                "External CRM & Enterprise Ecosystem Integrations", // Phase 23: 111-115
                "Operational Readiness, Disaster Recovery & Production Verification" // Phase 24: 116-120
        };

        Map<Integer, List<String>> requirementMapping = new HashMap<>();
        requirementMapping.put(1, List.of("SUP-NFR-0001"));
        requirementMapping.put(2, List.of("SUP-FR-0001", "SUP-SEC-0001", "SUP-BR-0002"));
        requirementMapping.put(8, List.of("SUP-BR-0002"));
        requirementMapping.put(11, List.of("SUP-SEC-0001"));
        requirementMapping.put(21, List.of("SUP-FR-0001"));
        requirementMapping.put(24, List.of("SUP-BR-0001"));
        requirementMapping.put(26, List.of("SUP-FR-0001"));
        requirementMapping.put(31, List.of("SUP-FR-0002"));
        requirementMapping.put(36, List.of("SUP-FR-0003"));
        requirementMapping.put(38, List.of("SUP-SEC-0002"));
        requirementMapping.put(46, List.of("SUP-FR-0004"));
        requirementMapping.put(56, List.of("SUP-FR-0005"));
        requirementMapping.put(66, List.of("SUP-FR-0006"));
        requirementMapping.put(71, List.of("SUP-FR-0007"));
        requirementMapping.put(76, List.of("WF-SPEC-TECH-01"));
        requirementMapping.put(86, List.of("SUP-FR-0008"));

        int modCounter = 1;
        for (int p = 1; p <= 24; p++) {
            List<RoadmapTraceabilityDto.RoadmapModuleDto> modules = new ArrayList<>();
            for (int m = 1; m <= 5; m++) {
                int modNum = modCounter++;
                String status = (modNum == 1) ? "IMPLEMENTED" : ((modNum == 2) ? "SPECIFIED_AND_VERIFIED" : "SPECIFIED");
                List<String> mapped = requirementMapping.getOrDefault(modNum, Collections.emptyList());

                modules.add(RoadmapTraceabilityDto.RoadmapModuleDto.builder()
                        .moduleNumber(modNum)
                        .canonicalName(getCanonicalModuleName(modNum))
                        .domain(phaseNames[p - 1])
                        .mappedRequirementIds(mapped)
                        .implementationStatus(status)
                        .build());
            }

            phases.add(RoadmapTraceabilityDto.RoadmapPhaseDto.builder()
                    .phaseNumber(p)
                    .phaseName(phaseNames[p - 1])
                    .modules(modules)
                    .build());
        }

        return RoadmapTraceabilityDto.builder()
                .totalPhases(24)
                .totalModules(120)
                .phases(phases)
                .build();
    }

    private String getCanonicalModuleName(int modNum) {
        return switch (modNum) {
            case 1 -> "Complete Support System Repository Audit & Existing Functionality Assessment";
            case 2 -> "Enterprise Support Requirements & End-to-End Workflow Specification";
            case 3 -> "Domain Model, Bounded Contexts & Microservice Separation Architecture";
            case 4 -> "Data Architecture, Storage Strategy & Database Schema Design";
            case 5 -> "API Gateway, Service Contracts & Event-Driven Architecture Specification";
            case 6 -> "Support Identity, Authentication & JWT Verification Foundation";
            case 7 -> "Support RBAC, Permission Evaluator & Role Hierarchy Engine";
            case 8 -> "Staff Role Definitions, Separation of Duties & Dual-Control Governance";
            case 9 -> "API Key Authentication & Service-to-Service Trust Boundaries";
            case 10 -> "Security Audit Trail, Access Logging & Anti-Tampering Controls";
            case 11 -> "Multi-Tenant Data Isolation & Access Governance";
            case 12 -> "Customer PII Protection, Field-Level Encryption & Data Minimization";
            case 13 -> "Customer Privacy Consent, Subject Access & Right-to-be-Forgotten Workflows";
            case 14 -> "Data Retention Policies, Automated Archival & Purge Engine";
            case 15 -> "Regulatory Compliance, SOC2/GDPR Readiness & Audit Reporting";
            case 16 -> "Shared Support DTOs, Event Contracts & Core Models Library";
            case 17 -> "Resilience Patterns: Circuit Breakers, Rate Limiters & Bulkheads";
            case 18 -> "Distributed Tracing, Correlation IDs & Structured Observability";
            case 19 -> "Transactional Outbox & Event Publishing Infrastructure";
            case 20 -> "Idempotent Consumer & Event Deduplication Framework";
            case 21 -> "Core Ticket Entity, Persistence & Tenant Scoping Engine";
            case 22 -> "Ticket Categorization, Priority Scoring & Custom Field Metadata";
            case 23 -> "Ticket Numbering, Reference Collision Prevention & Search Indexes";
            case 24 -> "Ticket Lifecycle State Machine, Transitions & Invariant Enforcement";
            case 25 -> "Ticket Audit History, Change Logs & Version Diff Presentation";
            case 26 -> "Customer Support Portal & Ticket Submission";
            case 27 -> "Accessible Support Request Forms & Guided Triage Experience";
            case 28 -> "Customer Ticket Tracking Dashboard, Status Timeline & Feedback";
            case 29 -> "Customer Document Upload, Evidence Management & File Validation";
            case 30 -> "Candidate Support Workspace & Role-Contextualized Help Center";
            case 31 -> "Agent Workspace, Queue Management & Routing Engine";
            case 32 -> "Multi-Tier Queue Hierarchy, Priority Dispatch & Workload Balancing";
            case 33 -> "Skills-Based Agent Routing & Capacity-Aware Ticket Assignment";
            case 34 -> "Agent Collision Detection, Real-Time Viewing & Presence Awareness";
            case 35 -> "Agent Productivity Tools: Quick Responses, Macros & Snippets";
            case 36 -> "Ticket Conversations, Notes & Attachment Management";
            case 37 -> "Public Customer Replies vs. Staff Internal Notes Separation";
            case 38 -> "Attachment Security, Antivirus Scanning & Storage Governance";
            case 39 -> "Rich-Text Conversation Editor & Markdown Presentation Engine";
            case 40 -> "Thread Read Receipts, Delivery Confirmations & Timeline Auditing";
            case 41 -> "Inbound Email Processing & Ticket Threading Parser";
            case 42 -> "Outbound Email Dispatch, DKIM/SPF Alignment & Notification Templates";
            case 43 -> "In-App Notification Center & Bell Counter Integration";
            case 44 -> "Real-Time WebSocket Push Notifications & Desktop Alerts";
            case 45 -> "Webhook Notification Dispatcher, Retries & Dead-Letter Handling";
            case 46 -> "SLA Management, Business Hours & Dynamic Escalation Engine";
            case 47 -> "Working Hours Schedules, Holiday Calendars & Timezone Evaluator";
            case 48 -> "First-Response & Resolution SLA Timers with Paused Clock Logic";
            case 49 -> "Multi-Tier Automated Escalation Engine & Priority Elevation";
            case 50 -> "SLA Breach Prediction, Supervisor Alerts & Compliance Reporting";
            case 51 -> "Support Administration, Team Hierarchy & Queue Configuration";
            case 52 -> "Dynamic Support Policy Builder & Business Hours Manager";
            case 53 -> "Custom Category Taxonomy & Tag Management Studio";
            case 54 -> "Automated Agent Onboarding, Skill Assignment & Offboarding";
            case 55 -> "Global Support Killswitch, Maintenance Mode & Emergency Controls";
            case 56 -> "Knowledge Base, FAQs & Deflection Engine";
            case 57 -> "Rich-Text Article Authoring, Markdown Studio & Revision History";
            case 58 -> "Article Category Taxonomy, Tagging & Role-Based Visibility";
            case 59 -> "Full-Text Article Search Engine, Autocomplete & Deflection Tracking";
            case 60 -> "Article Feedback Rating, Helpfulness Analytics & Content Gaps";
            case 61 -> "Live Chat, Agent Presence & Real-Time Messaging";
            case 62 -> "Chat Session Lifecycle, Pre-Chat Form & Skill Queue Dispatch";
            case 63 -> "Real-Time Typing Indicators, Read Receipts & Chat Transfer";
            case 64 -> "Chat to Asynchronous Ticket Conversion & History Preservation";
            case 65 -> "Chat Widget Accessibility, Mobile Layout & Custom Styling";
            case 66 -> "Billing, Payments & Subscription Support Management";
            case 67 -> "Invoice Discrepancies, Payment Failure & Receipt Retrieval Workflows";
            case 68 -> "Subscription Plan Entitlement Disputes & Quota Investigations";
            case 69 -> "Refund Processing, Credit Adjustments & Dual-Control Ledger Approvals";
            case 70 -> "Billing Support Audit Explorer & Financial Reconciliation Integrations";
            case 71 -> "Trust, Safety & Recruitment Fraud Investigation Management";
            case 72 -> "Fake Job Postings, Scam Employers & Phishing Investigation Cases";
            case 73 -> "Candidate Identity Misrepresentation, Fake Profiles & Abuse Reports";
            case 74 -> "Evidence Vault, Immutable Chain of Custody & Sanction Enforcement";
            case 75 -> "Trust & Safety Action Appeals, Reversal Workflows & Policy Recalibration";
            case 76 -> "Technical Support, Diagnostics & Problem Management";
            case 77 -> "Diagnostic Bundle Generator, Client State & Redacted Error Capture";
            case 78 -> "Engineering Bug Reproduction, Defect Linking & Workaround Relays";
            case 79 -> "Known Problem Database, Incident Clustering & Root Cause Tracking";
            case 80 -> "Technical Support Knowledge Bridge & Hotfix Verification Handshake";
            case 81 -> "AI-Assisted Support, Copilot & Automated Deflection";
            case 82 -> "AI Ticket Classification, Intent Detection & Sentiment Analysis";
            case 83 -> "AI Response Drafting, Context-Aware Auto-Completion & Knowledge Retrieval";
            case 84 -> "Automated AI Conversation Summarizer & Handover Briefing Generator";
            case 85 -> "AI Guardrails, Human-in-the-Loop Review & Hallucination Prevention";
            case 86 -> "Major Incident Management & Service Health Communications";
            case 87 -> "Sev-1/Sev-2 Incident Declaration, Incident Commander & War Room";
            case 88 -> "Public & Tenant-Scoped Status Page Broadcast Engine";
            case 89 -> "Incident Ticket Clustering, Bulk Parent-Child Relays & Mass Updates";
            case 90 -> "Post-Incident Review (PIR), Action Item Tracking & SLO Reporting";
            case 91 -> "Workflow Automation, Triggers & Webhook Engine";
            case 92 -> "Event-Driven Ticket Trigger Engine (Time-Based & Condition-Based)";
            case 93 -> "Automated Ticket Tagging, Routing & Auto-Close Inactive Workflows";
            case 94 -> "Inbound Webhook Listeners for Third-Party Event Ingestion";
            case 95 -> "Workflow Execution Audit History, Dry-Run Testing & Recovery";
            case 96 -> "Support Analytics, Executive Dashboards & Operational Reporting";
            case 97 -> "Operational KPI Engine: Volume, Backlog, FRT, MTTR & Agent Utilization";
            case 98 -> "Customer Satisfaction (CSAT) Survey Engine & Net Promoter Analysis";
            case 99 -> "Team Performance Scorecards, Benchmarking & Leaderboard Analytics";
            case 100 -> "Custom Report Builder, Scheduled Exports & Executive PDF Delivery";
            case 101 -> "Customer Success Management & Proactive Support";
            case 102 -> "Tenant Onboarding Support, Health Score Tracking & Churn Risk Alarms";
            case 103 -> "Proactive Support Outreach for Failed Hiring Workflows & Error Spikes";
            case 104 -> "Customer Success Note Repository & Executive Account Briefings";
            case 105 -> "Success Milestone Tracking & Enterprise Quarterly Business Review (QBR)";
            case 106 -> "Support Quality Assurance, CSAT & Continuous Improvement";
            case 107 -> "Randomized Ticket Sampling & QA Audit Scoring Rubrics";
            case 108 -> "Agent Performance Coaching, Score Disputation & Calibration Sessions";
            case 109 -> "Quality Scorecard Reporting & Agent Improvement Feedback Loops";
            case 110 -> "Continuous Quality Improvement Governance & Root Cause Correction";
            case 111 -> "External CRM & Enterprise Ecosystem Integrations";
            case 112 -> "Salesforce / HubSpot Bi-Directional Account & Contact Synchronization";
            case 113 -> "Jira / GitHub Engineering Issue Two-Way Linking & Status Webhooks";
            case 114 -> "Slack & Microsoft Teams Escalation Channel Bot Integrations";
            case 115 -> "Integration Health Monitoring, Token Rotation & Failure Recovery";
            case 116 -> "Performance Profiling, High-Throughput Benchmarking & Capacity Planning";
            case 117 -> "High Availability, Multi-AZ Deployment & Graceful Degradation";
            case 118 -> "Chaos Engineering, Dependency Outage Simulation & Resilience Testing";
            case 119 -> "Disaster Recovery Drills, Point-in-Time Restore & Data Reconciliation";
            case 120 -> "Final Production Cutover, Launch Verification & Operational Handover";
            default -> "Module " + modNum + " Specification";
        };
    }
}
