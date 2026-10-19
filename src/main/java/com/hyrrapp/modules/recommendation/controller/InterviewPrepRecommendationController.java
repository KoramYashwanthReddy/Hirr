package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepOverviewDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPrepRecommendationDto;
import com.hyrrapp.modules.recommendation.dto.InterviewPreparationDossierDto;
import com.hyrrapp.modules.recommendation.dto.request.InterviewPrepFilterRequest;
import com.hyrrapp.modules.recommendation.dto.request.UpdatePrepChecklistRequest;
import com.hyrrapp.modules.recommendation.service.InterviewPrepRecommendationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * REST API Controller for Module 20:
 * Hiring Manager, Interview & Interview Preparation Recommendation Engine.
 */
@RestController
@RequestMapping("/api/v1/recommendations/interview-prep")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
public class InterviewPrepRecommendationController {

    private final InterviewPrepRecommendationService interviewPrepRecommendationService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<InterviewPrepRecommendationDto>>> getRecommendations(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        InterviewPrepFilterRequest request = InterviewPrepFilterRequest.builder()
                .category(category)
                .priority(priority)
                .status(status)
                .page(page)
                .size(size)
                .build();

        PageResponse<InterviewPrepRecommendationDto> response = interviewPrepRecommendationService
                .getInterviewPrepRecommendations(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Interview preparation recommendations retrieved successfully", response));
    }

    @GetMapping("/interviews/{interviewId}")
    public ResponseEntity<ApiResponse<InterviewPreparationDossierDto>> getPreparationDossier(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long interviewId) {

        InterviewPreparationDossierDto dossier = interviewPrepRecommendationService
                .getInterviewPreparationDossier(principal, interviewId);
        return ResponseEntity.ok(ApiResponse.success("Interview preparation dossier retrieved successfully", dossier));
    }

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<InterviewPrepOverviewDto>> getOverview(
            @AuthenticationPrincipal UserPrincipal principal) {

        InterviewPrepOverviewDto overview = interviewPrepRecommendationService
                .getInterviewPrepOverview(principal);
        return ResponseEntity.ok(ApiResponse.success("Interview preparation overview retrieved successfully", overview));
    }

    @PatchMapping("/interviews/{interviewId}/checklist")
    public ResponseEntity<ApiResponse<InterviewPreparationDossierDto>> updateChecklist(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long interviewId,
            @RequestBody UpdatePrepChecklistRequest request) {

        InterviewPreparationDossierDto updated = interviewPrepRecommendationService
                .updatePrepChecklist(principal, interviewId, request);
        return ResponseEntity.ok(ApiResponse.success("Interview preparation checklist updated successfully", updated));
    }

    @PostMapping("/{recommendationId}/dismiss")
    public ResponseEntity<ApiResponse<Void>> dismissRecommendation(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String recommendationId,
            @RequestParam(required = false, defaultValue = "Dismissed by user") String reason) {

        interviewPrepRecommendationService.dismissRecommendation(principal, recommendationId, reason);
        return ResponseEntity.ok(ApiResponse.success("Recommendation dismissed successfully", null));
    }

    @GetMapping("/hiring-manager")
    public ResponseEntity<ApiResponse<PageResponse<InterviewPrepRecommendationDto>>> getHiringManagerDecisions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        PageResponse<InterviewPrepRecommendationDto> response = interviewPrepRecommendationService
                .getHiringManagerDecisions(principal, page, size);
        return ResponseEntity.ok(ApiResponse.success("Hiring manager decisions retrieved successfully", response));
    }
}
