package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.recommendation.dto.*;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.recommendation.service.RecommendationAnalyticsService;
import com.hyrrapp.recommendation.service.SkillTrendService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/career-intelligence", "/api/v1/recommendations/career-intelligence"})
@RequiredArgsConstructor
@Slf4j
public class CareerIntelligenceController {

    private final CareerIntelligenceService careerIntelligenceService;
    private final SkillTrendService skillTrendService;
    private final RecommendationAnalyticsService analyticsService;

    // -------------------------------------------------------------------------
    // 1. CANDIDATE SKILL INVENTORY
    // -------------------------------------------------------------------------

    @GetMapping("/skills")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateSkillDto>>> getMySkills(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        List<CandidateSkillDto> skills = careerIntelligenceService.getCandidateSkills(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Candidate skill inventory retrieved successfully", skills));
    }

    @PostMapping("/skills")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateSkillDto>> addSkill(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody CandidateSkillCreateRequest request
    ) {
        CandidateSkillDto created = careerIntelligenceService.addSkill(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Skill added successfully to profile", created));
    }

    @PutMapping("/skills/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateSkillDto>> updateSkill(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable("id") Long skillId,
            @RequestBody CandidateSkillUpdateRequest request
    ) {
        CandidateSkillDto updated = careerIntelligenceService.updateSkill(principal.getId(), skillId, request);
        return ResponseEntity.ok(ApiResponse.success("Skill updated successfully", updated));
    }

    @DeleteMapping("/skills/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> removeSkill(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable("id") Long skillId
    ) {
        careerIntelligenceService.deleteSkill(principal.getId(), skillId);
        return ResponseEntity.ok(ApiResponse.success("Skill removed successfully", null));
    }

    // -------------------------------------------------------------------------
    // 2. JOB-SPECIFIC SKILL GAP ANALYSIS
    // -------------------------------------------------------------------------

    @GetMapping({"/jobs/{jobId}/skill-gap", "/jobs/{jobId}/match"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobSkillGapAnalysisDto>> analyzeJobSkillGap(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable("jobId") Long jobId
    ) {
        JobSkillGapAnalysisDto analysis = careerIntelligenceService.analyzeJobSkillGap(principal.getId(), jobId);
        return ResponseEntity.ok(ApiResponse.success("Job-specific skill-gap analysis calculated successfully", analysis));
    }

    // -------------------------------------------------------------------------
    // 3. CAREER READINESS INDICATORS
    // -------------------------------------------------------------------------

    @GetMapping("/readiness")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CareerReadinessResponseDto>> getCareerReadiness(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String targetRole
    ) {
        CareerReadinessResponseDto readiness = careerIntelligenceService.evaluateCareerReadiness(principal.getId(), jobId, targetRole);
        return ResponseEntity.ok(ApiResponse.success("Career readiness evaluation computed successfully", readiness));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CareerReadinessResponseDto>> getMyReadinessSummary(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        CareerReadinessResponseDto summary = careerIntelligenceService.getLatestReadinessSnapshot(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Career intelligence summary retrieved successfully", summary));
    }

    // -------------------------------------------------------------------------
    // 4. PERSONALIZED LEARNING & CAREER DEVELOPMENT RECOMMENDATIONS
    // -------------------------------------------------------------------------

    @GetMapping("/recommendations/learning")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SkillRecommendationDto>>> getLearningRecommendations(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(required = false) String targetRole,
            @RequestParam(defaultValue = "10") int limit
    ) {
        List<SkillRecommendationDto> recommendations = careerIntelligenceService.getPersonalizedSkillRecommendations(
                principal.getId(), targetRole, limit);
        return ResponseEntity.ok(ApiResponse.success("Personalized learning recommendations retrieved successfully", recommendations));
    }

    // -------------------------------------------------------------------------
    // 5. SKILL DEMAND & CAREER TREND ANALYTICS
    // -------------------------------------------------------------------------

    @GetMapping("/trends/skills")
    public ResponseEntity<ApiResponse<List<SkillMarketTrendDto>>> getSkillTrends(
            @RequestParam(defaultValue = "15") int limit
    ) {
        List<SkillMarketTrendDto> trends = skillTrendService.getTopDemandedSkills(limit);
        return ResponseEntity.ok(ApiResponse.success("Market skill demand trends retrieved successfully", trends));
    }

    @GetMapping("/trends/skills/emerging")
    public ResponseEntity<ApiResponse<List<SkillMarketTrendDto>>> getEmergingSkillTrends(
            @RequestParam(defaultValue = "10") int limit
    ) {
        List<SkillMarketTrendDto> emerging = skillTrendService.getEmergingSkills(limit);
        return ResponseEntity.ok(ApiResponse.success("Emerging skill trends retrieved successfully", emerging));
    }

    // -------------------------------------------------------------------------
    // 6. RECOMMENDATION EFFECTIVENESS & ANALYTICS
    // -------------------------------------------------------------------------

    @GetMapping("/analytics/recommendations/performance")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecommendationAnalyticsResponseDto>> getRecommendationPerformance() {
        RecommendationAnalyticsResponseDto performance = analyticsService.getPerformanceAnalytics();
        return ResponseEntity.ok(ApiResponse.success("Recommendation effectiveness analytics computed successfully", performance));
    }

    // -------------------------------------------------------------------------
    // 7. COMPANY & RECRUITER ANALYTICS (TENANT ISOLATED)
    // -------------------------------------------------------------------------

    @GetMapping("/company/{companyId}/analytics")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompanySkillAnalyticsResponseDto>> getCompanySkillAnalytics(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable("companyId") Long companyId
    ) {
        CompanySkillAnalyticsResponseDto analytics = skillTrendService.getCompanySkillAnalytics(principal, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company skill demand analytics retrieved successfully", analytics));
    }
}
