package com.hyrrapp.modules.support.knowledge.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeContextMappingEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeContextMappingRepository;
import com.hyrrapp.modules.support.knowledge.service.ContextualKnowledgeDiscoveryService;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeBaseService;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContextualKnowledgeDiscoveryServiceImpl implements ContextualKnowledgeDiscoveryService {

    private final SupportKnowledgeContextMappingRepository mappingRepository;
    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeBaseService knowledgeBaseService;
    private final KnowledgeGovernanceService governanceService;

    public static final Set<String> SUPPORTED_CONTEXTS = Set.of(
            "USER_PROFILE",
            "COMPANY_SETTINGS",
            "TEAM_MANAGEMENT",
            "JOB_MANAGEMENT",
            "CANDIDATE_REVIEW",
            "INTERVIEW_WORKSPACE",
            "SUPPORT_TICKET",
            "BILLING_WORKSPACE",
            "KNOWLEDGE_MANAGEMENT"
    );

    private static final List<String> FEATURED_TOPICS = List.of(
            "Account Credentials & Access",
            "Billing, Invoices & Subscriptions",
            "Candidate Review & Verification",
            "Support Ticket Operations SOP",
            "Security & Compliance Protocols"
    );

    // =========================================================================
    // 1. CENTRALIZED HELP CENTER LANDING
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public HelpCenterLandingDto getHelpCenterLanding(UserPrincipal user) {
        String primaryRole = resolvePrimaryRole(user);
        String roleFamily = resolveRoleFamily(primaryRole);
        Set<String> allowedVisibilities = determineAllowedVisibilities(primaryRole);

        List<KnowledgeCategoryDto> categories = governanceService.listCategoriesTree(true);

        // Fetch top recommended articles for this role's visibility
        Pageable recPageable = PageRequest.of(0, 6);
        Page<SupportKnowledgeArticleEntity> recPage = articleRepository.searchPublishedForReader(null, allowedVisibilities, recPageable);
        List<KnowledgeArticleDto> recommendedArticles = recPage.getContent().stream()
                .map(this::mapArticleToDto)
                .collect(Collectors.toList());

        // Count total accessible articles
        Page<SupportKnowledgeArticleEntity> countPage = articleRepository.searchPublishedForReader(null, allowedVisibilities, PageRequest.of(0, 1));
        long totalAccessible = countPage.getTotalElements();

        return HelpCenterLandingDto.builder()
                .userRole(primaryRole)
                .roleFamily(roleFamily)
                .categories(categories)
                .recommendedArticles(recommendedArticles)
                .featuredTopics(FEATURED_TOPICS)
                .supportedContexts(new ArrayList<>(SUPPORTED_CONTEXTS))
                .totalAccessibleArticles(totalAccessible)
                .build();
    }

    // =========================================================================
    // 2. CONTEXTUAL KNOWLEDGE DISCOVERY
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public ContextualDiscoveryResponseDto discoverContextualArticles(
            String contextId, String topic, String categoryId, Integer limit, UserPrincipal user) {

        if (contextId == null || !SUPPORTED_CONTEXTS.contains(contextId.trim().toUpperCase())) {
            throw new BadRequestException("Unsupported application context: '" + contextId + "'. Supported contexts: " + SUPPORTED_CONTEXTS);
        }

        String validContext = contextId.trim().toUpperCase();
        String primaryRole = resolvePrimaryRole(user);
        Set<String> userRoles = resolveAllUserRoles(user);
        Set<String> allowedVisibilities = determineAllowedVisibilities(primaryRole);
        int maxResults = (limit != null && limit > 0) ? Math.min(limit, 20) : 5;

        // Query active context mappings
        List<SupportKnowledgeContextMappingEntity> mappings = mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc(validContext);

        Map<String, ContextualArticleMatchDto> matchesByArticleId = new HashMap<>();

        for (SupportKnowledgeContextMappingEntity mapping : mappings) {
            // Check target role filter if specified on mapping
            if (mapping.getTargetRole() != null && !mapping.getTargetRole().isBlank()) {
                String reqRole = mapping.getTargetRole().trim();
                boolean roleMatched = userRoles.contains(reqRole) || userRoles.contains("ROLE_" + reqRole) ||
                        userRoles.contains("ROLE_SUPER_ADMIN") || userRoles.contains("ROLE_ADMIN");
                if (!roleMatched) {
                    continue;
                }
            }

            Optional<SupportKnowledgeArticleEntity> articleOpt = articleRepository.findByArticleId(mapping.getArticleId());
            if (articleOpt.isEmpty()) {
                continue;
            }

            SupportKnowledgeArticleEntity article = articleOpt.get();

            // Strict authorization check: Only PUBLISHED and within allowed visibilities
            if (!"PUBLISHED".equalsIgnoreCase(article.getLifecycleState())) {
                continue;
            }
            if (!allowedVisibilities.contains(article.getVisibilityScope())) {
                continue;
            }

            // Optional category filter
            if (categoryId != null && !categoryId.isBlank()) {
                if (!categoryId.equalsIgnoreCase(article.getPrimaryCategory())) {
                    continue;
                }
            }

            // Compute relevance score
            int score = mapping.getPriorityWeight(); // 1-100 base priority

            // Role match bonus
            if (mapping.getTargetRole() != null && (userRoles.contains(mapping.getTargetRole()) || userRoles.contains("ROLE_" + mapping.getTargetRole()))) {
                score += 20;
            }

            // Topic match in title or summary
            if (topic != null && !topic.isBlank()) {
                String cleanTopic = topic.trim().toLowerCase();
                if (article.getTitle().toLowerCase().contains(cleanTopic)) {
                    score += 15;
                } else if (article.getSummary() != null && article.getSummary().toLowerCase().contains(cleanTopic)) {
                    score += 10;
                }
            }

            // Category match bonus
            if (categoryId != null && categoryId.equalsIgnoreCase(article.getPrimaryCategory())) {
                score += 10;
            }

            score = Math.min(100, Math.max(1, score));

            KnowledgeArticleDto articleDto = mapArticleToDto(article);
            ContextualArticleMatchDto match = ContextualArticleMatchDto.builder()
                    .article(articleDto)
                    .relevanceScore(score)
                    .matchReason("EXACT_CONTEXT_MAPPING")
                    .mappingId(mapping.getMappingId())
                    .build();

            // Deduplicate: retain match with highest relevance score
            if (!matchesByArticleId.containsKey(article.getArticleId()) ||
                    matchesByArticleId.get(article.getArticleId()).getRelevanceScore() < score) {
                matchesByArticleId.put(article.getArticleId(), match);
            }
        }

        // If direct matches found, sort and return
        if (!matchesByArticleId.isEmpty()) {
            List<ContextualArticleMatchDto> sorted = matchesByArticleId.values().stream()
                    .sorted(Comparator.comparingInt(ContextualArticleMatchDto::getRelevanceScore).reversed())
                    .limit(maxResults)
                    .collect(Collectors.toList());

            return ContextualDiscoveryResponseDto.builder()
                    .contextId(validContext)
                    .userRole(primaryRole)
                    .matchedArticles(sorted)
                    .isFallback(false)
                    .fallbackReason(null)
                    .totalMatches(sorted.size())
                    .build();
        }

        // ---------------------------------------------------------------------
        // FALLBACK DISCOVERY: When no direct context mapping exists or matches
        // ---------------------------------------------------------------------
        log.info("No direct context mappings found for context {} and role {}. Triggering fallback discovery.", validContext, primaryRole);
        Pageable fallbackPageable = PageRequest.of(0, maxResults);
        Page<SupportKnowledgeArticleEntity> fallbackPage = articleRepository.searchPublishedForReaderWithCategory(
                (topic != null && !topic.isBlank()) ? topic.trim() : null,
                categoryId,
                allowedVisibilities,
                fallbackPageable
        );

        List<ContextualArticleMatchDto> fallbackMatches = new ArrayList<>();
        int fallbackScore = 60;
        for (SupportKnowledgeArticleEntity fbArt : fallbackPage.getContent()) {
            fallbackMatches.add(ContextualArticleMatchDto.builder()
                    .article(mapArticleToDto(fbArt))
                    .relevanceScore(Math.max(10, fallbackScore))
                    .matchReason("FALLBACK_DISCOVERY")
                    .mappingId(null)
                    .build());
            fallbackScore -= 5;
        }

        return ContextualDiscoveryResponseDto.builder()
                .contextId(validContext)
                .userRole(primaryRole)
                .matchedArticles(fallbackMatches)
                .isFallback(true)
                .fallbackReason("No direct context mappings found; falling back to authorized role/category guidance")
                .totalMatches(fallbackMatches.size())
                .build();
    }

    // =========================================================================
    // 3. ROLE-SPECIFIC KNOWLEDGE DISCOVERY
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeArticleDto> getRoleRelevantArticles(String requestedRole, Pageable pageable, UserPrincipal user) {
        String effectiveRole = resolvePrimaryRole(user);

        // Security check: If caller requests a specific role, ensure user actually holds it or is admin
        if (requestedRole != null && !requestedRole.isBlank()) {
            String sanitizedReq = requestedRole.trim().toUpperCase();
            if (!sanitizedReq.startsWith("ROLE_")) {
                sanitizedReq = "ROLE_" + sanitizedReq;
            }
            Set<String> userRoles = resolveAllUserRoles(user);
            if (userRoles.contains(sanitizedReq) || userRoles.contains("ROLE_SUPER_ADMIN") || userRoles.contains("ROLE_ADMIN")) {
                effectiveRole = sanitizedReq;
            } else {
                log.warn("User {} attempted to request articles for unauthorized role {}. Overriding with effective role {}.",
                        user != null ? user.getUsername() : "anonymous", sanitizedReq, effectiveRole);
            }
        }

        Set<String> allowedVisibilities = determineAllowedVisibilities(effectiveRole);
        Page<SupportKnowledgeArticleEntity> page = articleRepository.searchPublishedForReader(null, allowedVisibilities, pageable);

        List<KnowledgeArticleDto> dtos = page.getContent().stream()
                .map(this::mapArticleToDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 4. SAFE SEARCH INTEGRATION
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeArticleDto> searchHelpArticles(String query, String categoryId, Pageable pageable, UserPrincipal user) {
        String primaryRole = resolvePrimaryRole(user);
        Set<String> allowedVisibilities = determineAllowedVisibilities(primaryRole);

        Page<SupportKnowledgeArticleEntity> page = articleRepository.searchPublishedForReaderWithCategory(
                (query != null && !query.isBlank()) ? query.trim() : null,
                categoryId,
                allowedVisibilities,
                pageable
        );

        List<KnowledgeArticleDto> dtos = page.getContent().stream()
                .map(this::mapArticleToDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    // =========================================================================
    // 5. CONTEXT ALLOWLIST
    // =========================================================================

    @Override
    public Set<String> getSupportedContexts() {
        return Collections.unmodifiableSet(SUPPORTED_CONTEXTS);
    }

    // =========================================================================
    // 6. CONTEXT MAPPING ADMIN GOVERNANCE
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ContextMappingDto> listContextMappings(String contextId, Boolean activeOnly) {
        List<SupportKnowledgeContextMappingEntity> entities;

        if (contextId != null && !contextId.isBlank()) {
            String ctx = contextId.trim().toUpperCase();
            if (Boolean.TRUE.equals(activeOnly)) {
                entities = mappingRepository.findByContextIdAndActiveTrueOrderByPriorityWeightDesc(ctx);
            } else {
                entities = mappingRepository.findByContextIdOrderByPriorityWeightDesc(ctx);
            }
        } else {
            if (Boolean.TRUE.equals(activeOnly)) {
                entities = mappingRepository.findByActiveTrueOrderByPriorityWeightDesc();
            } else {
                entities = mappingRepository.findAllByOrderByContextIdAscPriorityWeightDesc();
            }
        }

        return entities.stream().map(this::mapMappingToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ContextMappingDto> getContextMappingById(String mappingId) {
        return mappingRepository.findByMappingId(mappingId).map(this::mapMappingToDto);
    }

    @Override
    @Transactional
    public ContextMappingDto createContextMapping(CreateContextMappingRequest request, String actorName) {
        String contextId = request.getContextId().trim().toUpperCase();
        if (!SUPPORTED_CONTEXTS.contains(contextId)) {
            throw new BadRequestException("Cannot create mapping: context '" + contextId + "' is not supported. Supported contexts: " + SUPPORTED_CONTEXTS);
        }

        String articleId = request.getArticleId().trim();
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        String mappingId = request.getMappingId();
        if (mappingId == null || mappingId.isBlank()) {
            mappingId = "MAP-CTX-" + contextId.substring(0, Math.min(contextId.length(), 4)) + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        } else {
            mappingId = mappingId.trim();
            if (mappingRepository.existsByMappingId(mappingId)) {
                throw new BadRequestException("Context mapping with ID '" + mappingId + "' already exists");
            }
        }

        SupportKnowledgeContextMappingEntity entity = SupportKnowledgeContextMappingEntity.builder()
                .mappingId(mappingId)
                .contextId(contextId)
                .articleId(article.getArticleId())
                .targetRole(request.getTargetRole() != null && !request.getTargetRole().isBlank() ? request.getTargetRole().trim().toUpperCase() : null)
                .priorityWeight(request.getPriorityWeight() > 0 ? request.getPriorityWeight() : 50)
                .active(true)
                .description(request.getDescription())
                .createdBy(actorName != null ? actorName : "SYSTEM")
                .updatedBy(actorName != null ? actorName : "SYSTEM")
                .build();

        SupportKnowledgeContextMappingEntity saved = mappingRepository.save(entity);
        log.info("Created contextual knowledge mapping {} (context: {}, article: {}) by {}", saved.getMappingId(), saved.getContextId(), saved.getArticleId(), actorName);
        return mapMappingToDto(saved);
    }

    @Override
    @Transactional
    public ContextMappingDto updateContextMapping(String mappingId, UpdateContextMappingRequest request, String actorName) {
        SupportKnowledgeContextMappingEntity entity = mappingRepository.findByMappingId(mappingId)
                .orElseThrow(() -> new ResourceNotFoundException("ContextMapping", "mappingId", mappingId));

        if (request.getTargetRole() != null) {
            entity.setTargetRole(!request.getTargetRole().isBlank() ? request.getTargetRole().trim().toUpperCase() : null);
        }
        if (request.getPriorityWeight() != null) {
            entity.setPriorityWeight(request.getPriorityWeight());
        }
        if (request.getActive() != null) {
            entity.setActive(request.getActive());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }

        entity.setUpdatedBy(actorName != null ? actorName : "SYSTEM");
        SupportKnowledgeContextMappingEntity saved = mappingRepository.save(entity);
        log.info("Updated contextual knowledge mapping {} by {}", saved.getMappingId(), actorName);
        return mapMappingToDto(saved);
    }

    @Override
    @Transactional
    public ContextMappingDto updateContextMappingStatus(String mappingId, boolean active, String actorName) {
        SupportKnowledgeContextMappingEntity entity = mappingRepository.findByMappingId(mappingId)
                .orElseThrow(() -> new ResourceNotFoundException("ContextMapping", "mappingId", mappingId));

        entity.setActive(active);
        entity.setUpdatedBy(actorName != null ? actorName : "SYSTEM");
        SupportKnowledgeContextMappingEntity saved = mappingRepository.save(entity);
        log.info("Updated status of context mapping {} to active={} by {}", mappingId, active, actorName);
        return mapMappingToDto(saved);
    }

    @Override
    @Transactional
    public void deleteContextMapping(String mappingId, String actorName) {
        SupportKnowledgeContextMappingEntity entity = mappingRepository.findByMappingId(mappingId)
                .orElseThrow(() -> new ResourceNotFoundException("ContextMapping", "mappingId", mappingId));

        mappingRepository.delete(entity);
        log.info("Deleted context mapping {} by {}", mappingId, actorName);
    }

    // =========================================================================
    // HELPER & SECURITY METHODS
    // =========================================================================

    private String resolvePrimaryRole(UserPrincipal user) {
        if (user == null || user.getAuthorities() == null || user.getAuthorities().isEmpty()) {
            return "ROLE_ANONYMOUS";
        }
        return user.getAuthorities().stream()
                .map(Object::toString)
                .filter(r -> r.startsWith("ROLE_"))
                .findFirst()
                .orElse("ROLE_USER");
    }

    private Set<String> resolveAllUserRoles(UserPrincipal user) {
        if (user == null || user.getAuthorities() == null) {
            return Set.of("ROLE_ANONYMOUS");
        }
        return user.getAuthorities().stream()
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    private String resolveRoleFamily(String role) {
        if (role == null) return "GENERAL_USER";
        String r = role.replace("ROLE_", "").toUpperCase();

        if (r.contains("ADMIN") || r.equals("MODERATOR")) {
            if (r.startsWith("SUPPORT_")) return "SUPPORT_OPERATIONS";
            if (r.startsWith("COMPANY_")) return "COMPANY_ADMINISTRATION";
            return "PLATFORM_ADMINISTRATION";
        }
        if (r.startsWith("SUPPORT_") || r.contains("SPECIALIST") || r.contains("ESCALATION") || r.contains("CUSTOMER_SUCCESS")) {
            return "SUPPORT_OPERATIONS";
        }
        if (r.equals("RECRUITER") || r.equals("HIRING_MANAGER") || r.equals("INTERVIEWER")) {
            return "RECRUITMENT_OPERATIONS";
        }
        if (r.startsWith("COMPANY_")) {
            return "COMPANY_ADMINISTRATION";
        }
        return "GENERAL_USER";
    }

    private Set<String> determineAllowedVisibilities(String role) {
        if (role == null || role.isBlank() || "ROLE_ANONYMOUS".equalsIgnoreCase(role)) {
            return Set.of("PUBLIC");
        }
        String cleanRole = role.replace("ROLE_", "").toUpperCase();

        if (cleanRole.equals("SUPER_ADMIN") || cleanRole.equals("ADMIN")
                || cleanRole.equals("SUPPORT_ADMIN") || cleanRole.equals("SUPPORT_MANAGER")
                || cleanRole.equals("SUPPORT_AUDITOR") || cleanRole.equals("SUPPORT_QUALITY_AUDITOR")
                || cleanRole.equals("KNOWLEDGE_BASE_MANAGER")) {
            return Set.of("PUBLIC", "AUTHENTICATED_CUSTOMERS", "INTERNAL_SUPPORT", "RESTRICTED_SPECIALISTS");
        }

        if (cleanRole.equals("SUPPORT_AGENT") || cleanRole.equals("SUPPORT_SPECIALIST")
                || cleanRole.equals("SUPPORT_LEAD") || cleanRole.equals("SUPPORT_TEAM_LEAD")) {
            return Set.of("PUBLIC", "AUTHENTICATED_CUSTOMERS", "INTERNAL_SUPPORT");
        }

        // All customer/workspace roles (USER, CANDIDATE, RECRUITER, HIRING_MANAGER, INTERVIEWER, COMPANY_OWNER, COMPANY_ADMIN)
        return Set.of("PUBLIC", "AUTHENTICATED_CUSTOMERS");
    }

    private KnowledgeArticleDto mapArticleToDto(SupportKnowledgeArticleEntity entity) {
        List<String> tags = (entity.getTagsCsv() != null && !entity.getTagsCsv().isBlank())
                ? Arrays.stream(entity.getTagsCsv().split(",")).map(String::trim).collect(Collectors.toList())
                : Collections.emptyList();

        return KnowledgeArticleDto.builder()
                .articleId(entity.getArticleId())
                .slug(entity.getSlug())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .content(entity.getContent())
                .articleType(entity.getArticleType())
                .lifecycleState(entity.getLifecycleState())
                .visibilityScope(entity.getVisibilityScope())
                .scopeType(entity.getScopeType())
                .scopeId(entity.getScopeId())
                .primaryCategory(entity.getPrimaryCategory())
                .tags(tags)
                .languageCode(entity.getLanguageCode())
                .estimatedReadTimeMinutes(entity.getEstimatedReadTimeMinutes())
                .viewCount(entity.getViewCount())
                .authorId(entity.getAuthorId())
                .publishedBy(entity.getPublishedBy())
                .publishedAt(entity.getPublishedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }

    private ContextMappingDto mapMappingToDto(SupportKnowledgeContextMappingEntity entity) {
        String title = "Article " + entity.getArticleId();
        String slug = "";
        String type = "GENERAL_GUIDE";

        Optional<SupportKnowledgeArticleEntity> artOpt = articleRepository.findByArticleId(entity.getArticleId());
        if (artOpt.isPresent()) {
            title = artOpt.get().getTitle();
            slug = artOpt.get().getSlug();
            type = artOpt.get().getArticleType();
        }

        return ContextMappingDto.builder()
                .mappingId(entity.getMappingId())
                .contextId(entity.getContextId())
                .articleId(entity.getArticleId())
                .articleTitle(title)
                .articleSlug(slug)
                .articleType(type)
                .targetRole(entity.getTargetRole())
                .priorityWeight(entity.getPriorityWeight())
                .active(entity.isActive())
                .description(entity.getDescription())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

