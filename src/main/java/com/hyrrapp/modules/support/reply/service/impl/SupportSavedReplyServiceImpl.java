package com.hyrrapp.modules.support.reply.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.domain.SupportSavedReplyEntity;
import com.hyrrapp.modules.support.reply.domain.SupportSavedReplyFavoriteEntity;
import com.hyrrapp.modules.support.reply.dto.*;
import com.hyrrapp.modules.support.reply.placeholder.ContextualPlaceholderEngine;
import com.hyrrapp.modules.support.reply.repository.SupportSavedReplyFavoriteRepository;
import com.hyrrapp.modules.support.reply.repository.SupportSavedReplyRepository;
import com.hyrrapp.modules.support.reply.service.SupportSavedReplyService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
@Slf4j
public class SupportSavedReplyServiceImpl implements SupportSavedReplyService {

    private final ObjectMapper objectMapper;
    private final SupportSavedReplyRepository replyRepository;
    private final SupportSavedReplyFavoriteRepository favoriteRepository;
    private final ContextualPlaceholderEngine placeholderEngine;
    private final SupportTicketService supportTicketService;

    // Fast thread-safe in-memory cache for fast lookups & guaranteed seed parity
    private final Map<String, SupportSavedReplyDto> templatesById = new ConcurrentHashMap<>();
    private final Map<Long, Set<String>> userFavorites = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(100);

