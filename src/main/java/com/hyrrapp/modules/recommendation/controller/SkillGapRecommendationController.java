package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.SkillGapRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.modules.recommendation.dto.request.UserLearningObjectiveRequest;
import com.hyrrapp.modules.recommendation.dto.response.LearningProgressSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillGapAnalysisResponseDto;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.SkillGapRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for Module 15: Skills Gap, Career Growth & Learning Recommendations.
 * Exposes endpoints for skills gap analysis, readiness scoring, prioritized recommendations,
 * and user learning objectives tracking.
 */
@RestController
@RequestMapping("/api/v1/recommendations/skills")
@RequiredArgsConstructor
@Slf4j
public class SkillGapRecommendationController {

    private final SkillGapRecommendationService skillGapService;
    private final RecommendationSecurityValidator securityValidator;

    /**
     * Conducts a personalized skills gap and career readiness analysis for the target role.
     */
    @GetMapping("/gap")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SkillGapAnalysisResponseDto>> getSkillGapAnalysis(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String targetRole
    ) {
        securityValidator.assertUserNotAdmin(principal);
        SkillGapAnalysisResponseDto response = skillGapService.analyzeSkillGap(principal, targetRole);
        return ResponseEntity.ok(ApiResponse.success("Skills gap and career readiness analysis retrieved successfully", response));
    }

    /**
     * Retrieves prioritized, actionable skill gap recommendations with market demand scores.
     */
    @GetMapping("/recommendations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<SkillGapRecommendationDto>>> getSkillRecommendations(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String targetRole,
            @RequestParam(defaultValue = "10") int limit
    ) {
        securityValidator.assertUserNotAdmin(principal);
        List<SkillGapRecommendationDto> recommendations = skillGapService.getPrioritizedSkillRecommendations(principal, targetRole, limit);
        return ResponseEntity.ok(ApiResponse.success("Prioritized skill recommendations retrieved successfully", recommendations));
    }

    /**
     * Retrieves all learning objectives for the authenticated user.
     */
    @GetMapping("/objectives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<UserLearningObjectiveDto>>> getLearningObjectives(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        List<UserLearningObjectiveDto> objectives = skillGapService.getUserLearningObjectives(principal);
        return ResponseEntity.ok(ApiResponse.success("Learning objectives retrieved successfully", objectives));
    }

    /**
     * Creates a new learning objective for the authenticated user.
     */
    @PostMapping("/objectives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserLearningObjectiveDto>> createLearningObjective(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UserLearningObjectiveRequest request
    ) {
        securityValidator.assertUserNotAdmin(principal);
        UserLearningObjectiveDto created = skillGapService.createLearningObjective(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Learning objective created successfully", created));
    }

    /**
     * Updates an existing learning objective status, priority, notes, or target date.
     */
    @PutMapping("/objectives/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserLearningObjectiveDto>> updateLearningObjective(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("id") Long id,
            @RequestBody UserLearningObjectiveRequest request
    ) {
        securityValidator.assertUserNotAdmin(principal);
        UserLearningObjectiveDto updated = skillGapService.updateLearningObjective(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Learning objective updated successfully", updated));
    }

    /**
     * Deletes a learning objective.
     */
    @DeleteMapping("/objectives/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteLearningObjective(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("id") Long id
    ) {
        securityValidator.assertUserNotAdmin(principal);
        skillGapService.deleteLearningObjective(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Learning objective removed successfully", null));
    }

    /**
     * Retrieves progress metrics for the authenticated user's learning objectives.
     */
    @GetMapping("/progress")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<LearningProgressSummaryDto>> getLearningProgress(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        LearningProgressSummaryDto progress = skillGapService.getLearningProgressSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Learning progress summary retrieved successfully", progress));
    }
}
