package com.hyrrapp.modules.support.knowledge.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.knowledge.dto.*;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeApprovalRequestEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleRevisionEntity;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeCategoryEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeApprovalRequestRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRevisionRepository;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeCategoryRepository;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeBaseService;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeGovernanceServiceImpl implements KnowledgeGovernanceService {

    private final SupportKnowledgeCategoryRepository categoryRepository;
    private final SupportKnowledgeArticleRevisionRepository revisionRepository;
    private final SupportKnowledgeApprovalRequestRepository approvalRequestRepository;
    private final SupportKnowledgeArticleRepository articleRepository;
    private final KnowledgeBaseService knowledgeBaseService;

    // =========================================================================
    // 1. KNOWLEDGE CATEGORY MANAGEMENT
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeCategoryDto> listCategoriesTree(boolean activeOnly) {
        List<SupportKnowledgeCategoryEntity> entities = activeOnly
                ? categoryRepository.findByStatus("ACTIVE")
                : categoryRepository.findAllByOrderByDisplayOrderAsc();

        Map<String, List<SupportKnowledgeCategoryEntity>> byParent = entities.stream()
                .collect(Collectors.groupingBy(e -> e.getParentCategoryId() != null ? e.getParentCategoryId() : "ROOT"));

        return buildTree("ROOT", byParent);
    }

    private List<KnowledgeCategoryDto> buildTree(String parentId, Map<String, List<SupportKnowledgeCategoryEntity>> byParent) {
        List<SupportKnowledgeCategoryEntity> children = byParent.getOrDefault(parentId, Collections.emptyList());
        return children.stream()
                .sorted(Comparator.comparingInt(SupportKnowledgeCategoryEntity::getDisplayOrder))
                .map(e -> {
                    KnowledgeCategoryDto dto = mapCategoryToDto(e);
                    dto.setChildren(buildTree(e.getCategoryId(), byParent));
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeCategoryDto> listFlatCategories(boolean activeOnly) {
        List<SupportKnowledgeCategoryEntity> entities = activeOnly
                ? categoryRepository.findByStatus("ACTIVE")
                : categoryRepository.findAllByOrderByDisplayOrderAsc();

        return entities.stream().map(this::mapCategoryToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<KnowledgeCategoryDto> getCategoryById(String categoryId) {
        return categoryRepository.findByCategoryId(categoryId).map(this::mapCategoryToDto);
    }

    @Override
    @Transactional
    public KnowledgeCategoryDto createCategory(CreateKnowledgeCategoryRequest request, String actorName) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new BadRequestException("Category name cannot be blank");
        }

        String categoryId = (request.getCategoryId() != null && !request.getCategoryId().isBlank())
                ? request.getCategoryId().trim()
                : generateCategoryId(request.getName());

        if (categoryRepository.existsByCategoryId(categoryId)) {
            throw new BadRequestException("Knowledge category with ID '" + categoryId + "' already exists");
        }

        String baseSlug = generateSlug(request.getName());
        String slug = ensureUniqueCategorySlug(baseSlug);

        // Validate parent category exists and prevent self-parent
        if (request.getParentCategoryId() != null && !request.getParentCategoryId().isBlank()) {
            if (request.getParentCategoryId().equalsIgnoreCase(categoryId)) {
                throw new BadRequestException("Category cannot be its own parent");
            }
            if (!categoryRepository.existsByCategoryId(request.getParentCategoryId())) {
                throw new BadRequestException("Parent category with ID '" + request.getParentCategoryId() + "' not found");
            }
        }

        SupportKnowledgeCategoryEntity entity = SupportKnowledgeCategoryEntity.builder()
                .categoryId(categoryId)
                .slug(slug)
                .name(request.getName().trim())
                .description(request.getDescription())
                .parentCategoryId(request.getParentCategoryId())
                .status("ACTIVE")
                .displayOrder(request.getDisplayOrder())
                .scopeType(request.getScopeType() != null ? request.getScopeType().toUpperCase() : "GLOBAL")
                .scopeId(request.getScopeId())
                .createdBy(actorName != null ? actorName : "SYSTEM")
                .updatedBy(actorName != null ? actorName : "SYSTEM")
                .build();

        SupportKnowledgeCategoryEntity saved = categoryRepository.save(entity);
        log.info("Created knowledge category {} (slug: {}) by {}", saved.getCategoryId(), saved.getSlug(), actorName);
        return mapCategoryToDto(saved);
    }

    @Override
    @Transactional
    public KnowledgeCategoryDto updateCategory(String categoryId, UpdateKnowledgeCategoryRequest request, String actorName) {
        SupportKnowledgeCategoryEntity entity = categoryRepository.findByCategoryId(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeCategory", "categoryId", categoryId));

        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName().trim());
        }

        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }

        if (request.getDisplayOrder() != null) {
            entity.setDisplayOrder(request.getDisplayOrder());
        }

        if (request.getStatus() != null && ("ACTIVE".equalsIgnoreCase(request.getStatus()) || "INACTIVE".equalsIgnoreCase(request.getStatus()))) {
            entity.setStatus(request.getStatus().toUpperCase());
        }

        // Circular reference prevention
        if (request.getParentCategoryId() != null) {
            String newParent = request.getParentCategoryId().trim();
            if (newParent.equalsIgnoreCase(categoryId)) {
                throw new BadRequestException("Category cannot be its own parent");
            }
            if (!newParent.isBlank()) {
                if (!categoryRepository.existsByCategoryId(newParent)) {
                    throw new BadRequestException("Parent category with ID '" + newParent + "' does not exist");
                }
                // Check for cyclic ancestor loop
                String currentAncestor = newParent;
                while (currentAncestor != null) {
                    if (currentAncestor.equalsIgnoreCase(categoryId)) {
                        throw new BadRequestException("Circular reference detected: category '" + categoryId + "' is an ancestor of '" + newParent + "'");
                    }
                    Optional<SupportKnowledgeCategoryEntity> ancestor = categoryRepository.findByCategoryId(currentAncestor);
                    currentAncestor = ancestor.map(SupportKnowledgeCategoryEntity::getParentCategoryId).orElse(null);
                }
                entity.setParentCategoryId(newParent);
            } else {
                entity.setParentCategoryId(null);
            }
        }

        entity.setUpdatedBy(actorName != null ? actorName : "SYSTEM");
        SupportKnowledgeCategoryEntity saved = categoryRepository.save(entity);
        log.info("Updated knowledge category {} by {}", categoryId, actorName);
        return mapCategoryToDto(saved);
    }

    // =========================================================================
    // 2. ARTICLE VERSIONING & REVISION HISTORY
    // =========================================================================

    @Override
    @Transactional
    public ArticleRevisionDto recordRevision(String articleId, String changeSummary, String actorId, String actorName) {
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        int nextRevisionNumber = revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc(articleId)
                .map(r -> r.getRevisionNumber() + 1)
                .orElse(1);

        String revisionId = "REV-" + articleId.replace("ART-", "") + "-" + nextRevisionNumber;

        SupportKnowledgeArticleRevisionEntity rev = SupportKnowledgeArticleRevisionEntity.builder()
                .revisionId(revisionId)
                .articleId(articleId)
                .revisionNumber(nextRevisionNumber)
                .title(article.getTitle())
                .summary(article.getSummary())
                .content(article.getContent())
                .articleType(article.getArticleType())
                .visibilityScope(article.getVisibilityScope())
                .categoryId(article.getPrimaryCategory())
                .tagsCsv(article.getTagsCsv())
                .languageCode(article.getLanguageCode())
                .authorId(actorId != null ? actorId : "SYSTEM")
                .authorName(actorName != null ? actorName : "Support Author")
                .changeSummary(changeSummary != null ? changeSummary : "Saved draft update")
                .build();

        SupportKnowledgeArticleRevisionEntity saved = revisionRepository.save(rev);
        log.info("Recorded revision {} for article {} by {}", nextRevisionNumber, articleId, actorName);
        return mapRevisionToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ArticleRevisionDto> listArticleRevisions(String articleId, Pageable pageable) {
        Page<SupportKnowledgeArticleRevisionEntity> page = revisionRepository.findByArticleIdOrderByRevisionNumberDesc(articleId, pageable);
        List<ArticleRevisionDto> dtos = page.getContent().stream().map(this::mapRevisionToDto).collect(Collectors.toList());
        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ArticleRevisionDto> getArticleRevision(String articleId, int revisionNumber) {
        return revisionRepository.findByArticleIdAndRevisionNumber(articleId, revisionNumber)
                .map(this::mapRevisionToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ArticleRevisionComparisonDto compareRevisions(String articleId, int sourceRevNumber, int targetRevNumber) {
        SupportKnowledgeArticleRevisionEntity source = revisionRepository.findByArticleIdAndRevisionNumber(articleId, sourceRevNumber)
                .orElseThrow(() -> new ResourceNotFoundException("ArticleRevision", "revisionNumber", sourceRevNumber));

        SupportKnowledgeArticleRevisionEntity target = revisionRepository.findByArticleIdAndRevisionNumber(articleId, targetRevNumber)
                .orElseThrow(() -> new ResourceNotFoundException("ArticleRevision", "revisionNumber", targetRevNumber));

        boolean titleDiff = !Objects.equals(source.getTitle(), target.getTitle());
        boolean summaryDiff = !Objects.equals(source.getSummary(), target.getSummary());
        boolean contentDiff = !Objects.equals(source.getContent(), target.getContent());
        boolean catDiff = !Objects.equals(source.getCategoryId(), target.getCategoryId());
        boolean visDiff = !Objects.equals(source.getVisibilityScope(), target.getVisibilityScope());

        List<String> contentDiffLines = new ArrayList<>();
        if (contentDiff) {
            contentDiffLines.add("--- [Revision " + sourceRevNumber + "] ---");
            contentDiffLines.add(source.getContent());
            contentDiffLines.add("+++ [Revision " + targetRevNumber + "] +++");
            contentDiffLines.add(target.getContent());
        }

        boolean identical = !titleDiff && !summaryDiff && !contentDiff && !catDiff && !visDiff;

        return ArticleRevisionComparisonDto.builder()
                .articleId(articleId)
                .sourceRevisionNumber(sourceRevNumber)
                .targetRevisionNumber(targetRevNumber)
                .identical(identical)
                .titleChanged(titleDiff)
                .summaryChanged(summaryDiff)
                .contentChanged(contentDiff)
                .categoryChanged(catDiff)
                .visibilityChanged(visDiff)
                .oldTitle(source.getTitle())
                .newTitle(target.getTitle())
                .oldSummary(source.getSummary())
                .newSummary(target.getSummary())
                .oldCategory(source.getCategoryId())
                .newCategory(target.getCategoryId())
                .oldVisibility(source.getVisibilityScope())
                .newVisibility(target.getVisibilityScope())
                .contentDiffLines(contentDiffLines)
                .build();
    }

    @Override
    @Transactional
    public ArticleRevisionDto restoreRevision(String articleId, int targetRevisionNumber, String actorId, String actorName) {
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        SupportKnowledgeArticleRevisionEntity target = revisionRepository.findByArticleIdAndRevisionNumber(articleId, targetRevisionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("ArticleRevision", "revisionNumber", targetRevisionNumber));

        // Restore values into article entity (does not immediately publish; keeps safe in DRAFT state)
        article.setTitle(target.getTitle());
        article.setSummary(target.getSummary());
        article.setContent(target.getContent());
        article.setArticleType(target.getArticleType());
        article.setVisibilityScope(target.getVisibilityScope());
        if (target.getCategoryId() != null) article.setPrimaryCategory(target.getCategoryId());
        article.setTagsCsv(target.getTagsCsv());
        article.setLastModifiedBy(actorName != null ? actorName : "SYSTEM");
        article.setLifecycleState("DRAFT"); // Requires review/approval before published

        articleRepository.save(article);

        // Record as new durable incremented revision with restoredFromRevision pointer
        int nextRevisionNumber = revisionRepository.findTopByArticleIdOrderByRevisionNumberDesc(articleId)
                .map(r -> r.getRevisionNumber() + 1)
                .orElse(1);

        String newRevId = "REV-" + articleId.replace("ART-", "") + "-" + nextRevisionNumber;

        SupportKnowledgeArticleRevisionEntity restoredRev = SupportKnowledgeArticleRevisionEntity.builder()
                .revisionId(newRevId)
                .articleId(articleId)
                .revisionNumber(nextRevisionNumber)
                .title(target.getTitle())
                .summary(target.getSummary())
                .content(target.getContent())
                .articleType(target.getArticleType())
                .visibilityScope(target.getVisibilityScope())
                .categoryId(target.getCategoryId())
                .tagsCsv(target.getTagsCsv())
                .languageCode(target.getLanguageCode())
                .authorId(actorId != null ? actorId : "SYSTEM")
                .authorName(actorName != null ? actorName : "Support Team")
                .changeSummary("Restored from historical revision " + targetRevisionNumber)
                .restoredFromRevision(targetRevisionNumber)
                .build();

        SupportKnowledgeArticleRevisionEntity savedRev = revisionRepository.save(restoredRev);
        log.info("Restored article {} from revision {} to new revision {} by {}", articleId, targetRevisionNumber, nextRevisionNumber, actorName);
        return mapRevisionToDto(savedRev);
    }

    // =========================================================================
    // 3. PUBLISHING APPROVAL WORKFLOW
    // =========================================================================

    @Override
    @Transactional
    public ArticleApprovalRequestDto submitForApproval(String articleId, SubmitApprovalRequest request, String actorId, String actorName) {
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(articleId)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", articleId));

        if ("ARCHIVED".equalsIgnoreCase(article.getLifecycleState())) {
            throw new BadRequestException("Cannot submit approval request for archived article '" + articleId + "'");
        }

        // Prevent duplicate pending requests for the same article
        if (approvalRequestRepository.existsByArticleIdAndWorkflowState(articleId, "PENDING_REVIEW")) {
            throw new BadRequestException("An active approval request is already pending review for article '" + articleId + "'");
        }

        int targetRev = request.getRevisionNumber();
        SupportKnowledgeArticleRevisionEntity revision = revisionRepository.findByArticleIdAndRevisionNumber(articleId, targetRev)
                .orElseThrow(() -> new ResourceNotFoundException("ArticleRevision", "revisionNumber", targetRev));

        String reqId = "APR-" + articleId.replace("ART-", "") + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();

        SupportKnowledgeApprovalRequestEntity approval = SupportKnowledgeApprovalRequestEntity.builder()
                .requestId(reqId)
                .articleId(articleId)
                .revisionId(revision.getRevisionId())
                .revisionNumber(targetRev)
                .requestingUserId(actorId != null ? actorId : "SYSTEM")
                .requestingUserName(actorName != null ? actorName : "Support Author")
                .workflowState("PENDING_REVIEW")
                .assignedReviewerId(request.getAssignedReviewerId())
                .reviewComments(request.getReviewNotes())
                .scopeType(article.getScopeType())
                .scopeId(article.getScopeId())
                .build();

        SupportKnowledgeApprovalRequestEntity saved = approvalRequestRepository.save(approval);
        log.info("Created approval request {} for article {} revision {} by {}", reqId, articleId, targetRev, actorName);
        return mapApprovalToDto(saved, article.getTitle());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ArticleApprovalRequestDto> listApprovalRequests(String workflowState, Pageable pageable) {
        Page<SupportKnowledgeApprovalRequestEntity> page = (workflowState != null && !workflowState.isBlank())
                ? approvalRequestRepository.findByWorkflowState(workflowState.trim().toUpperCase(), pageable)
                : approvalRequestRepository.findAll(pageable);

        Map<String, String> titles = articleRepository.findAll().stream()
                .collect(Collectors.toMap(SupportKnowledgeArticleEntity::getArticleId, SupportKnowledgeArticleEntity::getTitle, (a, b) -> a));

        List<ArticleApprovalRequestDto> dtos = page.getContent().stream()
                .map(e -> mapApprovalToDto(e, titles.getOrDefault(e.getArticleId(), "Knowledge Article")))
                .collect(Collectors.toList());

        return new PageImpl<>(dtos, pageable, page.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ArticleApprovalRequestDto> getApprovalRequest(String requestId) {
        return approvalRequestRepository.findByRequestId(requestId)
                .map(e -> {
                    String title = articleRepository.findByArticleId(e.getArticleId())
                            .map(SupportKnowledgeArticleEntity::getTitle)
                            .orElse("Knowledge Article");
                    return mapApprovalToDto(e, title);
                });
    }

    @Override
    @Transactional
    public ArticleApprovalRequestDto approveRequest(String requestId, ReviewDecisionRequest decision, String reviewerId, String reviewerName, boolean isSuperAdmin) {
        SupportKnowledgeApprovalRequestEntity request = approvalRequestRepository.findByRequestId(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("ApprovalRequest", "requestId", requestId));

        if (!"PENDING_REVIEW".equalsIgnoreCase(request.getWorkflowState())) {
            throw new BadRequestException("Approval request '" + requestId + "' is already in state " + request.getWorkflowState());
        }

        // Separation of duties policy: Author cannot approve their own submission unless holding Super Admin credentials
        if (!isSuperAdmin && Objects.equals(request.getRequestingUserId(), reviewerId)) {
            throw new BadRequestException("Separation of Duties Violation: You cannot approve your own submitted approval request. Another qualified manager must review it.");
        }

        // Pin exact submitted revision
        SupportKnowledgeArticleRevisionEntity revision = revisionRepository.findByArticleIdAndRevisionNumber(request.getArticleId(), request.getRevisionNumber())
                .orElseThrow(() -> new ResourceNotFoundException("ArticleRevision", "revisionNumber", request.getRevisionNumber()));

        // Apply published state to the article
        SupportKnowledgeArticleEntity article = articleRepository.findByArticleId(request.getArticleId())
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", "articleId", request.getArticleId()));

        article.setTitle(revision.getTitle());
        article.setSummary(revision.getSummary());
        article.setContent(revision.getContent());
        article.setArticleType(revision.getArticleType());
        article.setVisibilityScope(revision.getVisibilityScope());
        if (revision.getCategoryId() != null) article.setPrimaryCategory(revision.getCategoryId());
        article.setTagsCsv(revision.getTagsCsv());
        article.setLifecycleState("PUBLISHED");
        article.setPublishedBy(reviewerName != null ? reviewerName : "SYSTEM");
        article.setPublishedAt(LocalDateTime.now());
        article.setLastModifiedBy(reviewerName != null ? reviewerName : "SYSTEM");
        articleRepository.save(article);

        // Update request entity
        request.setWorkflowState("APPROVED");
        request.setDecisionTimestamp(LocalDateTime.now());
        request.setDecisionMakerId(reviewerId);
        request.setDecisionMakerName(reviewerName);
        if (decision != null && decision.getComments() != null) {
            request.setReviewComments(decision.getComments());
        }

        SupportKnowledgeApprovalRequestEntity saved = approvalRequestRepository.save(request);
        log.info("Approved publishing request {} for article {} by reviewer {}", requestId, article.getArticleId(), reviewerName);
        return mapApprovalToDto(saved, article.getTitle());
    }

    @Override
    @Transactional
    public ArticleApprovalRequestDto rejectRequest(String requestId, ReviewDecisionRequest decision, String reviewerId, String reviewerName) {
        SupportKnowledgeApprovalRequestEntity request = approvalRequestRepository.findByRequestId(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("ApprovalRequest", "requestId", requestId));

        if (!"PENDING_REVIEW".equalsIgnoreCase(request.getWorkflowState())) {
            throw new BadRequestException("Approval request '" + requestId + "' is not pending review. Current state is " + request.getWorkflowState());
        }

        String reason = (decision != null && decision.getRejectionReason() != null && !decision.getRejectionReason().isBlank())
                ? decision.getRejectionReason().trim()
                : "Content revisions required before publication";

        request.setWorkflowState("REJECTED");
        request.setDecisionTimestamp(LocalDateTime.now());
        request.setDecisionMakerId(reviewerId);
        request.setDecisionMakerName(reviewerName);
        request.setRejectionReason(reason);
        if (decision != null && decision.getComments() != null) {
            request.setReviewComments(decision.getComments());
        }

        SupportKnowledgeApprovalRequestEntity saved = approvalRequestRepository.save(request);
        log.info("Rejected approval request {} for article {} by reviewer {}", requestId, request.getArticleId(), reviewerName);
        return mapApprovalToDto(saved, "Knowledge Article");
    }

    @Override
    @Transactional
    public ArticleApprovalRequestDto withdrawRequest(String requestId, String actorId, String actorName) {
        SupportKnowledgeApprovalRequestEntity request = approvalRequestRepository.findByRequestId(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("ApprovalRequest", "requestId", requestId));

        if (!"PENDING_REVIEW".equalsIgnoreCase(request.getWorkflowState())) {
            throw new BadRequestException("Only pending requests can be withdrawn. Current state: " + request.getWorkflowState());
        }

        request.setWorkflowState("WITHDRAWN");
        request.setDecisionTimestamp(LocalDateTime.now());
        request.setDecisionMakerId(actorId);
        request.setDecisionMakerName(actorName);
        request.setReviewComments("Withdrawn by author");

        SupportKnowledgeApprovalRequestEntity saved = approvalRequestRepository.save(request);
        log.info("Withdrew approval request {} by {}", requestId, actorName);
        return mapApprovalToDto(saved, "Knowledge Article");
    }

    // =========================================================================
    // HELPER & MAPPING METHODS
    // =========================================================================

    private String generateCategoryId(String name) {
        String clean = name.replaceAll("[^a-zA-Z0-9]", "").toUpperCase();
        String prefix = clean.length() >= 4 ? clean.substring(0, 4) : "CAT";
        return "CAT-" + prefix + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }

    private String generateSlug(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD);
        String slug = normalized.replaceAll("[\\p{InCombiningDiacriticalMarks}]", "")
                .toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        return slug.isBlank() ? "cat-" + UUID.randomUUID().toString().substring(0, 8) : slug;
    }

    private String ensureUniqueCategorySlug(String baseSlug) {
        String slug = baseSlug;
        int counter = 1;
        while (categoryRepository.existsBySlug(slug)) {
            slug = baseSlug + "-" + counter++;
        }
        return slug;
    }

    private KnowledgeCategoryDto mapCategoryToDto(SupportKnowledgeCategoryEntity entity) {
        return KnowledgeCategoryDto.builder()
                .categoryId(entity.getCategoryId())
                .slug(entity.getSlug())
                .name(entity.getName())
                .description(entity.getDescription())
                .parentCategoryId(entity.getParentCategoryId())
                .status(entity.getStatus())
                .displayOrder(entity.getDisplayOrder())
                .scopeType(entity.getScopeType())
                .scopeId(entity.getScopeId())
                .articleCount(0)
                .children(Collections.emptyList())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ArticleRevisionDto mapRevisionToDto(SupportKnowledgeArticleRevisionEntity entity) {
        return ArticleRevisionDto.builder()
                .revisionId(entity.getRevisionId())
                .articleId(entity.getArticleId())
                .revisionNumber(entity.getRevisionNumber())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .content(entity.getContent())
                .articleType(entity.getArticleType())
                .visibilityScope(entity.getVisibilityScope())
                .categoryId(entity.getCategoryId())
                .tagsCsv(entity.getTagsCsv())
                .languageCode(entity.getLanguageCode())
                .authorId(entity.getAuthorId())
                .authorName(entity.getAuthorName())
                .changeSummary(entity.getChangeSummary())
                .restoredFromRevision(entity.getRestoredFromRevision())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ArticleApprovalRequestDto mapApprovalToDto(SupportKnowledgeApprovalRequestEntity entity, String articleTitle) {
        return ArticleApprovalRequestDto.builder()
                .requestId(entity.getRequestId())
                .articleId(entity.getArticleId())
                .articleTitle(articleTitle)
                .revisionId(entity.getRevisionId())
                .revisionNumber(entity.getRevisionNumber())
                .requestingUserId(entity.getRequestingUserId())
                .requestingUserName(entity.getRequestingUserName())
                .workflowState(entity.getWorkflowState())
                .assignedReviewerId(entity.getAssignedReviewerId())
                .assignedReviewerName(entity.getAssignedReviewerName())
                .decisionTimestamp(entity.getDecisionTimestamp())
                .decisionMakerId(entity.getDecisionMakerId())
                .decisionMakerName(entity.getDecisionMakerName())
                .rejectionReason(entity.getRejectionReason())
                .reviewComments(entity.getReviewComments())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
