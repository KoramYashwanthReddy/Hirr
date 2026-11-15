package com.hyrrapp.modules.jobs.postlaunch.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.postlaunch.dto.CandidateFeedbackDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.CandidateFeedbackRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.ReviewFeedbackRequest;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
import com.hyrrapp.modules.jobs.postlaunch.service.CandidateExperienceFeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class CandidateExperienceFeedbackController {

    private final CandidateExperienceFeedbackService feedbackService;

    @PostMapping("/api/v1/jobs/feedback/experience")
    public ResponseEntity<ApiResponse<CandidateFeedbackDto>> submitCandidateFeedback(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CandidateFeedbackRequest request) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        CandidateFeedbackDto created = feedbackService.submitFeedback(userId, request);
        return ResponseEntity.ok(ApiResponse.success("Thank you for your feedback! It helps us improve Trusted Job Search.", created));
    }

    @GetMapping("/api/v1/jobs/feedback/experience/my")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateFeedbackDto>>> getMyCandidateFeedback(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<CandidateFeedbackDto> feedbackList = feedbackService.getMyFeedback(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Candidate feedback history retrieved", feedbackList));
    }

    @GetMapping("/api/v1/admin/jobs/feedback")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<CandidateFeedbackDto>>> getAllCandidateFeedback(
            @RequestParam(required = false) FeedbackCategory category,
            @RequestParam(required = false) FeedbackReviewStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<CandidateFeedbackDto> page = feedbackService.getAllFeedback(category, status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Candidate feedback queue retrieved", page));
    }

    @PatchMapping("/api/v1/admin/jobs/feedback/{id}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<CandidateFeedbackDto>> reviewCandidateFeedback(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ReviewFeedbackRequest request) {

        String reviewer = userPrincipal != null ? userPrincipal.getEmail() : "admin@hyrrapp.com";
        CandidateFeedbackDto updated = feedbackService.reviewFeedback(id, request, reviewer);
        return ResponseEntity.ok(ApiResponse.success("Feedback review status updated successfully", updated));
    }
}

