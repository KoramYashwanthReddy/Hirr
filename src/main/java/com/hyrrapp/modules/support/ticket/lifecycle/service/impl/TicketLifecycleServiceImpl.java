package com.hyrrapp.modules.support.ticket.lifecycle.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity.TicketAllowedTransitionEntity;
import com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity.TicketLifecycleConfigurationAuditEntity;
import com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity.TicketStatusDefinitionEntity;
import com.hyrrapp.modules.support.ticket.lifecycle.persistence.repository.TicketAllowedTransitionRepository;
import com.hyrrapp.modules.support.ticket.lifecycle.persistence.repository.TicketLifecycleConfigurationAuditRepository;
import com.hyrrapp.modules.support.ticket.lifecycle.persistence.repository.TicketStatusDefinitionRepository;
import com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private TicketStatusDefinitionRepository statusRepository;
    private TicketAllowedTransitionRepository transitionRepository;
    private TicketLifecycleConfigurationAuditRepository configurationAuditRepository;

    @Autowired
    public TicketLifecycleServiceImpl(@Lazy @Autowired(required = false) SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @Autowired(required = false)
    public void setPersistenceRepositories(TicketStatusDefinitionRepository statusRepository,
                                          TicketAllowedTransitionRepository transitionRepository,
                                          TicketLifecycleConfigurationAuditRepository configurationAuditRepository) {
        this.statusRepository = statusRepository;
        this.transitionRepository = transitionRepository;
        this.configurationAuditRepository = configurationAuditRepository;
    }

    @PostConstruct
    public void init() {
        loadCatalog();
        loadPersistedConfiguration();
    }

    private synchronized void loadPersistedConfiguration() {
        if (statusRepository == null || transitionRepository == null) return;

        List<TicketStatusDefinitionEntity> storedStatuses = statusRepository.findAllByOrderByRankOrderAsc();
        List<TicketAllowedTransitionEntity> storedTransitions = transitionRepository.findAllByOrderByTransitionKeyAsc();
        if (storedStatuses.isEmpty()) {
            statusRepository.saveAll(statusesByCode.values().stream().map(this::toEntity).collect(Collectors.toList()));
            storedStatuses = statusRepository.findAllByOrderByRankOrderAsc();
        }
        if (storedTransitions.isEmpty()) {
            transitionRepository.saveAll(transitionsByKey.values().stream().map(this::toEntity).collect(Collectors.toList()));
            storedTransitions = transitionRepository.findAllByOrderByTransitionKeyAsc();
        }

        statusesByCode.clear();
        storedStatuses.stream().map(this::toDto).forEach(status -> statusesByCode.put(status.getCode(), status));
        transitionsByKey.clear();
        storedTransitions.stream().map(this::toDto).forEach(transition -> transitionsByKey.put(transition.getTransitionKey(), transition));
    }

    private synchronized void refreshPersistedConfiguration() {
        if (statusRepository == null || transitionRepository == null) return;
        statusesByCode.clear();
        statusRepository.findAllByOrderByRankOrderAsc().stream().map(this::toDto)
                .forEach(status -> statusesByCode.put(status.getCode(), status));
        transitionsByKey.clear();
        transitionRepository.findAllByOrderByTransitionKeyAsc().stream().map(this::toDto)
                .forEach(transition -> transitionsByKey.put(transition.getTransitionKey(), transition));
    }

    private StatusDefinitionDto toDto(TicketStatusDefinitionEntity entity) {
        return StatusDefinitionDto.builder().id(entity.getId()).code(entity.getCode()).name(entity.getName())
                .description(entity.getDescription()).isTerminal(entity.isTerminal()).displayColor(entity.getDisplayColor())
                .rankOrder(entity.getRankOrder()).isActive(entity.isActive()).createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt()).build();
    }

    private TicketStatusDefinitionEntity toEntity(StatusDefinitionDto dto) {
        TicketStatusDefinitionEntity entity = new TicketStatusDefinitionEntity();
        entity.setCode(dto.getCode());
        entity.setName(dto.getName());
        entity.setDescription(dto.getDescription() == null ? "" : dto.getDescription());
        entity.setTerminal(dto.isTerminal());
        entity.setDisplayColor(dto.getDisplayColor() == null ? "#3B82F6" : dto.getDisplayColor());
        entity.setRankOrder(dto.getRankOrder() == null ? 0 : dto.getRankOrder());
        entity.setActive(dto.isActive());
        entity.setCreatedAt(dto.getCreatedAt() == null ? Instant.now() : dto.getCreatedAt());
        entity.setUpdatedAt(dto.getUpdatedAt() == null ? Instant.now() : dto.getUpdatedAt());
        return entity;
    }

    private AllowedTransitionDto toDto(TicketAllowedTransitionEntity entity) {
        List<String> roles = entity.getAllowedRoles() == null || entity.getAllowedRoles().isBlank()
                ? Collections.emptyList()
                : Arrays.stream(entity.getAllowedRoles().split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
        return AllowedTransitionDto.builder().id(entity.getId()).transitionKey(entity.getTransitionKey())
                .fromStatus(entity.getFromStatus()).toStatus(entity.getToStatus()).allowedRoles(roles)
                .requiresReason(entity.isRequiresReason()).requiresResolutionSummary(entity.isRequiresResolutionSummary())
                .description(entity.getDescription()).isActive(entity.isActive()).createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt()).build();
    }

    private TicketAllowedTransitionEntity toEntity(AllowedTransitionDto dto) {
        TicketAllowedTransitionEntity entity = new TicketAllowedTransitionEntity();
        entity.setTransitionKey(dto.getTransitionKey());
        entity.setFromStatus(dto.getFromStatus());
        entity.setToStatus(dto.getToStatus());
        entity.setAllowedRoles(dto.getAllowedRoles() == null ? "" : String.join(",", dto.getAllowedRoles()));
        entity.setRequiresReason(dto.isRequiresReason());
        entity.setRequiresResolutionSummary(dto.isRequiresResolutionSummary());
        entity.setDescription(dto.getDescription());
        entity.setActive(dto.isActive());
        entity.setCreatedAt(dto.getCreatedAt() == null ? Instant.now() : dto.getCreatedAt());
        entity.setUpdatedAt(dto.getUpdatedAt() == null ? Instant.now() : dto.getUpdatedAt());
        return entity;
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
    public synchronized List<StatusDefinitionDto> getStatusDefinitions() {
        refreshPersistedConfiguration();
        return statusesByCode.values().stream()
                .sorted(Comparator.comparingInt(StatusDefinitionDto::getRankOrder))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized StatusDefinitionDto getStatusDefinition(String code) {
        refreshPersistedConfiguration();
        if (code == null) return null;
        return statusesByCode.get(code.toUpperCase());
    }

    @Override
    public synchronized List<AllowedTransitionDto> getAllowedTransitions() {
        refreshPersistedConfiguration();
        return transitionsByKey.values().stream()
                .sorted(Comparator.comparing(AllowedTransitionDto::getTransitionKey))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized AllowedTransitionDto getAllowedTransition(String fromStatus, String toStatus) {
        refreshPersistedConfiguration();
        if (fromStatus == null || toStatus == null) return null;
        String key = fromStatus.toUpperCase() + "_TO_" + toStatus.toUpperCase();
        return transitionsByKey.get(key);
    }

    public synchronized List<AllowedTransitionDto> getAvailableTransitionsForStatus(String currentStatus, boolean isSupportAgent, boolean isAdmin) {
        refreshPersistedConfiguration();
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

    public synchronized void validateTransition(String currentStatus, String targetStatus, boolean isSupportAgent, boolean isAdmin, TicketTransitionRequest request) {
        refreshPersistedConfiguration();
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
        StatusDefinitionDto targetDefinition = statusesByCode.get(to);
        if (targetDefinition == null || !targetDefinition.isActive()) {
            throw new BadRequestException("Target ticket status " + to + " is not active.");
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
    public AvailableTransitionsResponse getAvailableTransitions(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent) {
        if (supportTicketService == null) {
            throw new IllegalStateException("SupportTicketService is not initialized");
        }
        return supportTicketService.getAvailableTransitions(publicReference, callerUserId, callerEmail, isSupportAgent);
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
        if (statusRepository != null) {
            throw new AccessDeniedException("Lifecycle configuration changes require an authenticated actor and change reason");
        }
        return createStatusDefinitionInternal(request, null, null);
    }

    @Override
    @Transactional
    public synchronized StatusDefinitionDto createStatusDefinition(
            CreateStatusDefinitionRequest request, Long actorUserId, String actorEmail) {
        requireConfigurationAuditActor(actorUserId, actorEmail, request == null ? null : request.getChangeReason());
        return createStatusDefinitionInternal(request, actorUserId, actorEmail);
    }

    private StatusDefinitionDto createStatusDefinitionInternal(
            CreateStatusDefinitionRequest request, Long actorUserId, String actorEmail) {
        if (request == null || request.getCode() == null || request.getName() == null) {
            throw new BadRequestException("Status definition code and name are required.");
        }
        String code = request.getCode().trim().toUpperCase();
        if (code.length() > 32 || request.getName().trim().length() > 64 || request.getDescription() == null || request.getDescription().length() > 10000) {
            throw new BadRequestException("Status code, name, or description exceeds the supported length.");
        }
        String displayColor = request.getDisplayColor() == null ? "#64748B" : request.getDisplayColor().trim();
        if (!displayColor.matches("#[0-9A-Fa-f]{6}") || displayColor.length() > 16) {
            throw new BadRequestException("displayColor must be a six-digit hexadecimal color such as #64748B");
        }
        if (statusesByCode.containsKey(code) || (statusRepository != null && statusRepository.existsByCodeIgnoreCase(code))) {
            throw new BadRequestException("Status definition already exists with code: " + code);
        }

        StatusDefinitionDto dto = StatusDefinitionDto.builder()
                .id(statusIdSeq.incrementAndGet())
                .code(code)
                .name(request.getName().trim())
                .description(request.getDescription())
                .isTerminal(request.isTerminal())
                .displayColor(displayColor)
                .rankOrder(request.getRankOrder())
                .isActive(request.isActive())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        if (statusRepository != null) {
            try {
                dto = toDto(statusRepository.saveAndFlush(toEntity(dto)));
            } catch (DataIntegrityViolationException duplicate) {
                throw new BadRequestException("Status definition already exists with code: " + code);
            }
            saveConfigurationAudit("STATUS", code, actorUserId, actorEmail, request.getChangeReason(), null, dto);
        }
        statusesByCode.put(code, dto);
        return dto;
    }

    @Override
    public AllowedTransitionDto createAllowedTransition(CreateAllowedTransitionRequest request) {
        if (transitionRepository != null) {
            throw new AccessDeniedException("Lifecycle configuration changes require an authenticated actor and change reason");
        }
        return createAllowedTransitionInternal(request, null, null);
    }

    @Override
    @Transactional
    public synchronized AllowedTransitionDto createAllowedTransition(
            CreateAllowedTransitionRequest request, Long actorUserId, String actorEmail) {
        requireConfigurationAuditActor(actorUserId, actorEmail, request == null ? null : request.getChangeReason());
        return createAllowedTransitionInternal(request, actorUserId, actorEmail);
    }

    private AllowedTransitionDto createAllowedTransitionInternal(
            CreateAllowedTransitionRequest request, Long actorUserId, String actorEmail) {
        if (request == null || request.getFromStatus() == null || request.getToStatus() == null) {
            throw new BadRequestException("fromStatus and toStatus are required.");
        }
        String from = request.getFromStatus().trim().toUpperCase();
        String to = request.getToStatus().trim().toUpperCase();

        if (!statusesByCode.containsKey(from) || !statusesByCode.get(from).isActive()) {
            throw new ResourceNotFoundException("From status definition not found: " + from);
        }
        if (!statusesByCode.containsKey(to) || !statusesByCode.get(to).isActive()) {
            throw new ResourceNotFoundException("To status definition not found: " + to);
        }

        String key = (request.getTransitionKey() != null && !request.getTransitionKey().isBlank())
                ? request.getTransitionKey().trim().toUpperCase()
                : from + "_TO_" + to;

        if (key.length() > 64 || (request.getDescription() != null && request.getDescription().length() > 10000)) {
            throw new BadRequestException("Transition key or description exceeds the supported length.");
        }
        if (transitionsByKey.containsKey(key)
                || (transitionRepository != null && (transitionRepository.existsByTransitionKeyIgnoreCase(key)
                || transitionRepository.existsByFromStatusIgnoreCaseAndToStatusIgnoreCase(from, to)))) {
            throw new BadRequestException("Transition already exists with key: " + key);
        }

        List<String> roles = request.getAllowedRoles() != null && !request.getAllowedRoles().isEmpty()
                ? request.getAllowedRoles().stream().map(role -> role.trim().toUpperCase()).distinct().collect(Collectors.toList())
                : List.of("SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN");

        Set<String> supportedRoles = Set.of("CUSTOMER", "SUPPORT_AGENT", "ADMIN", "SUPER_ADMIN");
        if (roles.isEmpty() || roles.stream().anyMatch(role -> !supportedRoles.contains(role)) || roles.size() > supportedRoles.size()) {
            throw new BadRequestException("Transition roles must be selected from " + supportedRoles);
        }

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

        if (transitionRepository != null) {
            try {
                dto = toDto(transitionRepository.saveAndFlush(toEntity(dto)));
            } catch (DataIntegrityViolationException duplicate) {
                throw new BadRequestException("Transition already exists for key or status pair: " + key);
            }
            saveConfigurationAudit("TRANSITION", key, actorUserId, actorEmail, request.getChangeReason(), null, dto);
        }
        transitionsByKey.put(key, dto);
        return dto;
    }

    private void requireConfigurationAuditActor(Long actorUserId, String actorEmail, String reason) {
        if (actorUserId == null || actorEmail == null || actorEmail.isBlank()) {
            throw new AccessDeniedException("A persisted lifecycle administrator is required");
        }
        if (reason == null || reason.isBlank() || reason.trim().length() > 500) {
            throw new BadRequestException("A documented configuration change reason of 1 to 500 characters is required");
        }
        if (statusRepository == null || transitionRepository == null || configurationAuditRepository == null) {
            throw new IllegalStateException("Lifecycle persistence and configuration audit repositories must be initialized");
        }
    }

    private void saveConfigurationAudit(String type, String key, Long actorUserId, String actorEmail,
                                        String reason, Object previous, Object current) {
        TicketLifecycleConfigurationAuditEntity audit = new TicketLifecycleConfigurationAuditEntity();
        audit.setAuditId(UUID.randomUUID().toString());
        audit.setConfigurationType(type);
        audit.setConfigurationKey(key);
        audit.setAction("CREATED");
        audit.setActorUserId(actorUserId);
        audit.setActorEmail(actorEmail.trim().toLowerCase(Locale.ROOT));
        audit.setChangeReason(reason.trim());
        try {
            audit.setPreviousConfiguration(previous == null ? null : objectMapper.writeValueAsString(previous));
            audit.setNewConfiguration(objectMapper.writeValueAsString(current));
        } catch (Exception serializationFailure) {
            throw new IllegalStateException("Could not serialize lifecycle configuration audit data", serializationFailure);
        }
        audit.setCreatedAt(Instant.now());
        configurationAuditRepository.saveAndFlush(audit);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TicketLifecycleConfigurationAuditDto> getConfigurationAudit(Pageable pageable) {
        if (configurationAuditRepository == null) {
            return Page.empty(pageable == null ? PageRequest.of(0, 20) : pageable);
        }
        int page = pageable == null ? 0 : Math.max(0, pageable.getPageNumber());
        int size = pageable == null ? 20 : Math.max(1, Math.min(pageable.getPageSize(), 100));
        Pageable requestedPage = PageRequest.of(page, size);
        return configurationAuditRepository.findAllByOrderByCreatedAtDesc(requestedPage)
                .map(entity -> TicketLifecycleConfigurationAuditDto.builder()
                        .auditId(entity.getAuditId())
                        .configurationType(entity.getConfigurationType())
                        .configurationKey(entity.getConfigurationKey())
                        .action(entity.getAction())
                        .actorUserId(entity.getActorUserId())
                        .actorEmail(entity.getActorEmail())
                        .changeReason(entity.getChangeReason())
                        .previousConfiguration(entity.getPreviousConfiguration())
                        .newConfiguration(entity.getNewConfiguration())
                        .createdAt(entity.getCreatedAt())
                        .build());
    }
}

