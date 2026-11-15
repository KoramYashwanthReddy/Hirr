package com.hyrrapp.modules.support.knowledge.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.admin.dto.ConfigScopeType;
import com.hyrrapp.modules.support.admin.dto.SupportAdminAuditLogDto;
import com.hyrrapp.modules.support.admin.dto.SupportConfigurationDomain;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeBaseService;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeContentSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {

    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeContentSanitizer contentSanitizer;

    private static final Set<String> KNOWN_VISIBILITY_SCOPES = Set.of(
            "PUBLIC", "AUTHENTICATED_CUSTOMERS", "INTERNAL_SUPPORT", "RESTRICTED_SPECIALISTS"
    );

    private static final Set<String> KNOWN_ARTICLE_TYPES = Set.of(
            "GENERAL_GUIDE", "FAQ", "TROUBLESHOOTING_GUIDE", "PROCEDURE_HOWTO", "POLICY_INFORMATION"
    );

    @Override
    @Transactional(readOnly = true)
    public KnowledgeBaseOverviewDto getOverview(String companyScope) {
        List<SupportKnowledgeArticleEntity> all = articleRepository.findAll();

        long total = all.size();
        long drafts = all.stream().filter(a -> "DRAFT".equalsIgnoreCase(a.getLifecycleState())).count();
        long published = all.stream().filter(a -> "PUBLISHED".equalsIgnoreCase(a.getLifecycleState())).count();
        long unpublished = all.stream().filter(a -> "UNPUBLISHED".equalsIgnoreCase(a.getLifecycleState())).count();
        long archived = all.stream().filter(a -> "ARCHIVED".equalsIgnoreCase(a.getLifecycleState())).count();
        long totalViews = all.stream().mapToLong(SupportKnowledgeArticleEntity::getViewCount).sum();

        Map<String, Long> byType = all.stream()
                .collect(Collectors.groupingBy(SupportKnowledgeArticleEntity::getArticleType, Collectors.counting()));

        Map<String, Long> byVis = all.stream()
                .collect(Collectors.groupingBy(SupportKnowledgeArticleEntity::getVisibilityScope, Collectors.counting()));

        return KnowledgeBaseOverviewDto.builder()
                .totalArticles(total)
                .draftArticles(drafts)
                .publishedArticles(published)
                .unpublishedArticles(unpublished)
                .archivedArticles(archived)
                .totalViews(totalViews)
                .articlesByType(byType)
                .articlesByVisibility(byVis)
                .build();
    }

    @Override
    @Transactional
    public Page<KnowledgeArticleDto> searchPublishedArticles(String query, String userRole, Pageable pageable) {
        Set<String> allowedVisibilities = determineAllowedVisibilities(userRole);
        Page<SupportKnowledgeArticleEntity> page = articleRepository.searchPublishedForReader(
                (query != null && !query.isBlank()) ? query.trim() : null,
                allowedVisibilities,
                pageable
        );

        List<KnowledgeArticleDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional
    public Optional<KnowledgeArticleDto> getPublishedArticleBySlug(String slug, String userRole) {
        return articleRepository.findBySlug(slug)
                .filter(a -> "PUBLISHED".equalsIgnoreCase(a.getLifecycleState()))
                .filter(a -> isVisibilityPermitted(a.getVisibilityScope(), userRole))
                .map(a -> {
                    a.setViewCount(a.getViewCount() + 1);
                    articleRepository.save(a);
                    return mapToDto(a);
                });
    }

    @Override
    @Transactional
    public Optional<KnowledgeArticleDto> getPublishedArticleById(String articleId, String userRole) {
        return articleRepository.findByArticleId(articleId)
                .filter(a -> "PUBLISHED".equalsIgnoreCase(a.getLifecycleState()))
                .filter(a -> isVisibilityPermitted(a.getVisibilityScope(), userRole))
                .map(a -> {
                    a.setViewCount(a.getViewCount() + 1);
                    articleRepository.save(a);
                    return mapToDto(a);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Page<KnowledgeArticleDto> listManagementArticles(String query, String lifecycleState, String visibilityScope, String articleType, Pageable pageable) {
        Page<SupportKnowledgeArticleEntity> page = articleRepository.searchArticles(
                (query != null && !query.isBlank()) ? query.trim() : null,
                (lifecycleState != null && !lifecycleState.isBlank()) ? lifecycleState.trim() : null,
                (visibilityScope != null && !visibilityScope.isBlank()) ? visibilityScope.trim() : null,
                (articleType != null && !articleType.isBlank()) ? articleType.trim() : null,
                pageable
        );

        List<KnowledgeArticleDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<KnowledgeArticleDto> getManagementArticleById(String articleId) {
        return articleRepository.findByArticleId(articleId).map(this::mapToDto);
    }

    @Override
    @Transactional
    public KnowledgeArticleDto createArticle(CreateKnowledgeArticleRequest request, String actorId, String actorName, String userRole) {
        validateArticleInput(request.getTitle(), request.getSummary(), request.getContent(), request.getArticleType(), request.getVisibilityScope());

        String articleId = (request.getArticleId() != null && !request.getArticleId().isBlank())
                ? request.getArticleId().trim()
                : generateArticleId(request.getTitle());

        if (articleRepository.existsByArticleId(articleId)) {
            throw new BadRequestException("Knowledge article with ID '" + articleId + "' already exists");
        }

        String baseSlug = generateSlug(request.getTitle());
        String slug = ensureUniqueSlug(baseSlug);

        String sanitizedContent = contentSanitizer.sanitizeHtml(request.getContent());
        int readTime = contentSanitizer.calculateEstimatedReadTime(sanitizedContent);

        String tagsCsv = (request.getTags() != null) ? String.join(",", request.getTags()) : null;

        boolean publishNow = request.isPublishImmediately();
        String lifecycle = publishNow ? "PUBLISHED" : "DRAFT";
        LocalDateTime now = LocalDateTime.now();

        SupportKnowledgeArticleEntity entity = SupportKnowledgeArticleEntity.builder()
                .articleId(articleId)
                .slug(slug)
                .title(request.getTitle().trim())
                .summary(request.getSummary().trim())
                .content(sanitizedContent)
                .articleType(request.getArticleType().trim().toUpperCase())
                .lifecycleState(lifecycle)
                .visibilityScope(request.getVisibilityScope().trim().toUpperCase())
                .scopeType(request.getScopeType() != null ? request.getScopeType().toUpperCase() : "GLOBAL")
                .scopeId(request.getScopeId())
                .primaryCategory(request.getPrimaryCategory() != null ? request.getPrimaryCategory().trim() : "GENERAL")
                .tagsCsv(tagsCsv)
                .languageCode(request.getLanguageCode() != null ? request.getLanguageCode().trim() : "en")
                .estimatedReadTimeMinutes(readTime)
                .viewCount(0)
                .authorId(actorId != null ? actorId : "SYSTEM")
                .authorName(actorName != null ? actorName : "Support Team")
                .lastModifiedBy(actorName != null ? actorName : "SYSTEM")
                .publishedBy(publishNow ? actorName : null)
                .publishedAt(publishNow ? now : null)
                .archivedAt(null)
                .build();

        SupportKnowledgeArticleEntity saved = articleRepository.save(entity);
        log.info("Created knowledge article {} (slug: {}) with state {} by {}", saved.getArticleId(), saved.getSlug(), saved.getLifecycleState(), actorName);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public KnowledgeArticleDto updateArticle(String articleId, UpdateKnowledgeArticleRequest request, String actorName) {
        SupportKnowledgeArticleEntity entity = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        if ("ARCHIVED".equalsIgnoreCase(entity.getLifecycleState())) {
            throw new BadRequestException("Archived knowledge article '" + articleId + "' cannot be edited directly");
        }

        // Optimistic locking concurrency check
        if (request.getExpectedVersion() != null && !Objects.equals(entity.getVersion(), request.getExpectedVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Knowledge article has been modified by another user. Current version is " +
                    entity.getVersion() + ", but your request expected version " + request.getExpectedVersion());
        }

        validateArticleInput(request.getTitle(), request.getSummary(), request.getContent(), request.getArticleType(), request.getVisibilityScope());

        String sanitizedContent = contentSanitizer.sanitizeHtml(request.getContent());
        int readTime = contentSanitizer.calculateEstimatedReadTime(sanitizedContent);

        entity.setTitle(request.getTitle().trim());
        entity.setSummary(request.getSummary().trim());
        entity.setContent(sanitizedContent);
        if (request.getArticleType() != null) entity.setArticleType(request.getArticleType().trim().toUpperCase());
        if (request.getVisibilityScope() != null) entity.setVisibilityScope(request.getVisibilityScope().trim().toUpperCase());
        if (request.getPrimaryCategory() != null) entity.setPrimaryCategory(request.getPrimaryCategory().trim());
        if (request.getLanguageCode() != null) entity.setLanguageCode(request.getLanguageCode().trim());
        if (request.getTags() != null) entity.setTagsCsv(String.join(",", request.getTags()));

        entity.setEstimatedReadTimeMinutes(readTime);
        entity.setLastModifiedBy(actorName != null ? actorName : "SYSTEM");

        SupportKnowledgeArticleEntity saved = articleRepository.save(entity);
        log.info("Updated knowledge article {} by {}", articleId, actorName);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeArticleDto previewArticle(String articleId) {
        SupportKnowledgeArticleEntity entity = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        return mapToDto(entity);
    }

    @Override
    @Transactional
    public ArticleLifecycleOperationResultDto publishArticle(String articleId, String actorName) {
        SupportKnowledgeArticleEntity entity = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        if ("ARCHIVED".equalsIgnoreCase(entity.getLifecycleState())) {
            throw new BadRequestException("Cannot directly publish archived article '" + articleId + "'. Unarchive or restore it first.");
        }

        String prevState = entity.getLifecycleState();
        entity.setLifecycleState("PUBLISHED");
        entity.setPublishedBy(actorName != null ? actorName : "SYSTEM");
        entity.setPublishedAt(LocalDateTime.now());
        entity.setLastModifiedBy(actorName != null ? actorName : "SYSTEM");

        articleRepository.save(entity);
        log.info("Published article {} by {}", articleId, actorName);

        return ArticleLifecycleOperationResultDto.builder()
                .articleId(articleId)
                .slug(entity.getSlug())
                .previousState(prevState)
                .currentState("PUBLISHED")
                .actor(actorName)
                .timestamp(LocalDateTime.now())
                .message("Article '" + entity.getTitle() + "' successfully published.")
                .build();
    }

    @Override
    @Transactional
    public ArticleLifecycleOperationResultDto unpublishArticle(String articleId, String actorName) {
        SupportKnowledgeArticleEntity entity = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        if (!"PUBLISHED".equalsIgnoreCase(entity.getLifecycleState())) {
            throw new BadRequestException("Only published articles can be unpublished. Current state is " + entity.getLifecycleState());
        }

        String prevState = entity.getLifecycleState();
        entity.setLifecycleState("UNPUBLISHED");
        entity.setLastModifiedBy(actorName != null ? actorName : "SYSTEM");

        articleRepository.save(entity);
        log.info("Unpublished article {} by {}", articleId, actorName);

        return ArticleLifecycleOperationResultDto.builder()
                .articleId(articleId)
                .slug(entity.getSlug())
                .previousState(prevState)
                .currentState("UNPUBLISHED")
                .actor(actorName)
                .timestamp(LocalDateTime.now())
                .message("Article '" + entity.getTitle() + "' unpublished and removed from public access.")
                .build();
    }

    @Override
    @Transactional
    public ArticleLifecycleOperationResultDto archiveArticle(String articleId, String actorName) {
        SupportKnowledgeArticleEntity entity = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        String prevState = entity.getLifecycleState();
        entity.setLifecycleState("ARCHIVED");
        entity.setArchivedAt(LocalDateTime.now());
        entity.setLastModifiedBy(actorName != null ? actorName : "SYSTEM");

        articleRepository.save(entity);
        log.info("Archived article {} by {}", articleId, actorName);

        return ArticleLifecycleOperationResultDto.builder()
                .articleId(articleId)
                .slug(entity.getSlug())
                .previousState(prevState)
                .currentState("ARCHIVED")
                .actor(actorName)
                .timestamp(LocalDateTime.now())
                .message("Article '" + entity.getTitle() + "' moved to archived status.")
                .build();
    }

    private void validateArticleInput(String title, String summary, String content, String type, String visibility) {
        if (title == null || title.isBlank()) throw new BadRequestException("Article title cannot be blank");
        if (summary == null || summary.isBlank()) throw new BadRequestException("Article summary cannot be blank");
        if (content == null || content.isBlank()) throw new BadRequestException("Article content cannot be blank");
        if (type != null && !KNOWN_ARTICLE_TYPES.contains(type.toUpperCase())) {
            throw new BadRequestException("Unknown article type '" + type + "'. Permitted types: " + KNOWN_ARTICLE_TYPES);
        }
        if (visibility != null && !KNOWN_VISIBILITY_SCOPES.contains(visibility.toUpperCase())) {
            throw new BadRequestException("Unknown visibility scope '" + visibility + "'. Permitted scopes: " + KNOWN_VISIBILITY_SCOPES);
        }
    }

    private String generateArticleId(String title) {
        String clean = title.replaceAll("[^a-zA-Z0-9]", "").toUpperCase();
        String prefix = clean.length() >= 4 ? clean.substring(0, 4) : "GEN";
        return "ART-" + prefix + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    private String generateSlug(String title) {
        String normalized = Normalizer.normalize(title, Normalizer.Form.NFD);
        String slug = normalized.replaceAll("[\\p{InCombiningDiacriticalMarks}]", "")
                .toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        return slug.isBlank() ? "article-" + UUID.randomUUID().toString().substring(0, 8) : slug;
    }

    private String ensureUniqueSlug(String baseSlug) {
        String slug = baseSlug;
        int counter = 1;
        while (articleRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + counter++;
        }
        return slug;
    }

    private Set<String> determineAllowedVisibilities(String role) {
        if (role == null || role.isBlank() || "ROLE_ANONYMOUS".equalsIgnoreCase(role)) {
            return Set.of("PUBLIC");
        }
        String r = role.trim().toUpperCase();
        if ("ROLE_SUPER_ADMIN".equals(r) || "ROLE_ADMIN".equals(r) ||
                "ROLE_SUPPORT_ADMIN".equals(r) || "ROLE_SUPPORT_MANAGER".equals(r) ||
                "ROLE_SUPPORT_SPECIALIST".equals(r) || "ROLE_SUPPORT_AUDITOR".equals(r) ||
                "ROLE_SUPPORT_QUALITY_AUDITOR".equals(r) || "ROLE_KNOWLEDGE_BASE_MANAGER".equals(r)) {
            return KNOWN_VISIBILITY_SCOPES;
        }
        if ("ROLE_SUPPORT_AGENT".equals(r) || "ROLE_SUPPORT_LEAD".equals(r) ||
                "ROLE_SUPPORT_TEAM_LEAD".equals(r) || "ROLE_CUSTOMER_SUCCESS_MANAGER".equals(r)) {
            return Set.of("PUBLIC", "AUTHENTICATED_CUSTOMERS", "INTERNAL_SUPPORT");
        }
        // All customer/workspace roles (CANDIDATE, RECRUITER, HIRING_MANAGER, INTERVIEWER, COMPANY_ADMIN, COMPANY_OWNER, USER)
        return Set.of("PUBLIC", "AUTHENTICATED_CUSTOMERS");
    }

    private boolean isVisibilityPermitted(String articleVisibility, String role) {
        Set<String> allowed = determineAllowedVisibilities(role);
        return allowed.contains(articleVisibility);
    }

    private KnowledgeArticleDto mapToDto(SupportKnowledgeArticleEntity entity) {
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
                .authorName(entity.getAuthorName())
                .lastModifiedBy(entity.getLastModifiedBy())
                .publishedBy(entity.getPublishedBy())
                .publishedAt(entity.getPublishedAt())
                .archivedAt(entity.getArchivedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }
}

