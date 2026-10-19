package com.hyrrapp.modules.recommendation.integration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.integration.dto.*;
import com.hyrrapp.modules.recommendation.integration.service.RecommendationIntegrationService;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Gateway Controller for Module 26: Recommendation REST APIs & Backend Integration Layer.
 * Provides consolidated composite feeds, role-aware overviews, hiring-manager workflows,
 * interviewer preparation, and the authoritative recommendation API catalog.
 */
@RestController
@RequestMapping("/api/v1/recommendations/unified")
@RequiredArgsConstructor
@Slf4j
public class RecommendationIntegrationController {

    private final RecommendationIntegrationService integrationService;
    private final CompanyMemberRepository companyMemberRepository;

    @GetMapping("/feed")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UnifiedRecommendationFeedResponse>> getUnifiedFeed(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) List<RecommendationCategory> categories,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Double minScore,
            @RequestParam(defaultValue = "SCORE") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDirection,
            @RequestParam(defaultValue = "true") Boolean excludeApplied,
            @RequestParam(defaultValue = "true") Boolean excludeDismissed,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        UnifiedRecommendationFeedRequest request = UnifiedRecommendationFeedRequest.builder()
                .query(query)
                .categories(categories)
                .location(location)
                .minScore(minScore)
                .sortBy(sortBy)
                .sortDirection(sortDirection)
                .excludeApplied(excludeApplied)
                .excludeDismissed(excludeDismissed)
                .page(page)
                .size(size)
                .build();

        UnifiedRecommendationFeedResponse response = integrationService.getUnifiedFeed(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Unified recommendation feed retrieved successfully", response));
    }

    @GetMapping("/overview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UnifiedRecommendationOverviewDto>> getUnifiedOverview(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        UnifiedRecommendationOverviewDto response = integrationService.getUnifiedOverview(principal);
        return ResponseEntity.ok(ApiResponse.success("Unified recommendation overview retrieved successfully", response));
    }

    @GetMapping("/hiring-manager")
    @PreAuthorize("hasAnyRole('HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HiringManagerRecommendationOverviewDto>> getHiringManagerOverview(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId
    ) {
        HiringManagerRecommendationOverviewDto response = integrationService.getHiringManagerOverview(principal, companyId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Hiring manager recommendation overview retrieved successfully", response));
    }

    @GetMapping("/interviewer")
    @PreAuthorize("hasAnyRole('INTERVIEWER', 'HIRING_MANAGER', 'RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<InterviewerRecommendationOverviewDto>> getInterviewerOverview(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        InterviewerRecommendationOverviewDto response = integrationService.getInterviewerOverview(principal);
        return ResponseEntity.ok(ApiResponse.success("Interviewer recommendation overview retrieved successfully", response));
    }

    @GetMapping("/company/{companyId}")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<UnifiedRecommendationOverviewDto>> getCompanyOverview(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long companyId
    ) {
        UnifiedRecommendationOverviewDto response = integrationService.getCompanyRecommendationOverview(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company recommendation overview retrieved successfully", response));
    }

    @GetMapping("/company/{companyId}/intelligence")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyHiringIntelligenceDto>> getCompanyHiringIntelligence(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long companyId
    ) {
        CompanyHiringIntelligenceDto response = integrationService.getCompanyHiringIntelligence(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company hiring intelligence retrieved successfully", response));
    }

    @GetMapping("/company/intelligence")
    @PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CompanyHiringIntelligenceDto>> getCompanyHiringIntelligenceByParam(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long companyId
    ) {
        Long targetCompanyId = companyId;
        if (targetCompanyId == null && companyMemberRepository != null && principal != null && principal.getId() != null) {
            var memberships = companyMemberRepository.findByUserId(principal.getId()).stream()
                    .filter(m -> m.getCompany() != null && m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .toList();
            if (!memberships.isEmpty()) {
                targetCompanyId = memberships.get(0).getCompany().getId();
            }
        }
        if (targetCompanyId == null) {
            throw new com.hyrrapp.common.exception.BadRequestException("Target company identifier could not be resolved. Please specify companyId parameter.");
        }
        CompanyHiringIntelligenceDto response = integrationService.getCompanyHiringIntelligence(principal, targetCompanyId);
        return ResponseEntity.ok(ApiResponse.success("Company hiring intelligence retrieved successfully", response));
    }

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<RecommendationApiCatalogDto>> getApiCatalog() {
        RecommendationApiCatalogDto response = integrationService.getApiCatalog();
        return ResponseEntity.ok(ApiResponse.success("Recommendation API catalog retrieved successfully", response));
    }
}
