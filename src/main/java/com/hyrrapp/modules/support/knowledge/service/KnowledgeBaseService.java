package com.hyrrapp.modules.support.knowledge.service;

import com.hyrrapp.modules.support.knowledge.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface KnowledgeBaseService {

    KnowledgeBaseOverviewDto getOverview(String companyScope);

    Page<KnowledgeArticleDto> searchPublishedArticles(String query, String userRole, Pageable pageable);

    Optional<KnowledgeArticleDto> getPublishedArticleBySlug(String slug, String userRole);

    Optional<KnowledgeArticleDto> getPublishedArticleById(String articleId, String userRole);

    Page<KnowledgeArticleDto> listManagementArticles(String query, String lifecycleState, String visibilityScope, String articleType, Pageable pageable);

    Optional<KnowledgeArticleDto> getManagementArticleById(String articleId);

    KnowledgeArticleDto createArticle(CreateKnowledgeArticleRequest request, String actorId, String actorName, String userRole);

    KnowledgeArticleDto updateArticle(String articleId, UpdateKnowledgeArticleRequest request, String actorName);

    KnowledgeArticleDto previewArticle(String articleId);

    ArticleLifecycleOperationResultDto publishArticle(String articleId, String actorName);

    ArticleLifecycleOperationResultDto unpublishArticle(String articleId, String actorName);

    ArticleLifecycleOperationResultDto archiveArticle(String articleId, String actorName);
}