    public SupportSavedReplyServiceImpl(
            ObjectMapper objectMapper,
            @Autowired(required = false) SupportSavedReplyRepository replyRepository,
            @Autowired(required = false) SupportSavedReplyFavoriteRepository favoriteRepository,
            ContextualPlaceholderEngine placeholderEngine,
            @Lazy SupportTicketService supportTicketService) {
        this.objectMapper = objectMapper;
        this.replyRepository = replyRepository;
        this.favoriteRepository = favoriteRepository;
        this.placeholderEngine = placeholderEngine;
        this.supportTicketService = supportTicketService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-saved-replies-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("seedTemplates")) {
                        for (JsonNode tplNode : root.get("seedTemplates")) {
                            String tplId = tplNode.get("templateId").asText();
                            String name = tplNode.get("name").asText();
                            String category = tplNode.has("category") ? tplNode.get("category").asText() : "GENERAL";
                            String commCtx = tplNode.has("communicationContext") ? tplNode.get("communicationContext").asText() : "CUSTOMER_REPLY";
                            String visScope = tplNode.has("visibilityScope") ? tplNode.get("visibilityScope").asText() : "GLOBAL";
                            String companyId = tplNode.has("companyId") ? tplNode.get("companyId").asText() : "GLOBAL";
                            String status = tplNode.has("status") ? tplNode.get("status").asText() : "ACTIVE";

                            String body = getSeedBody(tplId);

                            SupportSavedReplyDto dto = SupportSavedReplyDto.builder()
                                    .templateId(tplId)
                                    .name(name)
                                    .description("Built-in system response template")
                                    .category(category)
                                    .body(body)
                                    .communicationContext(commCtx)
                                    .visibilityScope(visScope)
                                    .companyId(companyId)
                                    .creatorUserId(1L)
                                    .creatorName("System Administrator")
                                    .creatorEmail("system@hirrapp.com")
                                    .status(status)
                                    .usageCount(10)
                                    .tags(List.of(category.toLowerCase(Locale.ROOT), "system", "canned"))
                                    .favorite(false)
                                    .canEdit(true)
                                    .canArchive(true)
                                    .createdAt(Instant.now())
                                    .updatedAt(Instant.now())
                                    .version(1L)
                                    .build();

                            templatesById.put(tplId, dto);

                            if (replyRepository != null) {
                                try {
                                    if (replyRepository.findByTemplateId(tplId).isEmpty()) {
                                        SupportSavedReplyEntity entity = mapDtoToEntity(dto);
                                        replyRepository.save(entity);
                                    }
                                } catch (Exception e) {
                                    log.debug("Database sync skipped for seed template {}: {}", tplId, e.getMessage());
                                }
                            }
                        }
                    }
                }
            }
            log.info("Initialized SupportSavedReplyService with {} seed templates", templatesById.size());
        } catch (Exception e) {
            log.warn("Could not load support saved replies catalog: {}", e.getMessage());
        }
    }

    @Override
    public SavedReplyPageResponse getSavedReplies(
            String search,
            String category,
            String visibilityScope,
            String communicationContext,
            int page,
            int size,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access denied: only support staff can access saved replies");
        }

        Set<String> favs = callerUserId != null ? userFavorites.getOrDefault(callerUserId, Collections.emptySet()) : Collections.emptySet();

        List<SupportSavedReplyDto> accessible = templatesById.values().stream()
                .filter(t -> "ACTIVE".equalsIgnoreCase(t.getStatus()))
                .filter(t -> isTemplateAccessible(t, callerUserId, companyScope))
                .filter(t -> {
                    if (search != null && !search.isBlank()) {
                        String q = search.trim().toLowerCase(Locale.ROOT);
                        boolean nameMatch = t.getName() != null && t.getName().toLowerCase(Locale.ROOT).contains(q);
                        boolean descMatch = t.getDescription() != null && t.getDescription().toLowerCase(Locale.ROOT).contains(q);
                        boolean bodyMatch = t.getBody() != null && t.getBody().toLowerCase(Locale.ROOT).contains(q);
                        return nameMatch || descMatch || bodyMatch;
                    }
                    return true;
                })
                .filter(t -> {
                    if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
                        return category.equalsIgnoreCase(t.getCategory());
                    }
                    return true;
                })
                .filter(t -> {
                    if (visibilityScope != null && !visibilityScope.isBlank() && !"ALL".equalsIgnoreCase(visibilityScope)) {
                        return visibilityScope.equalsIgnoreCase(t.getVisibilityScope());
                    }
                    return true;
                })
                .filter(t -> {
                    if (communicationContext != null && !communicationContext.isBlank() && !"ALL".equalsIgnoreCase(communicationContext)) {
                        if ("BOTH".equalsIgnoreCase(t.getCommunicationContext())) {
                            return true;
                        }
                        return communicationContext.equalsIgnoreCase(t.getCommunicationContext());
                    }
                    return true;
                })
                .sorted(Comparator.comparing(SupportSavedReplyDto::getUsageCount, Comparator.reverseOrder())
                        .thenComparing(SupportSavedReplyDto::getName))
                .map(t -> enrichDto(t, callerUserId, favs.contains(t.getTemplateId())))
                .collect(Collectors.toList());

        int totalElements = accessible.size();
        int safePage = Math.max(0, page);
        int safeSize = size > 0 ? size : 20;
        int fromIndex = Math.min(safePage * safeSize, totalElements);
        int toIndex = Math.min(fromIndex + safeSize, totalElements);

        List<SupportSavedReplyDto> pageItems = accessible.subList(fromIndex, toIndex);

        return SavedReplyPageResponse.builder()
                .items(pageItems)
                .page(safePage)
                .size(safeSize)
                .totalElements(totalElements)
                .totalPages((int) Math.ceil((double) totalElements / safeSize))
                .build();
    }

    @Override
    public SupportSavedReplyDto getSavedReply(
            String templateId,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access denied: only support staff can view saved replies");
        }

        SupportSavedReplyDto dto = templatesById.get(templateId);
        if (dto == null) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        if (!isTemplateAccessible(dto, callerUserId, companyScope)) {
            // Anti-IDOR: Prevent unauthorized enumeration
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        Set<String> favs = callerUserId != null ? userFavorites.getOrDefault(callerUserId, Collections.emptySet()) : Collections.emptySet();
        return enrichDto(dto, callerUserId, favs.contains(templateId));
    }

    @Override
    public SupportSavedReplyDto createSavedReply(
            CreateSavedReplyRequest request,
            Long callerUserId,
            String callerEmail,
            String callerName,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Only authorized support personnel can create saved replies");
        }

        if (request.getName() == null || request.getName().isBlank()) {
            throw new BadRequestException("Template name is required");
        }
        if (request.getBody() == null || request.getBody().isBlank()) {
            throw new BadRequestException("Template body is required");
        }

        // Validate placeholder tokens
        placeholderEngine.validateTemplatePlaceholders(request.getBody());

        String scope = request.getVisibilityScope() != null ? request.getVisibilityScope().trim().toUpperCase(Locale.ROOT) : "COMPANY";
        String context = request.getCommunicationContext() != null ? request.getCommunicationContext().trim().toUpperCase(Locale.ROOT) : "CUSTOMER_REPLY";

        if (!Set.of("PERSONAL", "TEAM", "COMPANY", "GLOBAL").contains(scope)) {
            throw new BadRequestException("Invalid visibility scope: " + scope);
        }
        if (!Set.of("CUSTOMER_REPLY", "INTERNAL_NOTE", "BOTH").contains(context)) {
            throw new BadRequestException("Invalid communication context: " + context);
        }

        // Resolve company ID
        String targetCompanyId = "GLOBAL";
        if ("COMPANY".equals(scope)) {
            targetCompanyId = (companyScope != null && !companyScope.isBlank()) ? companyScope : "GLOBAL";
        }

        String templateId = "TPL-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);

        SupportSavedReplyDto dto = SupportSavedReplyDto.builder()
                .templateId(templateId)
                .name(request.getName().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .category(request.getCategory() != null ? request.getCategory().trim().toUpperCase(Locale.ROOT) : "GENERAL")
                .body(request.getBody())
                .communicationContext(context)
                .visibilityScope(scope)
                .companyId(targetCompanyId)
                .teamId(request.getTeamId())
                .creatorUserId(callerUserId != null ? callerUserId : 0L)
                .creatorName(callerName != null && !callerName.isBlank() ? callerName : "Support Agent")
                .creatorEmail(callerEmail != null ? callerEmail : "agent@hirrapp.com")
                .status("ACTIVE")
                .usageCount(0)
                .tags(request.getTags() != null ? request.getTags() : Collections.emptyList())
                .favorite(false)
                .canEdit(true)
                .canArchive(true)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .version(1L)
                .build();

        templatesById.put(templateId, dto);

        if (replyRepository != null) {
            try {
                SupportSavedReplyEntity entity = mapDtoToEntity(dto);
                replyRepository.save(entity);
            } catch (Exception e) {
                log.warn("Database persistence failed for saved reply {}: {}", templateId, e.getMessage());
            }
        }

        return dto;
    }

    @Override
    public SupportSavedReplyDto updateSavedReply(
            String templateId,
            UpdateSavedReplyRequest request,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Only authorized support personnel can update saved replies");
        }

        SupportSavedReplyDto existing = templatesById.get(templateId);
        if (existing == null) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        // Authorization check: creator or global admin
        boolean isCreator = callerUserId != null && callerUserId.equals(existing.getCreatorUserId());
        boolean isGlobalScope = "GLOBAL".equalsIgnoreCase(companyScope);
        if (!isCreator && !isGlobalScope && !"GLOBAL".equalsIgnoreCase(existing.getVisibilityScope())) {
            throw new AccessDeniedException("You do not have permission to modify this saved reply");
        }

        if ("ARCHIVED".equalsIgnoreCase(existing.getStatus())) {
            throw new BadRequestException("Cannot update an archived template");
        }

        // Concurrency check
        if (request.getVersion() != null && !request.getVersion().equals(existing.getVersion())) {
            throw new BadRequestException("Template was modified concurrently. Please refresh and retry.");
        }

        if (request.getBody() != null) {
            placeholderEngine.validateTemplatePlaceholders(request.getBody());
            existing.setBody(request.getBody());
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            existing.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            existing.setDescription(request.getDescription().trim());
        }
        if (request.getCategory() != null) {
            existing.setCategory(request.getCategory().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getCommunicationContext() != null) {
            existing.setCommunicationContext(request.getCommunicationContext().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getVisibilityScope() != null) {
            existing.setVisibilityScope(request.getVisibilityScope().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getTeamId() != null) {
            existing.setTeamId(request.getTeamId());
        }
        if (request.getTags() != null) {
            existing.setTags(request.getTags());
        }

        existing.setVersion(existing.getVersion() + 1);
        existing.setUpdatedAt(Instant.now());

        if (replyRepository != null) {
            try {
                replyRepository.findByTemplateId(templateId).ifPresent(entity -> {
                    entity.setName(existing.getName());
                    entity.setDescription(existing.getDescription());
                    entity.setCategory(existing.getCategory());
                    entity.setBody(existing.getBody());
                    entity.setCommunicationContext(existing.getCommunicationContext());
                    entity.setVisibilityScope(existing.getVisibilityScope());
                    entity.setTeamId(existing.getTeamId());
                    entity.setTags(existing.getTags() != null ? String.join(",", existing.getTags()) : null);
                    entity.setVersion(existing.getVersion());
                    entity.setUpdatedAt(Instant.now());
                    replyRepository.save(entity);
                });
            } catch (Exception e) {
                log.warn("Database update failed for saved reply {}: {}", templateId, e.getMessage());
            }
        }

        return existing;
    }

    @Override
    public SupportSavedReplyDto archiveSavedReply(
            String templateId,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Only authorized support personnel can archive saved replies");
        }

        SupportSavedReplyDto existing = templatesById.get(templateId);
        if (existing == null) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        boolean isCreator = callerUserId != null && callerUserId.equals(existing.getCreatorUserId());
        boolean isGlobalScope = "GLOBAL".equalsIgnoreCase(companyScope);
        if (!isCreator && !isGlobalScope) {
            throw new AccessDeniedException("You do not have permission to archive this saved reply");
        }

        existing.setStatus("ARCHIVED");
        existing.setUpdatedAt(Instant.now());

        if (replyRepository != null) {
            try {
                replyRepository.findByTemplateId(templateId).ifPresent(entity -> {
                    entity.setStatus("ARCHIVED");
                    entity.setUpdatedAt(Instant.now());
                    replyRepository.save(entity);
                });
            } catch (Exception e) {
                log.warn("Database archive update failed for saved reply {}: {}", templateId, e.getMessage());
            }
        }

        return existing;
    }

    @Override
    public SupportSavedReplyDto restoreSavedReply(
            String templateId,
            Long callerUserId,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Only authorized support personnel can restore saved replies");
        }

        SupportSavedReplyDto existing = templatesById.get(templateId);
        if (existing == null) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        boolean isCreator = callerUserId != null && callerUserId.equals(existing.getCreatorUserId());
        boolean isGlobalScope = "GLOBAL".equalsIgnoreCase(companyScope);
        if (!isCreator && !isGlobalScope) {
            throw new AccessDeniedException("You do not have permission to restore this saved reply");
        }

        existing.setStatus("ACTIVE");
        existing.setUpdatedAt(Instant.now());

        if (replyRepository != null) {
            try {
                replyRepository.findByTemplateId(templateId).ifPresent(entity -> {
                    entity.setStatus("ACTIVE");
                    entity.setUpdatedAt(Instant.now());
                    replyRepository.save(entity);
                });
            } catch (Exception e) {
                log.warn("Database restore update failed for saved reply {}: {}", templateId, e.getMessage());
            }
        }

        return existing;
    }

    @Override
    public SavedReplyPreviewResponse previewSavedReply(
            String templateId,
            PreviewSavedReplyRequest request,
            UserPrincipal agentPrincipal,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Only authorized support personnel can preview saved replies");
        }

        Long callerUserId = agentPrincipal != null ? agentPrincipal.getId() : 0L;
        SupportSavedReplyDto template = templatesById.get(templateId);
        if (template == null) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        if (!isTemplateAccessible(template, callerUserId, companyScope)) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        TicketDto ticket = null;
        if (request != null && request.getTicketReference() != null && !request.getTicketReference().isBlank()) {
            String normRef = request.getTicketReference().trim().toUpperCase(Locale.ROOT);
            ticket = supportTicketService.findTicketByReference(normRef)
                    .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", normRef));

            // Anti-IDOR Authorization Check on the ticket
            if (companyScope != null && !companyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(companyScope)) {
                if (ticket.getCompanyId() != null && !companyScope.equalsIgnoreCase(ticket.getCompanyId())) {
                    throw new ResourceNotFoundException("SupportTicket", "reference", normRef);
                }
            }
        }

        // Communication context compatibility check
        boolean contextCompatible = true;
        String targetCtx = request != null && request.getTargetContext() != null ? request.getTargetContext().trim().toUpperCase(Locale.ROOT) : null;
        if (targetCtx != null) {
            if ("INTERNAL_NOTE".equalsIgnoreCase(template.getCommunicationContext()) && "CUSTOMER_REPLY".equalsIgnoreCase(targetCtx)) {
                contextCompatible = false;
                log.warn("Context mismatch: internal note template {} attempted for customer reply composer", templateId);
            }
        }

        ContextualPlaceholderEngine.ResolutionResult result = placeholderEngine.resolve(template.getBody(), ticket, agentPrincipal);

        return SavedReplyPreviewResponse.builder()
                .templateId(template.getTemplateId())
                .templateName(template.getName())
                .rawBody(template.getBody())
                .renderedBody(result.renderedText())
                .communicationContext(template.getCommunicationContext())
                .targetContext(targetCtx)
                .contextCompatible(contextCompatible)
                .resolvedPlaceholders(result.resolvedTokens())
                .unresolvedPlaceholders(result.unresolvedTokens())
                .ticketReference(ticket != null ? ticket.getPublicReference() : null)
                .requesterName(ticket != null ? ticket.getRequesterName() : null)
                .build();
    }

    @Override
    public SupportSavedReplyDto toggleFavorite(String templateId, Long callerUserId) {
        if (callerUserId == null) {
            throw new AccessDeniedException("User must be authenticated to favorite templates");
        }

        SupportSavedReplyDto template = templatesById.get(templateId);
        if (template == null) {
            throw new ResourceNotFoundException("SupportSavedReply", "id", templateId);
        }

        Set<String> userFavs = userFavorites.computeIfAbsent(callerUserId, k -> Collections.newSetFromMap(new ConcurrentHashMap<>()));
        boolean isFav;
        if (userFavs.contains(templateId)) {
            userFavs.remove(templateId);
            isFav = false;
            if (favoriteRepository != null) {
                try {
                    favoriteRepository.deleteByTemplateIdAndUserId(templateId, callerUserId);
                } catch (Exception ignored) {}
            }
        } else {
            userFavs.add(templateId);
            isFav = true;
            if (favoriteRepository != null) {
                try {
                    favoriteRepository.save(SupportSavedReplyFavoriteEntity.builder()
                            .templateId(templateId)
                            .userId(callerUserId)
                            .createdAt(Instant.now())
                            .build());
                } catch (Exception ignored) {}
            }
        }

        return enrichDto(template, callerUserId, isFav);
    }

    @Override
    public void recordTemplateUsage(String templateId) {
        SupportSavedReplyDto template = templatesById.get(templateId);
        if (template != null) {
            template.setUsageCount(template.getUsageCount() + 1);
            if (replyRepository != null) {
                try {
                    replyRepository.findByTemplateId(templateId).ifPresent(entity -> {
                        entity.setUsageCount(entity.getUsageCount() + 1);
                        replyRepository.save(entity);
                    });
                } catch (Exception ignored) {}
            }
        }
    }

    private boolean isTemplateAccessible(SupportSavedReplyDto template, Long callerUserId, String companyScope) {
        if ("GLOBAL".equalsIgnoreCase(template.getVisibilityScope())) {
            return true;
        }
        if ("COMPANY".equalsIgnoreCase(template.getVisibilityScope())) {
            if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
                return true;
            }
            return companyScope.equalsIgnoreCase(template.getCompanyId());
        }
        if ("PERSONAL".equalsIgnoreCase(template.getVisibilityScope())) {
            return callerUserId != null && callerUserId.equals(template.getCreatorUserId());
        }
        if ("TEAM".equalsIgnoreCase(template.getVisibilityScope())) {
            return true; // Team scope permits authorized support agents
        }
        return false;
    }

    private SupportSavedReplyDto enrichDto(SupportSavedReplyDto src, Long callerUserId, boolean favorite) {
        boolean isOwner = callerUserId != null && callerUserId.equals(src.getCreatorUserId());
        return SupportSavedReplyDto.builder()
                .templateId(src.getTemplateId())
                .name(src.getName())
                .description(src.getDescription())
                .category(src.getCategory())
                .body(src.getBody())
                .communicationContext(src.getCommunicationContext())
                .visibilityScope(src.getVisibilityScope())
                .companyId(src.getCompanyId())
                .teamId(src.getTeamId())
                .creatorUserId(src.getCreatorUserId())
                .creatorName(src.getCreatorName())
                .creatorEmail(src.getCreatorEmail())
                .status(src.getStatus())
                .usageCount(src.getUsageCount())
                .tags(src.getTags())
                .favorite(favorite)
                .canEdit(isOwner || "GLOBAL".equalsIgnoreCase(src.getVisibilityScope()))
                .canArchive(isOwner || "GLOBAL".equalsIgnoreCase(src.getVisibilityScope()))
                .createdAt(src.getCreatedAt())
                .updatedAt(src.getUpdatedAt())
                .version(src.getVersion())
                .build();
    }

    private SupportSavedReplyEntity mapDtoToEntity(SupportSavedReplyDto dto) {
        return SupportSavedReplyEntity.builder()
                .templateId(dto.getTemplateId())
                .name(dto.getName())
                .description(dto.getDescription())
                .category(dto.getCategory())
                .body(dto.getBody())
                .communicationContext(dto.getCommunicationContext())
                .visibilityScope(dto.getVisibilityScope())
                .companyId(dto.getCompanyId())
                .teamId(dto.getTeamId())
                .creatorUserId(dto.getCreatorUserId())
                .creatorName(dto.getCreatorName())
                .creatorEmail(dto.getCreatorEmail())
                .status(dto.getStatus())
                .usageCount(dto.getUsageCount() != null ? dto.getUsageCount() : 0)
                .tags(dto.getTags() != null ? String.join(",", dto.getTags()) : null)
                .createdAt(dto.getCreatedAt() != null ? dto.getCreatedAt() : Instant.now())
                .updatedAt(dto.getUpdatedAt() != null ? dto.getUpdatedAt() : Instant.now())
                .version(dto.getVersion() != null ? dto.getVersion() : 1L)
                .build();
    }

    private String getSeedBody(String templateId) {
        return switch (templateId) {
            case "TPL-HIRR-001" -> "Hello {{requester.name}},\n\nThank you for contacting HirrApp Support regarding ticket {{ticket.reference}} (\"{{ticket.subject}}\").\n\nWe have received your request and our team is currently investigating the issue. Your case priority has been set to {{ticket.priority}}. We will follow up with further updates as soon as possible.\n\nBest regards,\n{{agent.name}}\nHirrApp Customer Support";
            case "TPL-HIRR-002" -> "Hi {{requester.name}},\n\nTo help us diagnose and resolve ticket {{ticket.reference}} quickly, could you please provide a few additional details:\n\n1. The exact steps to reproduce the behavior.\n2. Relevant screenshots or screen recordings showing the error.\n3. Your current browser and operating system version.\n\nOnce we receive this information, we will proceed immediately with our investigation.\n\nThank you for your cooperation!\n{{agent.name}}";
            case "TPL-HIRR-003" -> "Hi {{requester.name}},\n\nWe believe the issue described in ticket {{ticket.reference}} (\"{{ticket.subject}}\") has now been resolved.\n\nCould you please verify that everything is working as expected on your end? If you still experience any issues, simply reply to this thread and we will continue assisting you.\n\nThank you for choosing HirrApp!\n{{agent.name}}";
            case "TPL-HIRR-004" -> "[ENGINEERING ESCALATION HANDOFF]\nTicket Reference: {{ticket.reference}}\nRequester: {{requester.name}} ({{requester.email}})\nCurrent Status: {{ticket.status}} | Priority: {{ticket.priority}}\nAssigned Queue: {{ticket.queue}}\n\nSummary of Issue:\n- Root cause investigation required.\n- Repro steps verified by {{agent.name}}.\n- Relevant attachments uploaded to case evidence.\n\nEscalated by: {{agent.name}}";
            case "TPL-HIRR-005" -> "[INTERNAL BILLING RECORD]\nTicket: {{ticket.reference}}\nAccount Holder: {{requester.name}}\nCompany: {{company.name}}\n\nAction Performed:\n- Verified subscription status and invoice history.\n- Escalated to finance/accounts receivable for review.\nNotes logged by: {{agent.name}}";
            default -> "Hello {{requester.name}},\n\nRegarding ticket {{ticket.reference}}, thank you for reaching out.\n\nBest regards,\n{{agent.name}}";
        };
    }
}

