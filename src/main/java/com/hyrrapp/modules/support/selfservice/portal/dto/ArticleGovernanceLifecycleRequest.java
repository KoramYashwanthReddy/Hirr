package com.hyrrapp.modules.support.selfservice.portal.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleGovernanceLifecycleRequest {
    @NotBlank(message = "Action is required (CREATE_DRAFT, UPDATE_DRAFT, SUBMIT_FOR_REVIEW, APPROVE, REQUEST_REVISION, PUBLISH, ARCHIVE)")
    private String action;

    private String articleId;
    private String title;
    private String summary;
    private String content;
    private String articleType;
    private String primaryCategory;
    private List<String> tags;
    private String supportedFeature;
    private String intendedAudience;
    private String visibilityScope; // PUBLIC, AUTHENTICATED_USERS, ROLE_SCOPED, COMPANY_SCOPED, INTERNAL_SUPPORT
    private String scopeType; // GLOBAL, COMPANY
    private String scopeId; // companyId when COMPANY_SCOPED
    private List<String> relatedArticleIds;
    private String reviewNotes;
    private Integer reviewIntervalDays;
}

