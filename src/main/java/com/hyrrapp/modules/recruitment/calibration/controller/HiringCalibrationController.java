package com.hyrrapp.modules.recruitment.calibration.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.calibration.dto.*;
import com.hyrrapp.modules.recruitment.calibration.service.HiringCalibrationService;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionDto;
import com.hyrrapp.modules.recruitment.dto.HiringDecisionRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recruiter/calibration")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class HiringCalibrationController {

    private final HiringCalibrationService calibrationService;
    private final UserRepository userRepository;

    private User resolveCaller(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return userRepository.findById(principal.getId())
                    .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null && !auth.getName().isBlank()) {
            return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                    .orElseThrow(() -> new UnauthorizedException("User not found for " + auth.getName()));
        }
        throw new UnauthorizedException("Authentication principal required");
    }

    // =========================================================================
    // 1. WORKSPACES
    // =========================================================================

    @GetMapping("/workspaces")
    public ResponseEntity<ApiResponse<CalibrationWorkspaceDto>> getOrCreateWorkspace(
            @RequestParam Long companyId,
            @RequestParam Long applicationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        CalibrationWorkspaceDto dto = calibrationService.getOrCreateWorkspace(companyId, applicationId, caller);
        return ResponseEntity.ok(ApiResponse.success("Calibration workspace retrieved", dto));
    }

    @GetMapping("/workspaces/{workspaceId}")
    public ResponseEntity<ApiResponse<CalibrationWorkspaceDto>> getWorkspaceById(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        CalibrationWorkspaceDto dto = calibrationService.getWorkspaceById(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Calibration workspace retrieved", dto));
    }

    // =========================================================================
    // 2. REVIEWERS & SCORECARD COMPARISON
    // =========================================================================

    @GetMapping("/workspaces/{workspaceId}/reviewers")
    public ResponseEntity<ApiResponse<List<ReviewerProgressDto>>> getReviewerProgress(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<ReviewerProgressDto> reviewers = calibrationService.getReviewerProgress(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Reviewer progress retrieved", reviewers));
    }

    @GetMapping("/workspaces/{workspaceId}/scorecard-matrix")
    public ResponseEntity<ApiResponse<EvaluationComparisonMatrixDto>> getScorecardMatrix(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        EvaluationComparisonMatrixDto matrix = calibrationService.getEvaluationComparisonMatrix(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Scorecard comparison matrix retrieved", matrix));
    }

    // =========================================================================
    // 3. DISCUSSION TOPICS & COMMENTS
    // =========================================================================

    @GetMapping("/workspaces/{workspaceId}/topics")
    public ResponseEntity<ApiResponse<List<DiscussionTopicDto>>> getTopics(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<DiscussionTopicDto> topics = calibrationService.getDiscussionTopics(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Discussion topics retrieved", topics));
    }

    @PostMapping("/workspaces/{workspaceId}/topics")
    public ResponseEntity<ApiResponse<DiscussionTopicDto>> createTopic(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @Valid @RequestBody CreateTopicRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        DiscussionTopicDto topic = calibrationService.createDiscussionTopic(companyId, workspaceId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Discussion topic created", topic));
    }

    @PostMapping("/topics/{topicId}/resolve")
    public ResponseEntity<ApiResponse<DiscussionTopicDto>> resolveTopic(
            @RequestParam Long companyId,
            @PathVariable Long topicId,
            @Valid @RequestBody ResolveTopicRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        DiscussionTopicDto topic = calibrationService.resolveDiscussionTopic(companyId, topicId, request, caller);
        return ResponseEntity.ok(ApiResponse.success("Discussion topic resolved", topic));
    }

    @PostMapping("/topics/{topicId}/comments")
    public ResponseEntity<ApiResponse<DiscussionCommentDto>> addComment(
            @RequestParam Long companyId,
            @PathVariable Long topicId,
            @Valid @RequestBody AddCommentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        DiscussionCommentDto comment = calibrationService.addComment(companyId, topicId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Comment added successfully", comment));
    }

    // =========================================================================
    // 4. ACTION ITEMS
    // =========================================================================

    @GetMapping("/workspaces/{workspaceId}/actions")
    public ResponseEntity<ApiResponse<List<ActionItemDto>>> getActionItems(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<ActionItemDto> items = calibrationService.getActionItems(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Action items retrieved", items));
    }

    @PostMapping("/workspaces/{workspaceId}/actions")
    public ResponseEntity<ApiResponse<ActionItemDto>> createActionItem(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @Valid @RequestBody CreateActionItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        ActionItemDto item = calibrationService.createActionItem(companyId, workspaceId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Action item created", item));
    }

    @PostMapping("/actions/{actionItemId}/resolve")
    public ResponseEntity<ApiResponse<ActionItemDto>> resolveActionItem(
            @RequestParam Long companyId,
            @PathVariable Long actionItemId,
            @RequestBody(required = false) ResolveActionItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        ActionItemDto item = calibrationService.resolveActionItem(companyId, actionItemId, request, caller);
        return ResponseEntity.ok(ApiResponse.success("Action item resolved", item));
    }

    // =========================================================================
    // 5. CONSENSUS & IMMUTABLE HISTORY
    // =========================================================================

    @PostMapping("/workspaces/{workspaceId}/consensus")
    public ResponseEntity<ApiResponse<CalibrationWorkspaceDto>> recordConsensus(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @Valid @RequestBody RecordConsensusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        CalibrationWorkspaceDto dto = calibrationService.recordConsensus(companyId, workspaceId, request, caller);
        return ResponseEntity.ok(ApiResponse.success("Hiring consensus recorded successfully", dto));
    }

    @GetMapping("/workspaces/{workspaceId}/consensus-history")
    public ResponseEntity<ApiResponse<List<ConsensusHistoryDto>>> getConsensusHistory(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<ConsensusHistoryDto> history = calibrationService.getConsensusHistory(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Consensus history retrieved", history));
    }

    // =========================================================================
    // 6. DECISION READINESS & MODULE 24 FORMAL DECISION SUBMISSION
    // =========================================================================

    @GetMapping("/workspaces/{workspaceId}/readiness")
    public ResponseEntity<ApiResponse<DecisionReadinessDto>> validateDecisionReadiness(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        DecisionReadinessDto readiness = calibrationService.validateDecisionReadiness(companyId, workspaceId, caller);
        return ResponseEntity.ok(ApiResponse.success("Decision readiness evaluated", readiness));
    }

    @PostMapping("/workspaces/{workspaceId}/official-decision")
    public ResponseEntity<ApiResponse<HiringDecisionDto>> initiateOfficialDecision(
            @RequestParam Long companyId,
            @PathVariable Long workspaceId,
            @Valid @RequestBody HiringDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        HiringDecisionDto decision = calibrationService.initiateOfficialDecision(companyId, workspaceId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Official hiring decision submitted successfully via Module 24", decision));
    }
}
