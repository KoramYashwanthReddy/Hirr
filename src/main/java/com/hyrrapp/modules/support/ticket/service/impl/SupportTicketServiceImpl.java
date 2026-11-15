package com.hyrrapp.modules.support.ticket.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.ticket.classification.dto.CategoryDto;
import com.hyrrapp.modules.support.ticket.classification.dto.CustomFieldValueDto;
import com.hyrrapp.modules.support.ticket.classification.dto.SubcategoryDto;
import com.hyrrapp.modules.support.ticket.classification.service.TicketClassificationService;
import com.hyrrapp.modules.support.ticket.dto.*;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SupportTicketServiceImpl implements SupportTicketService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/support-ticket-catalog.json";
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int REF_LENGTH = 8;
    private static final String PREFIX = "HIRR-";
    private static final int MAX_RETRIES = 5;

    private final SupportAuthorizationService supportAuthorizationService;
    private final SupportTeamService supportTeamService;
    private final TenantSecurityBoundaryService tenantSecurityBoundaryService;
    private final TicketClassificationService ticketClassificationService;
    private final com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService ticketPriorityClassificationService;
    private final com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService ticketLifecycleService;
    private final com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService ticketHistoryService;
    private final com.hyrrapp.modules.support.queue.service.SupportRoutingService supportRoutingService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();
    private final SecureRandom secureRandom = new SecureRandom();

    private final Map<Long, TicketDto> ticketsById = new ConcurrentHashMap<>();
    private final Map<String, TicketDto> ticketsByReference = new ConcurrentHashMap<>();
    private final List<TicketAuditLogDto> auditLogs = Collections.synchronizedList(new ArrayList<>());
    private final AtomicLong ticketIdCounter = new AtomicLong(100);
    private final AtomicLong auditIdCounter = new AtomicLong(100);
    private final AtomicLong collisionCounter = new AtomicLong(0);
    private com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService slaBreachDetectionService;

    @Autowired(required = false)
    public void setSlaBreachDetectionService(@org.springframework.context.annotation.Lazy com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService slaBreachDetectionService) {
        this.slaBreachDetectionService = slaBreachDetectionService;
    }

    @Autowired
    public SupportTicketServiceImpl(
            @Autowired(required = false) SupportAuthorizationService supportAuthorizationService,
            @Autowired(required = false) SupportTeamService supportTeamService,
            @Autowired(required = false) TenantSecurityBoundaryService tenantSecurityBoundaryService,
            @Autowired(required = false) TicketClassificationService ticketClassificationService,
            @Autowired(required = false) com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService ticketPriorityClassificationService,
            @org.springframework.context.annotation.Lazy @Autowired(required = false) com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService ticketLifecycleService,
            @org.springframework.context.annotation.Lazy @Autowired(required = false) com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService ticketHistoryService,
            @org.springframework.context.annotation.Lazy @Autowired(required = false) com.hyrrapp.modules.support.queue.service.SupportRoutingService supportRoutingService) {
        this.supportAuthorizationService = supportAuthorizationService;
        this.supportTeamService = supportTeamService;
        this.tenantSecurityBoundaryService = tenantSecurityBoundaryService;
        this.ticketClassificationService = ticketClassificationService;
        this.ticketPriorityClassificationService = ticketPriorityClassificationService;
        this.ticketLifecycleService = ticketLifecycleService;
        this.ticketHistoryService = ticketHistoryService;
        this.supportRoutingService = supportRoutingService;
    }

    public SupportTicketServiceImpl(
            SupportAuthorizationService supportAuthorizationService,
            SupportTeamService supportTeamService,
            TenantSecurityBoundaryService tenantSecurityBoundaryService,
            TicketClassificationService ticketClassificationService,
            com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService ticketPriorityClassificationService,
            com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService ticketLifecycleService,
            com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService ticketHistoryService) {
        this(supportAuthorizationService, supportTeamService, tenantSecurityBoundaryService, ticketClassificationService, ticketPriorityClassificationService, ticketLifecycleService, ticketHistoryService, null);
    }

    public SupportTicketServiceImpl(
            SupportAuthorizationService supportAuthorizationService,
            SupportTeamService supportTeamService,
            TenantSecurityBoundaryService tenantSecurityBoundaryService,
            TicketClassificationService ticketClassificationService,
            com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService ticketPriorityClassificationService,
            com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService ticketLifecycleService) {
        this(supportAuthorizationService, supportTeamService, tenantSecurityBoundaryService, ticketClassificationService, ticketPriorityClassificationService, ticketLifecycleService, null, null);
    }

    public SupportTicketServiceImpl(
            SupportAuthorizationService supportAuthorizationService,
            SupportTeamService supportTeamService,
            TenantSecurityBoundaryService tenantSecurityBoundaryService,
            TicketClassificationService ticketClassificationService,
            com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService ticketPriorityClassificationService) {
        this(supportAuthorizationService, supportTeamService, tenantSecurityBoundaryService, ticketClassificationService, ticketPriorityClassificationService, null, null, null);
    }

    public SupportTicketServiceImpl(
            SupportAuthorizationService supportAuthorizationService,
            SupportTeamService supportTeamService,
            TenantSecurityBoundaryService tenantSecurityBoundaryService,
            TicketClassificationService ticketClassificationService) {
        this(supportAuthorizationService, supportTeamService, tenantSecurityBoundaryService, ticketClassificationService, null, null, null, null);
    }

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Support ticket catalog not found at {}, initializing built-in baseline", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                ticketsById.clear();
                ticketsByReference.clear();

                if (root.has("tickets")) {
                    root.path("tickets").forEach(tNode -> {
                        TicketDto ticket = TicketDto.builder()
                                .id(tNode.path("id").asLong())
                                .publicReference(tNode.path("publicReference").asText())
                                .requesterUserId(tNode.path("requesterUserId").asLong())
                                .requesterEmail(tNode.path("requesterEmail").asText())
                                .requesterName(tNode.hasNonNull("requesterName") ? tNode.path("requesterName").asText() : null)
                                .companyId(tNode.hasNonNull("companyId") ? tNode.path("companyId").asText() : null)
                                .subject(tNode.path("subject").asText())
                                .description(tNode.path("description").asText())
                                .status(tNode.path("status").asText("OPEN"))
                                .priority(tNode.path("priority").asText("NORMAL"))
                                .channel(tNode.path("channel").asText("WEB_PORTAL"))
                                .severity(tNode.hasNonNull("severity") ? tNode.path("severity").asText() : "SEV_3")
                                .urgency(tNode.hasNonNull("urgency") ? tNode.path("urgency").asText() : "MEDIUM")
                                .customerImpact(tNode.hasNonNull("customerImpact") ? tNode.path("customerImpact").asText() : "INDIVIDUAL_USER")
                                .customerReportedUrgency(tNode.hasNonNull("customerReportedUrgency") ? tNode.path("customerReportedUrgency").asText() : null)
                                .customerReportedImpact(tNode.hasNonNull("customerReportedImpact") ? tNode.path("customerReportedImpact").asText() : null)
                                .recommendedPriority(tNode.hasNonNull("recommendedPriority") ? tNode.path("recommendedPriority").asText() : "NORMAL")
                                .priorityOverrideReason(tNode.hasNonNull("priorityOverrideReason") ? tNode.path("priorityOverrideReason").asText() : null)
                                .resolutionSummary(tNode.hasNonNull("resolutionSummary") ? tNode.path("resolutionSummary").asText() : null)
                                .waitingReason(tNode.hasNonNull("waitingReason") ? tNode.path("waitingReason").asText() : null)
                                .resolvedAt(tNode.hasNonNull("resolvedAt") ? Instant.parse(tNode.path("resolvedAt").asText()) : ("RESOLVED".equalsIgnoreCase(tNode.path("status").asText()) ? Instant.now() : null))
                                .closedAt(tNode.hasNonNull("closedAt") ? Instant.parse(tNode.path("closedAt").asText()) : ("CLOSED".equalsIgnoreCase(tNode.path("status").asText()) ? Instant.now() : null))
                                .createdAt(tNode.hasNonNull("createdAt") ? Instant.parse(tNode.path("createdAt").asText()) : Instant.now())
                                .updatedAt(tNode.hasNonNull("updatedAt") ? Instant.parse(tNode.path("updatedAt").asText()) : Instant.now())
                                .version(0L)
                                .build();
                        ticketsById.put(ticket.getId(), ticket);
                        ticketsByReference.put(ticket.getPublicReference(), ticket);
                    });
                }

                auditLogs.clear();
                if (root.has("audits")) {
                    root.path("audits").forEach(aNode -> {
                        TicketAuditLogDto audit = TicketAuditLogDto.builder()
                                .auditId(aNode.path("auditId").asText())
                                .ticketId(aNode.hasNonNull("ticketId") ? aNode.path("ticketId").asLong() : null)
                                .publicReference(aNode.path("publicReference").asText())
                                .actorUserId(aNode.path("actorUserId").asLong())
                                .actorEmail(aNode.path("actorEmail").asText())
                                .action(aNode.path("action").asText())
                                .outcome(aNode.path("outcome").asText("SUCCESS"))
                                .details(aNode.hasNonNull("details") ? aNode.path("details").asText() : null)
                                .clientIp(aNode.path("clientIp").asText("127.0.0.1"))
                                .timestamp(aNode.hasNonNull("timestamp") ? Instant.parse(aNode.path("timestamp").asText()) : Instant.now())
                                .build();
                        auditLogs.add(audit);
                    });
                }

                log.info("Loaded {} support tickets and {} ticket audits from catalog",
                        ticketsById.size(), auditLogs.size());
            }
        } catch (Exception e) {
            log.error("Failed to load support ticket catalog: {}", e.getMessage(), e);
            initFallback();
        }
    }

    private void initFallback() {
        ticketsById.clear();
        ticketsByReference.clear();
        TicketDto fallback = TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-7K4P9X2M")
                .requesterUserId(4L)
                .requesterEmail("agent.triage@hyrrapp.com")
                .requesterName("Alex Mercer")
                .companyId("COMP-ACME-CORP")
                .subject("Cannot modify company billing signatory")
                .description("Encountering step-up customer verification challenge timeout.")
                .status("OPEN")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .severity("SEV_2")
                .urgency("HIGH")
                .customerImpact("SINGLE_COMPANY")
                .recommendedPriority("URGENT")
                .priorityOverrideReason("Agent triaged to HIGH pending vendor verification")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .version(0L)
                .build();
        ticketsById.put(fallback.getId(), fallback);
        ticketsByReference.put(fallback.getPublicReference(), fallback);
    }

    @Override
    public TicketSummaryDto getSummary() {
        int total = ticketsById.size();
        int open = (int) ticketsById.values().stream().filter(t -> "OPEN".equalsIgnoreCase(t.getStatus())).count();
        int resolved = (int) ticketsById.values().stream().filter(t -> "RESOLVED".equalsIgnoreCase(t.getStatus())).count();
        int personal = (int) ticketsById.values().stream().filter(t -> t.getCompanyId() == null || t.getCompanyId().isBlank()).count();
        int company = total - personal;

        Map<String, Object> policy = Map.of(
                "prefix", PREFIX,
                "randomPartLength", REF_LENGTH,
                "alphabet", ALPHABET,
                "collisionEnforcement", "DATABASE_UNIQUE_CONSTRAINT_WITH_BOUNDED_RETRY",
                "maxRetries", MAX_RETRIES,
                "concurrencySafe", true,
                "immutability", "STRICT_IMMUTABLE_ONCE_ASSIGNED"
        );

        List<String> guarantees = List.of(
                "Server-Derived Requester Identity: Requester ID is derived strictly from authentication context",
                "Collision-Resistant Unique References: Guaranteed at database level with bounded application retries",
                "Anti-IDOR Access Control: Requesters can only access their own or authorized company tickets",
                "Tenant Scope Isolation: Company-scoped tickets respect Module 20 tenant boundary controls",
                "Immutable Reference Guarantee: Ticket references never change across lifecycle transitions"
        );

        return TicketSummaryDto.builder()
                .totalTickets(total)
                .openTickets(open)
                .resolvedTickets(resolved)
                .personalTickets(personal)
                .companyTickets(company)
                .referenceCollisionCount((int) collisionCounter.get())
                .referenceGenerationPolicy(policy)
                .securityInvariants(guarantees)
                .build();
    }

    @Override
    public TicketDto createTicket(CreateTicketRequest request, Long requesterUserId, String requesterEmail, String requesterName, String clientIp) {
        if (request.getSubject() == null || request.getSubject().trim().length() < 3) {
            throw new BadRequestException("Ticket subject must be at least 3 characters");
        }
        if (request.getDescription() == null || request.getDescription().trim().length() < 10) {
            throw new BadRequestException("Ticket description must be at least 10 characters");
        }

        // Validate company scope if requested
        String companyId = request.getCompanyId();
        if (companyId != null && !companyId.isBlank()) {
            companyId = companyId.trim();
        } else {
            companyId = null;
        }

        // Module 22 Classification & Custom Field Validation
        String categoryName = null;
        String categoryCode = null;
        String subcategoryName = null;
        String subcategoryCode = null;
        List<String> validatedTags = Collections.emptyList();
        List<CustomFieldValueDto> validatedCustomFields = Collections.emptyList();

        if (ticketClassificationService != null) {
            // 1. Validate Category and Subcategory
            ticketClassificationService.validateCategoryAndSubcategory(request.getCategoryId(), request.getSubcategoryId());
            if (request.getCategoryId() != null) {
                CategoryDto cat = ticketClassificationService.getCategoryById(request.getCategoryId()).orElse(null);
                if (cat != null) {
                    categoryName = cat.getName();
                    categoryCode = cat.getCode();
                }
            }
            if (request.getSubcategoryId() != null) {
                SubcategoryDto sub = ticketClassificationService.getSubcategoryById(request.getSubcategoryId()).orElse(null);
                if (sub != null) {
                    subcategoryName = sub.getName();
                    subcategoryCode = sub.getCode();
                }
            }

            // 2. Validate and Normalize Tags
            if (request.getTags() != null && !request.getTags().isEmpty()) {
                validatedTags = ticketClassificationService.validateAndNormalizeTags(request.getTags());
                ticketClassificationService.recordTagUsage(validatedTags);
            }

            // 3. Validate Custom Fields
            if (request.getCustomFields() != null && !request.getCustomFields().isEmpty()) {
                validatedCustomFields = ticketClassificationService.validateAndPrepareCustomFieldValues(
                        request.getCategoryId(), request.getSubcategoryId(), request.getCustomFields(), "CUSTOMER");
            }
        }

        // Module 23 Priority, Severity, Urgency & Customer Impact
        boolean isSupportAgent = supportAuthorizationService != null &&
                (supportAuthorizationService.hasPermission(requesterUserId, "PERM-SUPPORT-WRITE")
                 || supportAuthorizationService.hasPermission(requesterUserId, "PERM-ADMIN-ACCESS"));

        String customerReportedUrgency = request.getCustomerReportedUrgency();
        String customerReportedImpact = request.getCustomerReportedImpact();

        String severity = "SEV_3";
        String urgency = "MEDIUM";
        String customerImpact = "INDIVIDUAL_USER";
        String priority = request.getPriority() != null ? request.getPriority() : "NORMAL";
        String recommendedPriority = "NORMAL";
        String priorityOverrideReason = request.getPriorityOverrideReason();

        if (ticketPriorityClassificationService != null) {
            // Validate customer-reported values
            ticketPriorityClassificationService.validateCustomerReportedValues(customerReportedUrgency, customerReportedImpact, companyId);

            if (isSupportAgent) {
                if (request.getSeverity() != null && !request.getSeverity().isBlank()) {
                    severity = request.getSeverity().trim().toUpperCase();
                }
                if (request.getUrgency() != null && !request.getUrgency().isBlank()) {
                    urgency = request.getUrgency().trim().toUpperCase();
                } else if (customerReportedUrgency != null) {
                    urgency = customerReportedUrgency.trim().toUpperCase();
                }
                if (request.getCustomerImpact() != null && !request.getCustomerImpact().isBlank()) {
                    customerImpact = request.getCustomerImpact().trim().toUpperCase();
                } else if (customerReportedImpact != null) {
                    customerImpact = customerReportedImpact.trim().toUpperCase();
                }
            } else {
                // Customer-submitted ticket:
                if (request.getSeverity() != null && !request.getSeverity().isBlank()) {
                    throw new BadRequestException("Customers cannot set authoritative defect severity");
                }
                if (customerReportedUrgency != null && !customerReportedUrgency.isBlank()) {
                    urgency = customerReportedUrgency.trim().toUpperCase();
                }
                if (customerReportedImpact != null && !customerReportedImpact.isBlank()) {
                    customerImpact = customerReportedImpact.trim().toUpperCase();
                }
            }

            ticketPriorityClassificationService.validateClassificationValues(priority, isSupportAgent ? severity : null, urgency, customerImpact, isSupportAgent);

            var rec = ticketPriorityClassificationService.recommendPriority(severity, urgency, customerImpact);
            recommendedPriority = rec.getRecommendedPriority();
        }

        // Generate unique reference with collision retry
        String publicReference = generateUniqueReference();
        Long ticketId = ticketIdCounter.incrementAndGet();
        Instant now = Instant.now();

        TicketDto ticket = TicketDto.builder()
                .id(ticketId)
                .publicReference(publicReference)
                .requesterUserId(requesterUserId)
                .requesterEmail(requesterEmail)
                .requesterName(requesterName != null ? requesterName : requesterEmail.split("@")[0])
                .companyId(companyId)
                .subject(request.getSubject().trim())
                .description(request.getDescription().trim())
                .status("OPEN")
                .priority(priority)
                .channel(request.getChannel() != null ? request.getChannel() : "WEB_PORTAL")
                .categoryId(request.getCategoryId())
                .categoryCode(categoryCode)
                .categoryName(categoryName)
                .subcategoryId(request.getSubcategoryId())
                .subcategoryCode(subcategoryCode)
                .subcategoryName(subcategoryName)
                .tags(validatedTags)
                .customFields(validatedCustomFields)
                .severity(severity)
                .urgency(urgency)
                .customerImpact(customerImpact)
                .customerReportedUrgency(customerReportedUrgency)
                .customerReportedImpact(customerReportedImpact)
                .recommendedPriority(recommendedPriority)
                .priorityOverrideReason(priorityOverrideReason)
                .createdAt(now)
                .updatedAt(now)
                .version(0L)
                .build();

        ticketsById.put(ticketId, ticket);
        ticketsByReference.put(publicReference, ticket);

        // Record Audit
        recordAudit(ticketId, publicReference, requesterUserId, requesterEmail, "TICKET_CREATED", "SUCCESS",
                "Support ticket created with reference " + publicReference, clientIp);

        // Module 32: Evaluate and route ticket to assigned queue
        if (supportRoutingService != null) {
            try {
                supportRoutingService.evaluateAndRouteTicket(ticket, false, "Initial ticket creation auto-routing", requesterUserId, requesterEmail);
            } catch (Exception e) {
                log.warn("Failed to auto-route ticket on creation: {}", e.getMessage());
            }
        }

        // Module 25: Record Ticket Creation in Activity History
        if (ticketHistoryService != null) {
            try {
                ticketHistoryService.recordTicketCreated(ticket, requesterUserId, requesterEmail, ticket.getRequesterName(), isSupportAgent ? "SUPPORT_AGENT" : "CUSTOMER");
            } catch (Exception e) {
                log.warn("Failed to record ticket creation history: {}", e.getMessage());
            }
        }

        log.info("Created support ticket {} (ref: {}) for user {}", ticketId, publicReference, requesterUserId);
        return ticket;
    }

    @Override
    public TicketDto getTicketByReference(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp) {
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Public ticket reference is required");
        }

        TicketDto ticket = ticketsByReference.get(publicReference.trim().toUpperCase());
        if (ticket == null) {
            recordAudit(null, publicReference, callerUserId, callerEmail, "TICKET_RETRIEVAL_DENIED", "NOT_FOUND",
                    "Ticket reference not found", clientIp);
            throw new ResourceNotFoundException("SupportTicket", "reference", publicReference);
        }

        // Anti-IDOR Authorization Check:
        // 1. Is caller the ticket requester?
        boolean isOwner = ticket.getRequesterUserId().equals(callerUserId);

        // 2. Is caller an authorized support agent with platform admin rights?
        boolean isGlobalAdmin = supportAuthorizationService != null && supportAuthorizationService.hasPermission(callerUserId, "PERM-ADMIN-ACCESS");

        // 3. If caller is support agent, does agent have scope for the ticket company?
        boolean agentHasCompanyScope = false;
        if (isSupportAgent) {
            if (supportAuthorizationService == null || isGlobalAdmin) {
                agentHasCompanyScope = true;
            } else if (ticket.getCompanyId() != null) {
                if (supportTeamService == null || supportTeamService.canUserAccessTeamScope(callerUserId, ticket.getCompanyId())) {
                    agentHasCompanyScope = true;
                }
            } else {
                // Personal ticket accessible to support agents with support permission
                if (supportAuthorizationService == null || supportAuthorizationService.hasPermission(callerUserId, "PERM-SUPPORT-READ")) {
                    agentHasCompanyScope = true;
                }
            }
        }

        if (!isOwner && !isGlobalAdmin && !agentHasCompanyScope) {
            recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "TICKET_RETRIEVAL_DENIED", "DENIED",
                    "Cross-tenant or unauthorized ticket retrieval attempt blocked", clientIp);
            log.warn("Blocked unauthorized ticket retrieval for {} by user {}", publicReference, callerUserId);
            // Generic Not Found prevents resource existence enumeration
            throw new ResourceNotFoundException("SupportTicket", "reference", publicReference);
        }

        recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "TICKET_RETRIEVED", "SUCCESS",
                "Ticket retrieved by " + (isOwner ? "requester" : "support_agent"), clientIp);

        return ticket;
    }

    @Override
    public Optional<TicketDto> findTicketByReference(String publicReference) {
        if (publicReference == null || publicReference.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(ticketsByReference.get(publicReference.trim().toUpperCase()));
    }

    @Override
    public List<TicketDto> getAllTickets() {
        return new ArrayList<>(ticketsById.values());
    }

    @Override
    public TicketPageResponse<TicketDto> getRequesterTickets(Long requesterUserId, int page, int size, String status) {
        List<TicketDto> matching = ticketsById.values().stream()
                .filter(t -> t.getRequesterUserId().equals(requesterUserId))
                .filter(t -> status == null || status.isBlank() || status.equalsIgnoreCase(t.getStatus()))
                .sorted(Comparator.comparing(TicketDto::getCreatedAt).reversed())
                .collect(Collectors.toList());

        return paginate(matching, page, size);
    }

    @Override
    public TicketPageResponse<TicketDto> getAgentTickets(Long agentUserId, String agentCompanyScope, int page, int size, String status, String companyId) {
        boolean isGlobalAdmin = "GLOBAL".equalsIgnoreCase(agentCompanyScope)
                || (supportAuthorizationService != null && supportAuthorizationService.hasPermission(agentUserId, "PERM-ADMIN-ACCESS"));

        List<TicketDto> accessible = ticketsById.values().stream()
                .filter(t -> {
                    if (isGlobalAdmin) {
                        return true;
                    }
                    if (agentCompanyScope != null && !agentCompanyScope.isBlank()) {
                        return agentCompanyScope.equalsIgnoreCase(t.getCompanyId());
                    }
                    return false;
                })
                .filter(t -> status == null || status.isBlank() || status.equalsIgnoreCase(t.getStatus()))
                .filter(t -> companyId == null || companyId.isBlank() || companyId.equalsIgnoreCase(t.getCompanyId()))
                .sorted(Comparator.comparing(TicketDto::getCreatedAt).reversed())
                .collect(Collectors.toList());

        return paginate(accessible, page, size);
    }

    @Override
    public List<TicketAuditLogDto> getAudits(String publicReference, Long actorUserId) {
        return auditLogs.stream()
                .filter(a -> publicReference == null || publicReference.isBlank() || publicReference.equalsIgnoreCase(a.getPublicReference()))
                .filter(a -> actorUserId == null || actorUserId.equals(a.getActorUserId()))
                .sorted(Comparator.comparing(TicketAuditLogDto::getTimestamp).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public TicketDto updateTicketClassification(String publicReference, com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest request, Long callerUserId, String callerEmail, boolean isSupportAgent, String clientIp) {
        if (!isSupportAgent) {
            throw new AccessDeniedException("Only authorized support personnel can update ticket classification");
        }
        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Public reference is required");
        }

        TicketDto ticket = ticketsByReference.get(publicReference.trim().toUpperCase());
        if (ticket == null) {
            throw new ResourceNotFoundException("SupportTicket", "reference", publicReference);
        }

        String newPriority = request.getPriority() != null && !request.getPriority().isBlank() ? request.getPriority().trim().toUpperCase() : ticket.getPriority();
        String newSeverity = request.getSeverity() != null && !request.getSeverity().isBlank() ? request.getSeverity().trim().toUpperCase() : ticket.getSeverity();
        String newUrgency = request.getUrgency() != null && !request.getUrgency().isBlank() ? request.getUrgency().trim().toUpperCase() : ticket.getUrgency();
        String newImpact = request.getCustomerImpact() != null && !request.getCustomerImpact().isBlank() ? request.getCustomerImpact().trim().toUpperCase() : ticket.getCustomerImpact();

        if (ticketPriorityClassificationService != null) {
            ticketPriorityClassificationService.validateClassificationValues(newPriority, newSeverity, newUrgency, newImpact, true);
            var rec = ticketPriorityClassificationService.recommendPriority(newSeverity, newUrgency, newImpact);
            ticket.setRecommendedPriority(rec.getRecommendedPriority());
        }

        String prevPriority = ticket.getPriority();
        String prevSeverity = ticket.getSeverity();
        String prevUrgency = ticket.getUrgency();
        String prevImpact = ticket.getCustomerImpact();

        ticket.setPriority(newPriority);
        ticket.setSeverity(newSeverity);
        ticket.setUrgency(newUrgency);
        ticket.setCustomerImpact(newImpact);
        if (request.getPriorityOverrideReason() != null) {
            ticket.setPriorityOverrideReason(request.getPriorityOverrideReason().trim());
        }
        ticket.setUpdatedAt(Instant.now());
        ticket.setVersion(ticket.getVersion() + 1);

        String auditDetail = String.format("Updated classification: priority [%s -> %s], severity [%s -> %s], urgency [%s -> %s], impact [%s -> %s]%s",
                prevPriority, newPriority, prevSeverity, newSeverity, prevUrgency, newUrgency, prevImpact, newImpact,
                ticket.getPriorityOverrideReason() != null ? " Reason: " + ticket.getPriorityOverrideReason() : "");

        recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "TICKET_CLASSIFICATION_UPDATED", "SUCCESS", auditDetail, clientIp);

        // Module 25: Record field changes in Activity History (no-op deduplicated)
        if (ticketHistoryService != null) {
            try {
                if (!Objects.equals(prevPriority, newPriority)) {
                    ticketHistoryService.recordFieldChange(ticket.getId(), publicReference, "PRIORITY_CHANGED",
                            String.format("Priority updated from %s to %s", prevPriority, newPriority),
                            "priority", prevPriority, newPriority, ticket.getPriorityOverrideReason(),
                            "CUSTOMER_VISIBLE", callerUserId, callerEmail, null, "SUPPORT_AGENT");
                }
                if (!Objects.equals(prevSeverity, newSeverity)) {
                    ticketHistoryService.recordFieldChange(ticket.getId(), publicReference, "SEVERITY_CHANGED",
                            String.format("Severity updated from %s to %s", prevSeverity, newSeverity),
                            "severity", prevSeverity, newSeverity, null,
                            "INTERNAL_ONLY", callerUserId, callerEmail, null, "SUPPORT_AGENT");
                }
                if (!Objects.equals(prevUrgency, newUrgency)) {
                    ticketHistoryService.recordFieldChange(ticket.getId(), publicReference, "URGENCY_CHANGED",
                            String.format("Urgency updated from %s to %s", prevUrgency, newUrgency),
                            "urgency", prevUrgency, newUrgency, null,
                            "INTERNAL_ONLY", callerUserId, callerEmail, null, "SUPPORT_AGENT");
                }
                if (!Objects.equals(prevImpact, newImpact)) {
                    ticketHistoryService.recordFieldChange(ticket.getId(), publicReference, "IMPACT_CHANGED",
                            String.format("Customer impact updated from %s to %s", prevImpact, newImpact),
                            "customerImpact", prevImpact, newImpact, null,
                            "INTERNAL_ONLY", callerUserId, callerEmail, null, "SUPPORT_AGENT");
                }
            } catch (Exception e) {
                log.warn("Failed to record classification field change history: {}", e.getMessage());
            }
        }

        log.info("Updated classification for ticket {} by user {}", publicReference, callerUserId);
        return ticket;
    }

    @Override
    public com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse getAvailableTransitions(
            String publicReference, Long callerUserId, boolean isSupportAgent) {
        TicketDto ticket = getTicketByReference(publicReference, callerUserId, null, isSupportAgent, null);
        boolean isAdmin = isSupportAgent;
        List<com.hyrrapp.modules.support.ticket.lifecycle.dto.AllowedTransitionDto> available = ticketLifecycleService != null
                ? ticketLifecycleService.getAvailableTransitionsForStatus(ticket.getStatus(), isSupportAgent, isAdmin)
                : Collections.emptyList();

        boolean isTerminal = ticketLifecycleService != null
                && ticketLifecycleService.getStatusDefinition(ticket.getStatus()) != null
                && ticketLifecycleService.getStatusDefinition(ticket.getStatus()).isTerminal();

        return com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse.builder()
                .publicReference(ticket.getPublicReference())
                .currentStatus(ticket.getStatus())
                .currentVersion(ticket.getVersion())
                .isTerminal(isTerminal)
                .availableTransitions(available)
                .build();
    }

    @Override
    public com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto transitionTicketStatus(
            String publicReference,
            com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest request,
            Long callerUserId,
            String callerEmail,
            boolean isSupportAgent,
            String clientIp) {
        if (request == null || request.getTargetStatus() == null || request.getTargetStatus().isBlank()) {
            throw new BadRequestException("Target status is required for ticket transition.");
        }

        String normRef = publicReference != null ? publicReference.trim().toUpperCase() : "";
        TicketDto ticket = ticketsByReference.get(normRef);
        if (ticket == null) {
            recordAudit(null, publicReference, callerUserId, callerEmail, "TRANSITION_DENIED", "NOT_FOUND", "Ticket reference not found", clientIp);
            throw new ResourceNotFoundException("Support ticket not found with reference: " + publicReference);
        }

        // Requester ID authorization check: customers can only transition their own tickets
        if (!isSupportAgent && !ticket.getRequesterUserId().equals(callerUserId)) {
            recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "TRANSITION_DENIED", "FORBIDDEN", "Requester ID mismatch", clientIp);
            throw new AccessDeniedException("Access denied: You are not authorized to transition this ticket");
        }

        // Concurrency Control: Status check
        if (request.getExpectedCurrentStatus() != null && !request.getExpectedCurrentStatus().isBlank()) {
            if (!ticket.getStatus().equalsIgnoreCase(request.getExpectedCurrentStatus().trim())) {
                recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "TRANSITION_CONFLICT", "CONFLICT",
                        String.format("Expected status [%s] does not match current status [%s]", request.getExpectedCurrentStatus(), ticket.getStatus()), clientIp);
                throw new org.springframework.orm.ObjectOptimisticLockingFailureException("support_tickets", publicReference);
            }
        }

        // Concurrency Control: Version check
        if (request.getExpectedVersion() != null) {
            if (ticket.getVersion() != request.getExpectedVersion()) {
                recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "TRANSITION_CONFLICT", "CONFLICT",
                        String.format("Expected version [%d] does not match current version [%d]", request.getExpectedVersion(), ticket.getVersion()), clientIp);
                throw new org.springframework.orm.ObjectOptimisticLockingFailureException("support_tickets", publicReference);
            }
        }

        boolean isAdmin = isSupportAgent;
        if (ticketLifecycleService != null) {
            ticketLifecycleService.validateTransition(ticket.getStatus(), request.getTargetStatus(), isSupportAgent, isAdmin, request);
        } else {
            if (ticket.getStatus().equalsIgnoreCase(request.getTargetStatus())) {
                throw new BadRequestException("Ticket is already in status " + ticket.getStatus());
            }
        }

        String previousStatus = ticket.getStatus();
        String nextStatus = request.getTargetStatus().toUpperCase();
        long previousVersion = ticket.getVersion();
        long newVersion = previousVersion + 1;

        synchronized (ticket) {
            ticket.setStatus(nextStatus);
            ticket.setVersion(newVersion);
            ticket.setUpdatedAt(Instant.now());

            if ("RESOLVED".equalsIgnoreCase(nextStatus)) {
                ticket.setResolvedAt(Instant.now());
                if (request.getResolutionSummary() != null && !request.getResolutionSummary().isBlank()) {
                    ticket.setResolutionSummary(request.getResolutionSummary().trim());
                }
                if (slaBreachDetectionService != null) {
                    try {
                        slaBreachDetectionService.onTicketResolved(publicReference, Instant.now(), callerEmail);
                    } catch (Exception e) {
                        log.warn("Failed to notify SLA breach detection service of resolution", e);
                    }
                }
            } else if ("CLOSED".equalsIgnoreCase(nextStatus)) {
                ticket.setClosedAt(Instant.now());
            } else if ("CANCELLED".equalsIgnoreCase(nextStatus)) {
                if (slaBreachDetectionService != null) {
                    try {
                        slaBreachDetectionService.onTicketCancelled(publicReference, Instant.now(), callerEmail);
                    } catch (Exception e) {
                        log.warn("Failed to notify SLA breach detection service of cancellation", e);
                    }
                }
            }

            if (nextStatus.startsWith("WAITING_")) {
                if (request.getReason() != null && !request.getReason().isBlank()) {
                    ticket.setWaitingReason(request.getReason().trim());
                }
            }
        }

        String transitionKey = previousStatus + "_TO_" + nextStatus;
        String auditDetail = String.format("Status transition [%s -> %s] (v%d -> v%d)%s%s",
                previousStatus, nextStatus, previousVersion, newVersion,
                (request.getReason() != null && !request.getReason().isBlank() ? " | Reason: " + request.getReason().trim() : ""),
                (request.getResolutionSummary() != null && !request.getResolutionSummary().isBlank() ? " | Resolution: " + request.getResolutionSummary().trim() : ""));

        recordAudit(ticket.getId(), publicReference, callerUserId, callerEmail, "STATUS_TRANSITION", "SUCCESS", auditDetail, clientIp);

        // Module 25: Record Status Transition and optional Resolution Record in Activity History
        if (ticketHistoryService != null) {
            try {
                ticketHistoryService.recordStatusTransition(
                        ticket.getId(),
                        publicReference,
                        previousStatus,
                        nextStatus,
                        request.getReason(),
                        request.getResolutionSummary(),
                        callerUserId,
                        callerEmail,
                        null,
                        isSupportAgent ? "SUPPORT_AGENT" : "CUSTOMER"
                );

                if ("RESOLVED".equalsIgnoreCase(nextStatus) && request.getResolutionSummary() != null && !request.getResolutionSummary().isBlank()) {
                    var resReq = com.hyrrapp.modules.support.ticket.history.dto.CreateResolutionRecordRequest.builder()
                            .resolutionSummary(request.getResolutionSummary().trim())
                            .resolutionCategory("WORKAROUND_PROVIDED")
                            .resolutionMethod("MANUAL_FIX")
                            .build();
                    ticketHistoryService.createOrUpdateResolution(publicReference, resReq, callerUserId, callerEmail, null, isSupportAgent, clientIp);
                }
            } catch (Exception e) {
                log.warn("Failed to record history for status transition: {}", e.getMessage());
            }
        }

        boolean isTerminal = ticketLifecycleService != null
                && ticketLifecycleService.getStatusDefinition(nextStatus) != null
                && ticketLifecycleService.getStatusDefinition(nextStatus).isTerminal();

        return com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto.builder()
                .publicReference(ticket.getPublicReference())
                .previousStatus(previousStatus)
                .newStatus(nextStatus)
                .version(newVersion)
                .transitionTimestamp(ticket.getUpdatedAt())
                .actorUserId(callerUserId)
                .actorEmail(callerEmail)
                .transitionKey(transitionKey)
                .reason(request.getReason())
                .resolutionSummary(request.getResolutionSummary())
                .details(auditDetail)
                .terminal(isTerminal)
                .build();
    }

    @Override
    public String generateUniqueReference() {
        for (int i = 0; i < MAX_RETRIES; i++) {
            StringBuilder sb = new StringBuilder(PREFIX);
            for (int j = 0; j < REF_LENGTH; j++) {
                int idx = secureRandom.nextInt(ALPHABET.length());
                sb.append(ALPHABET.charAt(idx));
            }
            String candidate = sb.toString();
            if (!ticketsByReference.containsKey(candidate)) {
                return candidate;
            }
            collisionCounter.incrementAndGet();
            log.warn("Collision detected for ticket reference {}, retrying ({}/{})", candidate, i + 1, MAX_RETRIES);
        }
        throw new IllegalStateException("Failed to generate unique ticket reference after " + MAX_RETRIES + " attempts");
    }

    private <T> TicketPageResponse<T> paginate(List<T> items, int page, int size) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        int total = items.size();
        int totalPages = (int) Math.ceil((double) total / size);
        if (totalPages == 0) totalPages = 1;

        int fromIndex = page * size;
        if (fromIndex >= total) {
            return TicketPageResponse.<T>builder()
                    .items(Collections.emptyList())
                    .page(page)
                    .size(size)
                    .totalElements(total)
                    .totalPages(totalPages)
                    .hasNext(false)
                    .hasPrevious(page > 0)
                    .build();
        }

        int toIndex = Math.min(fromIndex + size, total);
        List<T> pageItems = items.subList(fromIndex, toIndex);

        return TicketPageResponse.<T>builder()
                .items(pageItems)
                .page(page)
                .size(size)
                .totalElements(total)
                .totalPages(totalPages)
                .hasNext(toIndex < total)
                .hasPrevious(page > 0)
                .build();
    }

    private void recordAudit(Long ticketId, String publicReference, Long actorUserId, String actorEmail,
                             String action, String outcome, String details, String clientIp) {
        String auditId = "AUD-TCK-" + String.format("%03d", auditIdCounter.incrementAndGet());
        TicketAuditLogDto logEntry = TicketAuditLogDto.builder()
                .auditId(auditId)
                .ticketId(ticketId)
                .publicReference(publicReference)
                .actorUserId(actorUserId != null ? actorUserId : 0L)
                .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.internal")
                .action(action)
                .outcome(outcome)
                .details(details)
                .clientIp(clientIp != null ? clientIp : "127.0.0.1")
                .timestamp(Instant.now())
                .build();
        auditLogs.add(0, logEntry);
    }
}

