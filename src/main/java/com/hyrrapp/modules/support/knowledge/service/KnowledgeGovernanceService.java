package com.hyrrapp.modules.support.knowledge.service;

import com.hyrrapp.modules.support.knowledge.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface KnowledgeGovernanceService {

    // Category Management
    List<KnowledgeCategoryDto> listCategoriesTree(boolean activeOnly);

    List<KnowledgeCategoryDto> listFlatCategories(boolean activeOnly);

    Optional<KnowledgeCategoryDto> getCategoryById(String categoryId);

    KnowledgeCategoryDto createCategory(CreateKnowledgeCategoryRequest request, String actorName);

    KnowledgeCategoryDto updateCategory(String categoryId, UpdateKnowledgeCategoryRequest request, String actorName);

    // Article Versioning & Revision History
    ArticleRevisionDto recordRevision(String articleId, String changeSummary, String actorId, String actorName);

    Page<ArticleRevisionDto> listArticleRevisions(String articleId, Pageable pageable);

    Optional<ArticleRevisionDto> getArticleRevision(String articleId, int revisionNumber);

    ArticleRevisionComparisonDto compareRevisions(String articleId, int sourceRevisionNumber, int targetRevisionNumber);

    ArticleRevisionDto restoreRevision(String articleId, int targetRevisionNumber, String actorId, String actorName);

    // Publishing Approval Workflow
    ArticleApprovalRequestDto submitForApproval(String articleId, SubmitApprovalRequest request, String actorId, String actorName);

    Page<ArticleApprovalRequestDto> listApprovalRequests(String workflowState, Pageable pageable);

    Optional<ArticleApprovalRequestDto> getApprovalRequest(String requestId);

    ArticleApprovalRequestDto approveRequest(String requestId, ReviewDecisionRequest decision, String reviewerId, String reviewerName, boolean isSuperAdmin);

    ArticleApprovalRequestDto rejectRequest(String requestId, ReviewDecisionRequest decision, String reviewerId, String reviewerName);

    ArticleApprovalRequestDto withdrawRequest(String requestId, String actorId, String actorName);
}
