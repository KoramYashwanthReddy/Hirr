package com.hyrrapp.modules.support.ticket.history.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.*;
import com.hyrrapp.modules.support.ticket.history.persistence.entity.SupportTicketHistoryEntity;
import com.hyrrapp.modules.support.ticket.history.persistence.entity.SupportTicketResolutionEntity;
import com.hyrrapp.modules.support.ticket.history.persistence.repository.SupportTicketHistoryRepository;
import com.hyrrapp.modules.support.ticket.history.persistence.repository.SupportTicketResolutionRepository;
import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TicketHistoryServiceImpl implements TicketHistoryService {

    private static final String CATALOG_RESOURCE = "classpath:architecture/ticket-history-resolution-catalog.json";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final PathMatchingResourcePatternResolver resourceResolver = new PathMatchingResourcePatternResolver();

    private final Map<String, List<TicketHistoryRecordDto>> historyByRef = new HashMap<>();
    private final List<TicketHistoryRecordDto> allHistoryRecords = Collections.synchronizedList(new ArrayList<>());

    private final Map<String, List<TicketResolutionRecordDto>> resolutionsByRef = new HashMap<>();
    private final List<TicketResolutionRecordDto> allResolutions = Collections.synchronizedList(new ArrayList<>());

    private final Map<String, ActivityTypeDefinitionDto> activityTypesByCode = new HashMap<>();
    private final List<String> resolutionCategories = Collections.synchronizedList(new ArrayList<>());
    private final List<String> resolutionMethods = Collections.synchronizedList(new ArrayList<>());
    private final List<String> securityInvariants = Collections.synchronizedList(new ArrayList<>());

    private final SupportTicketService supportTicketService;
    private SupportTicketHistoryRepository historyRepository;
    private SupportTicketResolutionRepository resolutionRepository;
    private SupportTicketRepository ticketRepository;

    @Autowired
    public TicketHistoryServiceImpl(@Lazy @Autowired(required = false) SupportTicketService supportTicketService) {
        this.supportTicketService = supportTicketService;
    }

    @Autowired
    public void setPersistenceRepositories(SupportTicketHistoryRepository historyRepository,
                                           SupportTicketResolutionRepository resolutionRepository,
                                           SupportTicketRepository ticketRepository) {
        this.historyRepository = historyRepository;
        this.resolutionRepository = resolutionRepository;
        this.ticketRepository = ticketRepository;
    }

    @PostConstruct
    public void init() {
        loadCatalog();
    }

    private synchronized void loadCatalog() {
        try {
            Resource resource = resourceResolver.getResource(CATALOG_RESOURCE);
            if (!resource.exists()) {
                log.warn("Ticket history catalog not found at {}, initializing built-in defaults", CATALOG_RESOURCE);
                initFallback();
                return;
            }

            try (InputStream is = resource.getInputStream()) {
                JsonNode root = objectMapper.readTree(is);

                activityTypesByCode.clear();
                if (root.has("activityTypes")) {
                    root.path("activityTypes").forEach(a -> {
                        ActivityTypeDefinitionDto dto = ActivityTypeDefinitionDto.builder()
                                .code(a.path("code").asText().toUpperCase())
                                .name(a.path("name").asText())
                                .defaultVisibility(a.path("defaultVisibility").asText("CUSTOMER_VISIBLE"))
                                .icon(a.path("icon").asText("clock"))
                                .description(a.path("description").asText())
                                .build();
                        activityTypesByCode.put(dto.getCode(), dto);
                    });
                }

                resolutionCategories.clear();
                if (root.has("resolutionCategories")) {
                    root.path("resolutionCategories").forEach(c -> resolutionCategories.add(c.path("code").asText()));
                }

                resolutionMethods.clear();
                if (root.has("resolutionMethods")) {
                    root.path("resolutionMethods").forEach(m -> resolutionMethods.add(m.path("code").asText()));
                }

                securityInvariants.clear();
                if (root.has("securityInvariants")) {
                    root.path("securityInvariants").forEach(inv -> securityInvariants.add(inv.asText()));
                }

                log.info("Loaded {} activity types, {} resolution categories, and {} invariants from history catalog",
                        activityTypesByCode.size(), resolutionCategories.size(), securityInvariants.size());
            }
        } catch (Exception e) {
            log.error("Failed to load ticket history catalog, falling back to defaults", e);
            initFallback();
        }
    }

    private void initFallback() {
        activityTypesByCode.clear();
        resolutionCategories.clear();
        resolutionMethods.clear();
        securityInvariants.clear();

        addActivityType("TICKET_CREATED", "Ticket Created", "CUSTOMER_VISIBLE", "plus-circle", "Initial ticket creation");
        addActivityType("STATUS_CHANGED", "Status Changed", "CUSTOMER_VISIBLE", "arrow-path", "Validated lifecycle transition");
        addActivityType("CATEGORY_CHANGED", "Category Changed", "CUSTOMER_VISIBLE", "folder", "Ticket category/subcategory modified");
        addActivityType("TAGS_CHANGED", "Tags Modified", "CUSTOMER_VISIBLE", "tag", "Tags updated");
        addActivityType("CUSTOM_FIELDS_CHANGED", "Custom Fields Updated", "CUSTOMER_VISIBLE", "document-text", "Custom field values updated");
        addActivityType("PRIORITY_CHANGED", "Priority Changed", "CUSTOMER_VISIBLE", "flag", "Priority level modified");
        addActivityType("SEVERITY_CHANGED", "Severity Changed", "CUSTOMER_VISIBLE", "exclamation-triangle", "Severity reclassified");
        addActivityType("URGENCY_CHANGED", "Urgency Changed", "CUSTOMER_VISIBLE", "clock", "Urgency reclassified");
        addActivityType("CUSTOMER_IMPACT_CHANGED", "Customer Impact Changed", "CUSTOMER_VISIBLE", "users", "Customer impact reclassified");
        addActivityType("TICKET_RESOLVED", "Ticket Resolved", "CUSTOMER_VISIBLE", "check-circle", "Remediation deployed");
        addActivityType("RESOLUTION_UPDATED", "Resolution Updated", "CUSTOMER_VISIBLE", "pencil-square", "Resolution updated");
        addActivityType("TICKET_REOPENED", "Ticket Reopened", "CUSTOMER_VISIBLE", "arrow-uturn-left", "Ticket reopened");

        resolutionCategories.addAll(List.of(
                "PERMANENT_FIX", "WORKAROUND_PROVIDED", "CONFIGURATION_CORRECTED",
                "USER_GUIDANCE", "VENDOR_PATCH_DEPLOYED", "DUPLICATE_OR_INVALID"
        ));

        resolutionMethods.addAll(List.of(
                "IN_APP_CONFIGURATION", "INFRASTRUCTURE_UPDATE",
                "DATA_CORRECTION", "DOCUMENTATION_PROVIDED"
        ));

        securityInvariants.add("Append-Only Immutability: Ticket history records cannot be modified or deleted via ordinary application APIs; historical facts are permanent");
        securityInvariants.add("Server-Enforced Activity Visibility: Activities marked INTERNAL_ONLY are strictly filtered on the server before responses reach customer clients");
        securityInvariants.add("Atomic Mutation & History Persistence: Every state change, classification modification, and resolution must be persisted atomically with its corresponding history record");
        securityInvariants.add("Anti-IDOR & Scope-Aware Timeline Access: Requesters can only access history for their own or authorized company tickets; cross-tenant access is prohibited");
        securityInvariants.add("Sensitive Data Redaction & Privacy Guardrails: Credentials, tokens, and raw secrets are strictly redacted before serialization into timeline metadata");
    }

    private void addActivityType(String code, String name, String visibility, String icon, String desc) {
        activityTypesByCode.put(code, ActivityTypeDefinitionDto.builder()
                .code(code)
                .name(name)
                .defaultVisibility(visibility)
                .icon(icon)
                .description(desc)
                .build());
    }

    private synchronized void seedInitialHistory() {
        if (!allHistoryRecords.isEmpty()) return;

        // Seed initial history for ticket 1 (HIRR-7K4P9X2M)
        recordActivity(TicketHistoryRecordDto.builder()
                .historyId("HIST-TCK-001")
                .ticketId(1L)
                .publicReference("HIRR-7K4P9X2M")
                .activityType("TICKET_CREATED")
                .summary("Support ticket created")
                .description("Customer submitted support inquiry regarding company billing signatory transfer.")
                .actorUserId(4L)
                .actorEmail("agent.triage@hyrrapp.com")
                .actorDisplayName("Alex Mercer")
                .actorType("CUSTOMER")
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.parse("2026-11-13T16:10:00Z"))
                .build());

        // Seed initial history for ticket 5 (HIRR-1X9C4V3B) - Resolved
        recordActivity(TicketHistoryRecordDto.builder()
                .historyId("HIST-TCK-002")
                .ticketId(5L)
                .publicReference("HIRR-1X9C4V3B")
                .activityType("TICKET_CREATED")
                .summary("Support ticket created")
                .description("Inquiry regarding annual SSO SAML certificate rotation.")
                .actorUserId(2L)
                .actorEmail("lead.support@hyrrapp.com")
                .actorDisplayName("David Miller")
                .actorType("CUSTOMER")
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.parse("2026-11-13T15:30:00Z"))
                .build());

        recordActivity(TicketHistoryRecordDto.builder()
                .historyId("HIST-TCK-003")
                .ticketId(5L)
                .publicReference("HIRR-1X9C4V3B")
                .activityType("STATUS_CHANGED")
                .summary("Status changed: OPEN -> IN_PROGRESS")
                .description("Support engineering initiated active investigation.")
                .actorUserId(1L)
                .actorEmail("admin.support@hyrrapp.com")
                .actorDisplayName("Platform Admin")
                .actorType("SUPPORT_AGENT")
                .previousValue("OPEN")
                .newValue("IN_PROGRESS")
                .fieldName("status")
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.parse("2026-11-13T15:40:00Z"))
                .build());

        recordActivity(TicketHistoryRecordDto.builder()
                .historyId("HIST-TCK-004")
                .ticketId(5L)
                .publicReference("HIRR-1X9C4V3B")
                .activityType("TICKET_RESOLVED")
                .summary("Ticket resolved")
                .description("Annual SAML signing certificate rotation verified in staging and applied to production IdP metadata.")
                .actorUserId(1L)
                .actorEmail("admin.support@hyrrapp.com")
                .actorDisplayName("Platform Admin")
                .actorType("SUPPORT_AGENT")
                .previousValue("IN_PROGRESS")
                .newValue("RESOLVED")
                .fieldName("status")
                .visibility("CUSTOMER_VISIBLE")
                .reason("Certificate rotation completed")
                .createdAt(Instant.parse("2026-11-13T16:00:00Z"))
                .build());

        // Seed resolution record for ticket 5
        TicketResolutionRecordDto res5 = TicketResolutionRecordDto.builder()
                .resolutionId("RES-TCK-001")
                .ticketId(5L)
                .publicReference("HIRR-1X9C4V3B")
                .resolutionSummary("Annual SAML signing certificate rotation verified in staging and applied to production IdP metadata.")
                .resolutionCategory("CONFIGURATION_CORRECTED")
                .resolutionMethod("IN_APP_CONFIGURATION")
                .resolvedByUserId(1L)
                .resolvedByEmail("admin.support@hyrrapp.com")
                .resolvedByName("Platform Admin")
                .resolutionVersion(1)
                .createdAt(Instant.parse("2026-11-13T16:00:00Z"))
                .updatedAt(Instant.parse("2026-11-13T16:00:00Z"))
                .build();

        allResolutions.add(res5);
        resolutionsByRef.computeIfAbsent("HIRR-1X9C4V3B", k -> Collections.synchronizedList(new ArrayList<>())).add(res5);
    }

    @Override
    public HistorySummaryDto getSummary() {
        int totalHist = historyRepository != null ? Math.toIntExact(historyRepository.count()) : allHistoryRecords.size();
        int totalRes = resolutionRepository != null ? Math.toIntExact(resolutionRepository.count()) : allResolutions.size();
        int custVis = historyRepository != null
                ? Math.toIntExact(historyRepository.countByVisibilityIgnoreCase("CUSTOMER_VISIBLE"))
                : (int) allHistoryRecords.stream().filter(TicketHistoryRecordDto::isCustomerVisible).count();
        int internalOnly = totalHist - custVis;

        return HistorySummaryDto.builder()
                .totalHistoryRecords(totalHist)
                .totalResolutions(totalRes)
                .customerVisibleRecords(custVis)
                .internalOnlyRecords(internalOnly)
                .activityTypes(new ArrayList<>(activityTypesByCode.values()))
                .resolutionCategories(new ArrayList<>(resolutionCategories))
                .resolutionMethods(new ArrayList<>(resolutionMethods))
                .securityInvariants(new ArrayList<>(securityInvariants))
                .build();
    }

    @Override
    @Transactional
    public TicketHistoryRecordDto recordActivity(TicketHistoryRecordDto record) {
        if (record == null) return null;
        if (record.getTicketId() == null
                || record.getPublicReference() == null || record.getPublicReference().isBlank()
                || record.getActivityType() == null || record.getActivityType().isBlank()
                || record.getSummary() == null || record.getSummary().isBlank()) {
            throw new IllegalArgumentException("Ticket history requires ticket ID, reference, activity type, and summary");
        }

        if (record.getHistoryId() == null || record.getHistoryId().isBlank()) {
            record.setHistoryId("HIST-TCK-" + UUID.randomUUID().toString().replace("-", ""));
        }
        if (record.getCreatedAt() == null) {
            record.setCreatedAt(Instant.now());
        }
        if (record.getVisibility() == null || record.getVisibility().isBlank()) {
            ActivityTypeDefinitionDto def = activityTypesByCode.get(record.getActivityType());
            record.setVisibility(def != null ? def.getDefaultVisibility() : "CUSTOMER_VISIBLE");
        }
        if (record.getActorType() == null || record.getActorType().isBlank()) {
            record.setActorType("SYSTEM");
        }

        if (record.getActorUserId() == null && (record.getActorEmail() == null || record.getActorEmail().isBlank())) {
            record.setActorEmail("system@hyrrapp.internal");
        }
        if (historyRepository != null) {
            SupportTicketHistoryEntity saved = historyRepository.saveAndFlush(toHistoryEntity(record));
            return toHistoryDto(saved);
        } else {
            allHistoryRecords.add(0, record);
            if (record.getPublicReference() != null) {
                String normRef = record.getPublicReference().trim().toUpperCase();
                historyByRef.computeIfAbsent(normRef, k -> Collections.synchronizedList(new ArrayList<>())).add(0, record);
            }
        }

        log.info("Recorded ticket history [{}] for reference {}: {}",
                record.getActivityType(), record.getPublicReference(), record.getSummary());
        return record;
    }

    @Override
    public TicketPageResponse<TicketHistoryRecordDto> getTicketHistory(
            String publicReference,
            int page,
            int size,
            String activityType,
            Long callerUserId,
            String callerEmail,
            boolean isSupportAgent) {

        if (publicReference == null || publicReference.isBlank()) {
            throw new BadRequestException("Public ticket reference is required");
        }
        String normRef = publicReference.trim().toUpperCase();

        // Anti-IDOR Authorization Check via SupportTicketService
        TicketDto ticket = getAuthorizedTicket(normRef, callerUserId, callerEmail, isSupportAgent);

        if (historyRepository != null) {
            int normalizedPage = Math.max(0, page);
            int normalizedSize = Math.max(1, Math.min(size, 100));
            Page<SupportTicketHistoryEntity> result = historyRepository.findTicketTimeline(
                    normRef,
                    activityType == null || activityType.isBlank() ? null : activityType.trim(),
                    isSupportAgent,
                    PageRequest.of(normalizedPage, normalizedSize));
            return pageResponse(result.map(this::toHistoryDto));
        }

        List<TicketHistoryRecordDto> records = historyByRef.getOrDefault(normRef, Collections.emptyList());

        // Filter by visibility: customers MUST NOT receive internal-only entries
        List<TicketHistoryRecordDto> filtered = records.stream()
                .filter(r -> isSupportAgent || r.isCustomerVisible())
                .filter(r -> activityType == null || activityType.isBlank() || activityType.equalsIgnoreCase(r.getActivityType()))
                .sorted(Comparator.comparing(TicketHistoryRecordDto::getCreatedAt).reversed())
                .collect(Collectors.toList());

        return paginate(filtered, page, size);
    }

    @Override
    @Transactional
    public TicketResolutionRecordDto createOrUpdateResolution(
            String publicReference,
            CreateResolutionRecordRequest request,
            Long callerUserId,
            String callerEmail,
            String callerName,
            boolean isSupportAgent,
            String clientIp) {

        if (callerUserId == null || callerEmail == null || callerEmail.isBlank()) {
            throw new AccessDeniedException("A persisted authenticated user is required to record a resolution");
        }
        if (!isSupportAgent) {
            throw new AccessDeniedException("Access denied: Only authorized support agents or administrators can resolve tickets");
        }
        if (request == null || request.getResolutionSummary() == null || request.getResolutionSummary().trim().length() < 10) {
            throw new BadRequestException("Resolution summary must be at least 10 characters");
        }

        String normRef = publicReference != null ? publicReference.trim().toUpperCase() : "";
        TicketDto ticket = getAuthorizedTicket(normRef, callerUserId, callerEmail, isSupportAgent);

        if (ticketRepository != null) {
            ticketRepository.findByPublicReferenceForUpdate(normRef)
                    .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", normRef));
        }
        int nextVersion = resolutionRepository != null
                ? Math.toIntExact(resolutionRepository.countByPublicReferenceIgnoreCase(normRef)) + 1
                : resolutionsByRef.computeIfAbsent(normRef, k -> Collections.synchronizedList(new ArrayList<>())).size() + 1;
        String resId = "RES-TCK-" + UUID.randomUUID().toString().replace("-", "");

        TicketResolutionRecordDto resolution = TicketResolutionRecordDto.builder()
                .resolutionId(resId)
                .ticketId(ticket.getId())
                .publicReference(normRef)
                .resolutionSummary(request.getResolutionSummary().trim())
                .resolutionCategory(request.getResolutionCategory() != null ? request.getResolutionCategory() : "WORKAROUND_PROVIDED")
                .resolutionMethod(request.getResolutionMethod() != null ? request.getResolutionMethod() : "IN_APP_CONFIGURATION")
                .resolvedByUserId(callerUserId)
                .resolvedByEmail(callerEmail)
                .resolvedByName(callerName != null ? callerName : "Support Engineer")
                .supportingEvidenceUrl(request.getSupportingEvidenceUrl())
                .resolutionVersion(nextVersion)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        if (resolutionRepository != null) {
            resolution = toResolutionDto(resolutionRepository.saveAndFlush(toResolutionEntity(resolution)));
        } else {
            List<TicketResolutionRecordDto> existingList = resolutionsByRef.computeIfAbsent(normRef, k -> Collections.synchronizedList(new ArrayList<>()));
            existingList.add(0, resolution);
            allResolutions.add(0, resolution);
        }

        // Record History Activity
        String activityType = nextVersion == 1 ? "TICKET_RESOLVED" : "RESOLUTION_UPDATED";
        String summary = nextVersion == 1 ? "Ticket resolved with resolution record " + resId : "Resolution updated to revision v" + nextVersion;

        recordActivity(TicketHistoryRecordDto.builder()
                .ticketId(ticket.getId())
                .publicReference(normRef)
                .activityType(activityType)
                .summary(summary)
                .description(resolution.getResolutionSummary())
                .actorUserId(callerUserId)
                .actorEmail(callerEmail)
                .actorDisplayName(callerName != null ? callerName : "Support Engineer")
                .actorType("SUPPORT_AGENT")
                .previousValue(nextVersion > 1 ? "v" + (nextVersion - 1) : null)
                .newValue("v" + nextVersion)
                .fieldName("resolution")
                .visibility("CUSTOMER_VISIBLE")
                .reason(resolution.getResolutionCategory())
                .createdAt(Instant.now())
                .build());

        log.info("Recorded resolution {} (v{}) for ticket {}", resId, nextVersion, normRef);
        return resolution;
    }

    @Override
    public Optional<TicketResolutionRecordDto> getLatestResolution(
            String publicReference,
            Long callerUserId,
            boolean isSupportAgent) {

        return getLatestResolution(publicReference, callerUserId, null, isSupportAgent);
    }

    @Override
    public Optional<TicketResolutionRecordDto> getLatestResolution(
            String publicReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportAgent) {

        String normRef = publicReference != null ? publicReference.trim().toUpperCase() : "";
        getAuthorizedTicket(normRef, callerUserId, callerEmail, isSupportAgent);

        List<TicketResolutionRecordDto> list = resolutionRepository != null
                ? resolutionRepository.findByPublicReferenceIgnoreCaseOrderByResolutionVersionDesc(normRef)
                    .stream().map(this::toResolutionDto).collect(Collectors.toList())
                : resolutionsByRef.get(normRef);
        if (list == null || list.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(list.get(0));
    }

    @Override
    public List<TicketResolutionRecordDto> getResolutionHistory(
            String publicReference,
            Long callerUserId,
            boolean isSupportAgent) {

        return getResolutionHistory(publicReference, callerUserId, null, isSupportAgent);
    }

    @Override
    public List<TicketResolutionRecordDto> getResolutionHistory(
            String publicReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportAgent) {

        String normRef = publicReference != null ? publicReference.trim().toUpperCase() : "";
        getAuthorizedTicket(normRef, callerUserId, callerEmail, isSupportAgent);

        if (resolutionRepository != null) {
            return resolutionRepository.findByPublicReferenceIgnoreCaseOrderByResolutionVersionDesc(normRef)
                    .stream().map(this::toResolutionDto).collect(Collectors.toList());
        }
        return resolutionsByRef.getOrDefault(normRef, Collections.emptyList());
    }

    private TicketPageResponse<TicketHistoryRecordDto> pageResponse(Page<TicketHistoryRecordDto> page) {
        return TicketPageResponse.<TicketHistoryRecordDto>builder()
                .items(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(Math.toIntExact(page.getTotalElements()))
                .totalPages(Math.max(1, page.getTotalPages()))
                .hasNext(page.hasNext())
                .hasPrevious(page.hasPrevious())
                .build();
    }

    private SupportTicketHistoryEntity toHistoryEntity(TicketHistoryRecordDto record) {
        SupportTicketHistoryEntity entity = new SupportTicketHistoryEntity();
        entity.setHistoryId(record.getHistoryId());
        entity.setTicketId(record.getTicketId());
        entity.setPublicReference(record.getPublicReference().trim().toUpperCase());
        entity.setActivityType(record.getActivityType());
        entity.setSummary(record.getSummary());
        entity.setDescription(record.getDescription());
        entity.setActorUserId(record.getActorUserId());
        entity.setActorEmail(record.getActorEmail());
        entity.setActorDisplayName(record.getActorDisplayName());
        entity.setActorType(record.getActorType());
        entity.setPreviousValue(record.getPreviousValue());
        entity.setNewValue(record.getNewValue());
        entity.setFieldName(record.getFieldName());
        entity.setReason(record.getReason());
        entity.setVisibility(record.getVisibility());
        try {
            entity.setMetadataJson(record.getMetadata() == null ? null : objectMapper.writeValueAsString(record.getMetadata()));
        } catch (Exception ex) {
            throw new IllegalArgumentException("Ticket history metadata is not serializable", ex);
        }
        entity.setCorrelationId(record.getCorrelationId());
        entity.setCreatedAt(record.getCreatedAt());
        return entity;
    }

    private TicketHistoryRecordDto toHistoryDto(SupportTicketHistoryEntity entity) {
        Map<String, Object> metadata = null;
        if (entity.getMetadataJson() != null && !entity.getMetadataJson().isBlank()) {
            try {
                metadata = objectMapper.readValue(entity.getMetadataJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() { });
            } catch (Exception ex) {
                throw new IllegalStateException("Stored ticket history metadata is invalid", ex);
            }
        }
        return TicketHistoryRecordDto.builder()
                .historyId(entity.getHistoryId())
                .ticketId(entity.getTicketId())
                .publicReference(entity.getPublicReference())
                .activityType(entity.getActivityType())
                .summary(entity.getSummary())
                .description(entity.getDescription())
                .actorUserId(entity.getActorUserId())
                .actorEmail(entity.getActorEmail())
                .actorDisplayName(entity.getActorDisplayName())
                .actorType(entity.getActorType())
                .previousValue(entity.getPreviousValue())
                .newValue(entity.getNewValue())
                .fieldName(entity.getFieldName())
                .reason(entity.getReason())
                .visibility(entity.getVisibility())
                .metadata(metadata)
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private SupportTicketResolutionEntity toResolutionEntity(TicketResolutionRecordDto record) {
        SupportTicketResolutionEntity entity = new SupportTicketResolutionEntity();
        entity.setResolutionId(record.getResolutionId());
        entity.setTicketId(record.getTicketId());
        entity.setPublicReference(record.getPublicReference());
        entity.setResolutionSummary(record.getResolutionSummary());
        entity.setResolutionCategory(record.getResolutionCategory());
        entity.setResolutionMethod(record.getResolutionMethod());
        entity.setResolvedByUserId(record.getResolvedByUserId());
        entity.setResolvedByEmail(record.getResolvedByEmail());
        entity.setResolvedByName(record.getResolvedByName());
        entity.setSupportingEvidenceUrl(record.getSupportingEvidenceUrl());
        entity.setResolutionVersion(record.getResolutionVersion());
        entity.setCreatedAt(record.getCreatedAt());
        entity.setUpdatedAt(record.getUpdatedAt());
        return entity;
    }

    private TicketResolutionRecordDto toResolutionDto(SupportTicketResolutionEntity entity) {
        return TicketResolutionRecordDto.builder()
                .resolutionId(entity.getResolutionId())
                .ticketId(entity.getTicketId())
                .publicReference(entity.getPublicReference())
                .resolutionSummary(entity.getResolutionSummary())
                .resolutionCategory(entity.getResolutionCategory())
                .resolutionMethod(entity.getResolutionMethod())
                .resolvedByUserId(entity.getResolvedByUserId())
                .resolvedByEmail(entity.getResolvedByEmail())
                .resolvedByName(entity.getResolvedByName())
                .supportingEvidenceUrl(entity.getSupportingEvidenceUrl())
                .resolutionVersion(entity.getResolutionVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    @Override
    public void recordTicketCreated(TicketDto ticket, Long actorUserId, String actorEmail, String actorName, String actorType) {
        if (ticket == null) return;
        if (actorUserId == null || actorEmail == null || actorEmail.isBlank()) {
            throw new IllegalArgumentException("Ticket creation history requires a persisted actor");
        }
        recordActivity(TicketHistoryRecordDto.builder()
                .ticketId(ticket.getId())
                .publicReference(ticket.getPublicReference())
                .activityType("TICKET_CREATED")
                .summary("Support ticket created (" + ticket.getPublicReference() + ")")
                .description(ticket.getSubject())
                .actorUserId(actorUserId)
                .actorEmail(actorEmail)
                .actorDisplayName(actorName != null ? actorName : "Requester")
                .actorType(actorType != null ? actorType : "CUSTOMER")
                .newValue("OPEN")
                .fieldName("status")
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.now())
                .build());
    }

    @Override
    public void recordFieldChange(Long ticketId, String publicReference, String activityType, String summary,
                                  String fieldName, String previousValue, String newValue, String reason,
                                  String visibility, Long actorUserId, String actorEmail, String actorName, String actorType) {

        // Deduplication / No-op check: do not record if values are identical
        if (previousValue != null && previousValue.equals(newValue)) {
            return;
        }

        recordActivity(TicketHistoryRecordDto.builder()
                .ticketId(ticketId)
                .publicReference(publicReference)
                .activityType(activityType != null ? activityType : "TICKET_DETAILS_UPDATED")
                .summary(summary != null ? summary : fieldName + " updated")
                .description(fieldName + " changed from [" + previousValue + "] to [" + newValue + "]")
                .actorUserId(actorUserId)
                .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.internal")
                .actorDisplayName(actorName != null ? actorName : "User")
                .actorType(actorType != null ? actorType : (actorUserId == null ? "SYSTEM" : "SUPPORT_AGENT"))
                .previousValue(previousValue)
                .newValue(newValue)
                .fieldName(fieldName)
                .reason(reason)
                .visibility(visibility != null ? visibility : "CUSTOMER_VISIBLE")
                .createdAt(Instant.now())
                .build());
    }

    @Override
    public void recordStatusTransition(Long ticketId, String publicReference, String previousStatus, String nextStatus,
                                        String reason, String resolutionSummary, Long actorUserId, String actorEmail,
                                        String actorName, String actorType) {

        if (previousStatus != null && previousStatus.equalsIgnoreCase(nextStatus)) {
            return;
        }

        String activityType = "STATUS_CHANGED";
        if ("RESOLVED".equalsIgnoreCase(nextStatus)) {
            activityType = "TICKET_RESOLVED";
        } else if ("IN_PROGRESS".equalsIgnoreCase(nextStatus) && "RESOLVED".equalsIgnoreCase(previousStatus)) {
            activityType = "TICKET_REOPENED";
        }

        String summary = "Status changed: " + previousStatus + " -> " + nextStatus;
        String desc = resolutionSummary != null && !resolutionSummary.isBlank() ? resolutionSummary : (reason != null ? reason : summary);

        recordActivity(TicketHistoryRecordDto.builder()
                .ticketId(ticketId)
                .publicReference(publicReference)
                .activityType(activityType)
                .summary(summary)
                .description(desc)
                .actorUserId(actorUserId)
                .actorEmail(actorEmail != null ? actorEmail : "system@hyrrapp.com")
                .actorDisplayName(actorName != null ? actorName : "User")
                .actorType(actorType != null ? actorType : (actorUserId == null ? "SYSTEM" : "SUPPORT_AGENT"))
                .previousValue(previousStatus)
                .newValue(nextStatus)
                .fieldName("status")
                .reason(reason)
                .visibility("CUSTOMER_VISIBLE")
                .createdAt(Instant.now())
                .build());
    }

    private TicketDto getAuthorizedTicket(String publicReference, Long callerUserId, String callerEmail, boolean isSupportAgent) {
        if (supportTicketService == null) {
            throw new IllegalStateException("Support ticket service is required for history authorization");
        }
        if (callerUserId == null) {
            throw new AccessDeniedException("A persisted authenticated user is required to read ticket history");
        }
        return supportTicketService.getTicketByReference(publicReference, callerUserId, callerEmail, isSupportAgent, null);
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
}

