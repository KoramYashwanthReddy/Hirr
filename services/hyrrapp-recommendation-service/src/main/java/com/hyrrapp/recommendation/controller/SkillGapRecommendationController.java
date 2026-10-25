package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.recommendation.dto.SkillGapAnalysisResponseDto;
import com.hyrrapp.recommendation.dto.UserLearningObjectiveDto;
import com.hyrrapp.recommendation.security.RecommendationPrincipal;
import com.hyrrapp.recommendation.service.SkillGapService;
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
@RequestMapping("/api/v1/recommendations/skills")
@RequiredArgsConstructor
@Slf4j
public class SkillGapRecommendationController {

    private final SkillGapService skillGapService;

    @GetMapping("/gap")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SkillGapAnalysisResponseDto>> getSkillGapAnalysis(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(required = false) String targetRole
    ) {
        SkillGapAnalysisResponseDto response = skillGapService.analyzeSkillGap(principal, targetRole);
        return ResponseEntity.ok(ApiResponse.success("Skills gap and career readiness analysis retrieved successfully", response));
    }

    @GetMapping("/recommendations")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<String>>> getSkillRecommendations(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @RequestParam(required = false) String targetRole,
            @RequestParam(defaultValue = "10") int limit
    ) {
        List<String> recommendations = skillGapService.getPrioritizedSkillRecommendations(principal, targetRole, limit);
        return ResponseEntity.ok(ApiResponse.success("Prioritized skill recommendations retrieved successfully", recommendations));
    }

    @GetMapping("/objectives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<UserLearningObjectiveDto>>> getLearningObjectives(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        List<UserLearningObjectiveDto> objectives = skillGapService.getUserLearningObjectives(principal);
        return ResponseEntity.ok(ApiResponse.success("Learning objectives retrieved successfully", objectives));
    }

    @PostMapping("/objectives")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserLearningObjectiveDto>> createLearningObjective(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @Valid @RequestBody UserLearningObjectiveDto request
    ) {
        UserLearningObjectiveDto created = skillGapService.createLearningObjective(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Learning objective created successfully", created));
    }

    @PutMapping("/objectives/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserLearningObjectiveDto>> updateLearningObjective(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable Long id,
            @RequestBody UserLearningObjectiveDto request
    ) {
        UserLearningObjectiveDto updated = skillGapService.updateLearningObjective(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Learning objective updated successfully", updated));
    }

    @DeleteMapping("/objectives/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteLearningObjective(
            @AuthenticationPrincipal RecommendationPrincipal principal,
            @PathVariable Long id
    ) {
        skillGapService.deleteLearningObjective(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Learning objective deleted successfully", null));
    }

    @GetMapping("/progress")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<com.hyrrapp.recommendation.dto.LearningProgressSummaryDto>> getLearningProgress(
            @AuthenticationPrincipal RecommendationPrincipal principal
    ) {
        com.hyrrapp.recommendation.dto.LearningProgressSummaryDto progress = skillGapService.getLearningProgress(principal);
        return ResponseEntity.ok(ApiResponse.success("Learning progress summary retrieved successfully", progress));
    }
}
