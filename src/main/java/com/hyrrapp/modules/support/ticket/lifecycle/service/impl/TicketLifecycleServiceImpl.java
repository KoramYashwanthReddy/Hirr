package com.hyrrapp.modules.support.ticket.lifecycle.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TicketLifecycleServiceImpl implements TicketLifecycleService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/ticket-lifecycle-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, StatusDefinitionDto> statusesByCode = new ConcurrentHashMap<>();
    private final Map<String, AllowedTransitionDto> transitionsByKey = new ConcurrentHashMap<>();
    private final List<String> securityInvariants = Collections.synchronizedList(new ArrayList<>());

    private final AtomicLong statusIdSeq = new AtomicLong(100);
    private final AtomicLong transitionIdSeq = new AtomicLong(100);

    private final SupportTicketService supportTicketService;

    @Autowired
    public TicketLifecycleServiceImpl(@Lazy @Autowired(required = false) SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Ticket lifecycle catalog not found at {}, initializing built-in baseline", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                statusesByCode.clear();
                if (root.has("statuses")) {
                    root.path("statuses").forEach(s -> {
                        StatusDefinitionDto dto = StatusDefinitionDto.builder()
                                .id(s.path("id").asLong())
                                .code(s.path("code").asText().toUpperCase())
                                .name(s.path("name").asText())
                                .description(s.path("description").asText())
                                .isTerminal(s.path("isTerminal").asBoolean(false))
                                .displayColor(s.path("displayColor").asText("#3B82F6"))
                                .rankOrder(s.path("rankOrder").asInt())
                                .isActive(s.path("isActive").asBoolean(true))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        statusesByCode.put(dto.getCode(), dto);
                    });
                }

                transitionsByKey.clear();
                if (root.has("transitions")) {
                    root.path("transitions").forEach(t -> {
                        List<String> roles = new ArrayList<>();
                        if (t.has("allowedRoles")) {
                            t.path("allowedRoles").forEach(r -> roles.add(r.asText().toUpperCase()));
                        }
                        AllowedTransitionDto dto = AllowedTransitionDto.builder()
                                .id(t.path("id").asLong())
                                .transitionKey(t.path("transitionKey").asText().toUpperCase())
                                .fromStatus(t.path("fromStatus").asText().toUpperCase())
                                .toStatus(t.path("toStatus").asText().toUpperCase())
                                .allowedRoles(roles)
                                .requiresReason(t.path("requiresReason").asBoolean(false))
                                .requiresResolutionSummary(t.path("requiresResolutionSummary").asBoolean(false))
                                .description(t.path("description").asText())
                                .isActive(t.path("isActive").asBoolean(true))
                                .createdAt(Instant.now())
                                .updatedAt(Instant.now())
                                .build();
                        transitionsByKey.put(dto.getTransitionKey(), dto);
                    });
                }

                securityInvariants.clear();
                if (root.has("securityInvariants")) {
                    root.path("securityInvariants").forEach(inv -> securityInvariants.add(inv.asText()));
                }

                log.info("Loaded {} ticket statuses, {} transitions, and {} security invariants from lifecycle catalog",
                        statusesByCode.size(), transitionsByKey.size(), securityInvariants.size());
            }
        } catch (Exception e) {
            log.error("Failed to load ticket lifecycle catalog, falling back to defaults", e);
            initFallback();
        }
    }

    private void initFallback() {
        statusesByCode.clear();
        transitionsByKey.clear();
        securityInvariants.clear();

        addStatusDef("OPEN", "Open", "Ticket received and awaiting initial triage, investigation, or assignment", false, "#3B82F6", 1);
        addStatusDef("IN_PROGRESS", "In Progress", "Actively being investigated, reproduced, or worked on by the support team", false, "#F59E0B", 2);
        addStatusDef("WAITING_FOR_CUSTOMER", "Waiting for Customer", "Blocked awaiting additional context, logs, verification, or response from customer", false, "#8B5CF6", 3);
        addStatusDef("WAITING_FOR_SUPPORT", "Waiting for Support", "Blocked awaiting internal engineering fix, infrastructure change, or vendor escalation", false, "#EC4899", 4);
        addStatusDef("RESOLVED", "Resolved", "Remediation provided, workaround deployed, or inquiry satisfactorily answered", false, "#10B981", 5);
        addStatusDef("CLOSED", "Closed", "Archived terminal state; resolution accepted or confirmed with no further work required", true, "#6B7280", 6);

        addTransition("OPEN_TO_IN_PROGRESS", "OPEN", "IN_PROGRESS", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, false, "Agent starts working on ticket");
        addTransition("OPEN_TO_WAITING_FOR_CUSTOMER", "OPEN", "WAITING_FOR_CUSTOMER", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), true, false, "Agent requests reproduction steps or logs from customer");
        addTransition("OPEN_TO_WAITING_FOR_SUPPORT", "OPEN", "WAITING_FOR_SUPPORT", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), true, false, "Triage identifies internal upstream dependency");
        addTransition("OPEN_TO_RESOLVED", "OPEN", "RESOLVED", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, true, "Direct resolution from triage with documented summary");

        addTransition("IN_PROGRESS_TO_OPEN", "IN_PROGRESS", "OPEN", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, false, "Return ticket to triage pool");
        addTransition("IN_PROGRESS_TO_WAITING_FOR_CUSTOMER", "IN_PROGRESS", "WAITING_FOR_CUSTOMER", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), true, false, "Work blocked pending customer reply");
        addTransition("IN_PROGRESS_TO_WAITING_FOR_SUPPORT", "IN_PROGRESS", "WAITING_FOR_SUPPORT", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), true, false, "Work blocked pending internal engineering release");
        addTransition("IN_PROGRESS_TO_RESOLVED", "IN_PROGRESS", "RESOLVED", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, true, "Investigation concluded and solution delivered to customer");

        addTransition("WAITING_FOR_CUSTOMER_TO_IN_PROGRESS", "WAITING_FOR_CUSTOMER", "IN_PROGRESS", List.of("CUSTOMER", "SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, false, "Customer provides requested information or agent resumes work");
        addTransition("WAITING_FOR_CUSTOMER_TO_RESOLVED", "WAITING_FOR_CUSTOMER", "RESOLVED", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, true, "Customer verified fix or confirmed solution");

        addTransition("WAITING_FOR_SUPPORT_TO_IN_PROGRESS", "WAITING_FOR_SUPPORT", "IN_PROGRESS", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, false, "Internal blocker resolved; agent resumes investigation");
        addTransition("WAITING_FOR_SUPPORT_TO_RESOLVED", "WAITING_FOR_SUPPORT", "RESOLVED", List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, true, "Internal remediation completed and fix verified");

        addTransition("RESOLVED_TO_CLOSED", "RESOLVED", "CLOSED", List.of("CUSTOMER", "SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), false, false, "Customer or agent confirms resolution and closes ticket");
        addTransition("RESOLVED_TO_IN_PROGRESS", "RESOLVED", "IN_PROGRESS", List.of("CUSTOMER", "SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN"), true, false, "Customer or agent reopens ticket due to recurring defect");

        securityInvariants.add("Server-Enforced State Machine: All ticket status changes MUST pass through the centralized lifecycle transition engine; direct status updates via generic mutation endpoints are strictly rejected");
        securityInvariants.add("Optimistic Locking & Concurrency Control: Transitions require expectedCurrentStatus and/or expectedVersion to prevent lost updates, race conditions, and mid-air collisions");
        securityInvariants.add("Role & Identity-Aware Transition Gating: Transitions validate actor authorization; customers can only trigger legitimate requester transitions (e.g. WAITING_FOR_CUSTOMER to IN_PROGRESS, RESOLVED to CLOSED, RESOLVED to IN_PROGRESS with reason)");
        securityInvariants.add("State-Specific Precondition Enforcement: Transitions into WAITING states require a non-empty waiting reason; transitions into RESOLVED require an authoritative resolution summary");
        securityInvariants.add("Terminal Closed State Protection: CLOSED tickets cannot be transitioned under normal flows; administrative override is audited with mandatory justification");
    }

    private void addStatusDef(String code, String name, String description, boolean isTerminal, String color, int rank) {
        StatusDefinitionDto dto = StatusDefinitionDto.builder()
                .id(statusIdSeq.incrementAndGet())
                .code(code)
                .name(name)
                .description(description)
                .isTerminal(isTerminal)
                .displayColor(color)
                .rankOrder(rank)
                .isActive(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        statusesByCode.put(code, dto);
    }

    private void addTransition(String key, String from, String to, List<String> roles, boolean reason, boolean resolution, String desc) {
        AllowedTransitionDto dto = AllowedTransitionDto.builder()
                .id(transitionIdSeq.incrementAndGet())
                .transitionKey(key)
                .fromStatus(from)
                .toStatus(to)
                .allowedRoles(roles)
                .requiresReason(reason)
                .requiresResolutionSummary(resolution)
                .description(desc)
                .isActive(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        transitionsByKey.put(key, dto);
    }

    @Override
    public LifecycleSummaryDto getSummary() {
        List<StatusDefinitionDto> statuses = getStatusDefinitions();
        List<AllowedTransitionDto> transitions = getAllowedTransitions();

        int terminal = (int) statuses.stream().filter(StatusDefinitionDto::isTerminal).count();
        int activeStatuses = (int) statuses.stream().filter(StatusDefinitionDto::isActive).count();
        int activeTransitions = (int) transitions.stream().filter(AllowedTransitionDto::isActive).count();

        return LifecycleSummaryDto.builder()
                .totalStatuses(statuses.size())
                .totalTransitions(transitions.size())
                .terminalStatuses(terminal)
                .activeStatuses(activeStatuses)
                .activeTransitions(activeTransitions)
                .statuses(statuses)
                .transitions(transitions)
                .securityInvariants(new ArrayList<>(securityInvariants))
                .build();
    }

    @Override
    public List<StatusDefinitionDto> getStatusDefinitions() {
        return statusesByCode.values().stream()
                .sorted(Comparator.comparingInt(StatusDefinitionDto::getRankOrder))
                .collect(Collectors.toList());
    }

    @Override
    public StatusDefinitionDto getStatusDefinition(String code) {
        if (code == null) return null;
        return statusesByCode.get(code.toUpperCase());
    }

    @Override
    public List<AllowedTransitionDto> getAllowedTransitions() {
        return transitionsByKey.values().stream()
                .sorted(Comparator.comparing(AllowedTransitionDto::getTransitionKey))
                .collect(Collectors.toList());
    }

    @Override
    public AllowedTransitionDto getAllowedTransition(String fromStatus, String toStatus) {
        if (fromStatus == null || toStatus == null) return null;
        String key = fromStatus.toUpperCase() + "_TO_" + toStatus.toUpperCase();
        return transitionsByKey.get(key);
    }

    public List<AllowedTransitionDto> getAvailableTransitionsForStatus(String currentStatus, boolean isSupportAgent, boolean isAdmin) {
        if (currentStatus == null) return Collections.emptyList();
        String normalizedStatus = currentStatus.toUpperCase();

        return transitionsByKey.values().stream()
                .filter(t -> t.isActive() && t.getFromStatus().equalsIgnoreCase(normalizedStatus))
                .filter(t -> {
                    if (isAdmin) return true;
                    if (isSupportAgent) {
                        return t.getAllowedRoles().contains("SUPPORT_AGENT") || t.getAllowedRoles().contains("ADMIN");
                    }
                    // Customer
                    return t.getAllowedRoles().contains("CUSTOMER");
                })
                .sorted(Comparator.comparing(AllowedTransitionDto::getToStatus))
                .collect(Collectors.toList());
    }

    public void validateTransition(String currentStatus, String targetStatus, boolean isSupportAgent, boolean isAdmin, TicketTransitionRequest request) {
        if (currentStatus == null || targetStatus == null) {
            throw new BadRequestException("Current status and target status are required.");
        }

        String from = currentStatus.toUpperCase();
        String to = targetStatus.toUpperCase();

        if (from.equals(to)) {
            throw new BadRequestException("Ticket is already in status " + from + ". Same-status transition is not allowed.");
        }

        // Terminal CLOSED validation
        StatusDefinitionDto currentDef = statusesByCode.get(from);
        if (currentDef != null && currentDef.isTerminal()) {
            if (!isAdmin || !Boolean.TRUE.equals(request.getAdminOverride())) {
                throw new BadRequestException("Ticket is in terminal " + from + " state and cannot be transitioned. Terminal closed status is immutable under standard flows.");
            }
            if (request.getReason() == null || request.getReason().trim().isEmpty()) {
                throw new BadRequestException("Administrative override transition from CLOSED state requires a documented justification reason.");
            }
        }

        String transitionKey = from + "_TO_" + to;
        AllowedTransitionDto transition = transitionsByKey.get(transitionKey);

        if (transition == null || !transition.isActive()) {
            throw new BadRequestException("Invalid ticket status transition from " + from + " to " + to + ". Transition is not permitted by lifecycle policy.");
        }

        // Role authorization check
        if (!isAdmin) {
            if (isSupportAgent) {
                boolean permitted = transition.getAllowedRoles().contains("SUPPORT_AGENT") || transition.getAllowedRoles().contains("ADMIN");
                if (!permitted) {
                    throw new AccessDeniedException("Support agent is not authorized to perform status transition from " + from + " to " + to);
                }
            } else {
                // Customer
                boolean permitted = transition.getAllowedRoles().contains("CUSTOMER");
                if (!permitted) {
                    throw new AccessDeniedException("Customer is not authorized to perform status transition from " + from + " to " + to);
                }
            }
        }

        // Specific precondition validation
        if (transition.isRequiresReason()) {
            if (request.getReason() == null || request.getReason().trim().isEmpty()) {
                throw new BadRequestException("Transition from " + from + " to " + to + " requires a mandatory reason explaining the status change.");
            }
        }

        if (transition.isRequiresResolutionSummary()) {
            if (request.getResolutionSummary() == null || request.getResolutionSummary().trim().isEmpty()) {
                throw new BadRequestException("Transition to RESOLVED status requires a documented resolutionSummary.");
            }
        }
    }

    @Override
    public AvailableTransitionsResponse getAvailableTransitions(String publicReference, Long callerUserId, boolean isSupportAgent) {
        if (supportTicketService == null) {
            throw new IllegalStateException("SupportTicketService is not initialized");
        }
        return supportTicketService.getAvailableTransitions(publicReference, callerUserId, isSupportAgent);
    }

    @Override
    public TicketTransitionResultDto transitionTicket(String publicReference,
                                                       TicketTransitionRequest request,
                                                       Long callerUserId,
                                                       String callerEmail,
                                                       boolean isSupportAgent,
                                                       String clientIp) {
        if (supportTicketService == null) {
            throw new IllegalStateException("SupportTicketService is not initialized");
        }
        return supportTicketService.transitionTicketStatus(publicReference, request, callerUserId, callerEmail, isSupportAgent, clientIp);
    }

    @Override
    public StatusDefinitionDto createStatusDefinition(CreateStatusDefinitionRequest request) {
        if (request == null || request.getCode() == null || request.getName() == null) {
            throw new BadRequestException("Status definition code and name are required.");
        }
        String code = request.getCode().trim().toUpperCase();
        if (statusesByCode.containsKey(code)) {
            throw new BadRequestException("Status definition already exists with code: " + code);
        }

        StatusDefinitionDto dto = StatusDefinitionDto.builder()
                .id(statusIdSeq.incrementAndGet())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .isTerminal(request.isTerminal())
                .displayColor(request.getDisplayColor() != null ? request.getDisplayColor() : "#64748B")
                .rankOrder(request.getRankOrder())
                .isActive(request.isActive())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        statusesByCode.put(code, dto);
        return dto;
    }

    @Override
    public AllowedTransitionDto createAllowedTransition(CreateAllowedTransitionRequest request) {
        if (request == null || request.getFromStatus() == null || request.getToStatus() == null) {
            throw new BadRequestException("fromStatus and toStatus are required.");
        }
        String from = request.getFromStatus().trim().toUpperCase();
        String to = request.getToStatus().trim().toUpperCase();

        if (!statusesByCode.containsKey(from)) {
            throw new ResourceNotFoundException("From status definition not found: " + from);
        }
        if (!statusesByCode.containsKey(to)) {
            throw new ResourceNotFoundException("To status definition not found: " + to);
        }

        String key = (request.getTransitionKey() != null && !request.getTransitionKey().isBlank())
                ? request.getTransitionKey().trim().toUpperCase()
                : from + "_TO_" + to;

        if (transitionsByKey.containsKey(key)) {
            throw new BadRequestException("Transition already exists with key: " + key);
        }

        List<String> roles = request.getAllowedRoles() != null && !request.getAllowedRoles().isEmpty()
                ? request.getAllowedRoles().stream().map(String::toUpperCase).collect(Collectors.toList())
                : List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN");

        AllowedTransitionDto dto = AllowedTransitionDto.builder()
                .id(transitionIdSeq.incrementAndGet())
                .transitionKey(key)
                .fromStatus(from)
                .toStatus(to)
                .allowedRoles(roles)
                .requiresReason(request.isRequiresReason())
                .requiresResolutionSummary(request.isRequiresResolutionSummary())
                .description(request.getDescription())
                .isActive(request.isActive())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        transitionsByKey.put(key, dto);
        return dto;
    }
}

