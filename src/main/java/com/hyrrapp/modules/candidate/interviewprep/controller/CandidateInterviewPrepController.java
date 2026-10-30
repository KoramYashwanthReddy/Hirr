package com.hyrrapp.modules.candidate.interviewprep.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.interviewprep.dto.*;
import com.hyrrapp.modules.candidate.interviewprep.entity.PracticeCategory;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepPlanStatus;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceCategory;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceType;
import com.hyrrapp.modules.candidate.interviewprep.service.CandidateInterviewPrepService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates/interview-prep")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class CandidateInterviewPrepController {

    private final CandidateInterviewPrepService prepService;
    private final UserRepository userRepository;

    private User resolveUser(UserPrincipal principal) {
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found: " + principal.getId()));
    }

    // =========================================================================
    // Dashboard & Entitlements
    // =========================================================================

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<PrepDashboardDto>> getDashboard(@AuthenticationPrincipal UserPrincipal principal) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Interview prep dashboard retrieved", prepService.getDashboard(user)));
    }

    @GetMapping("/entitlements")
    public ResponseEntity<ApiResponse<PrepEntitlementDto>> getEntitlements(@AuthenticationPrincipal UserPrincipal principal) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Prep entitlements retrieved", prepService.getEntitlements(user)));
    }

    // =========================================================================
    // Prep Plans
    // =========================================================================

    @GetMapping("/plans")
    public ResponseEntity<ApiResponse<Page<PrepPlanDto>>> listPlans(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) PrepPlanStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        User user = resolveUser(principal);
        Page<PrepPlanDto> result = prepService.listPlans(user, status, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return ResponseEntity.ok(ApiResponse.success("Preparation plans retrieved", result));
    }

    @PostMapping("/plans")
    public ResponseEntity<ApiResponse<PrepPlanDto>> createPlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePrepPlanRequest request
    ) {
        User user = resolveUser(principal);
        PrepPlanDto plan = prepService.createPlan(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Preparation plan created", plan));
    }

    @GetMapping("/plans/{id}")
    public ResponseEntity<ApiResponse<PrepPlanDto>> getPlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Preparation plan details retrieved", prepService.getPlan(user, id)));
    }

    @PutMapping("/plans/{id}")
    public ResponseEntity<ApiResponse<PrepPlanDto>> updatePlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody UpdatePrepPlanRequest request
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Preparation plan updated", prepService.updatePlan(user, id, request)));
    }

    @PatchMapping("/plans/{id}/complete")
    public ResponseEntity<ApiResponse<PrepPlanDto>> completePlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean completed
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success(
                completed ? "Plan marked as completed" : "Plan reopened",
                prepService.completePlan(user, id, completed)
        ));
    }

    @PostMapping("/plans/{id}/duplicate")
    public ResponseEntity<ApiResponse<PrepPlanDto>> duplicatePlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Plan duplicated successfully", prepService.duplicatePlan(user, id)));
    }

    @DeleteMapping("/plans/{id}")
    public ResponseEntity<ApiResponse<Void>> deletePlan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        User user = resolveUser(principal);
        prepService.deletePlan(user, id);
        return ResponseEntity.ok(ApiResponse.success("Preparation plan deleted", null));
    }

    // =========================================================================
    // Checklist Items
    // =========================================================================

    @PostMapping("/plans/{planId}/items")
    public ResponseEntity<ApiResponse<PrepChecklistItemDto>> addChecklistItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long planId,
            @Valid @RequestBody CreateChecklistItemRequest request
    ) {
        User user = resolveUser(principal);
        PrepChecklistItemDto item = prepService.addChecklistItem(user, planId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Checklist item added", item));
    }

    @PutMapping("/items/{itemId}")
    public ResponseEntity<ApiResponse<PrepChecklistItemDto>> updateChecklistItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateChecklistItemRequest request
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Checklist item updated", prepService.updateChecklistItem(user, itemId, request)));
    }

    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<ApiResponse<Void>> deleteChecklistItem(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long itemId
    ) {
        User user = resolveUser(principal);
        prepService.deleteChecklistItem(user, itemId);
        return ResponseEntity.ok(ApiResponse.success("Checklist item deleted", null));
    }

    // =========================================================================
    // Resource Library & Bookmarks
    // =========================================================================

    @GetMapping("/resources")
    public ResponseEntity<ApiResponse<Page<PrepResourceDto>>> listResources(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) PrepResourceCategory category,
            @RequestParam(required = false) PrepResourceType resourceType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size
    ) {
        User user = resolveUser(principal);
        Page<PrepResourceDto> result = prepService.listResources(user, category, resourceType, search, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success("Interview resources retrieved", result));
    }

    @PostMapping("/resources/{resourceId}/bookmark")
    public ResponseEntity<ApiResponse<Void>> bookmarkResource(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long resourceId,
            @RequestParam(defaultValue = "true") boolean bookmark
    ) {
        User user = resolveUser(principal);
        prepService.bookmarkResource(user, resourceId, bookmark);
        return ResponseEntity.ok(ApiResponse.success(bookmark ? "Resource bookmarked" : "Bookmark removed", null));
    }

    // =========================================================================
    // Practice Session Tracker
    // =========================================================================

    @PostMapping("/practice-sessions")
    public ResponseEntity<ApiResponse<PracticeSessionDto>> logPracticeSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody LogPracticeSessionRequest request
    ) {
        User user = resolveUser(principal);
        PracticeSessionDto session = prepService.logPracticeSession(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Practice session logged", session));
    }

    @GetMapping("/practice-sessions")
    public ResponseEntity<ApiResponse<Page<PracticeSessionDto>>> listPracticeSessions(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) PracticeCategory category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        User user = resolveUser(principal);
        Page<PracticeSessionDto> result = prepService.listPracticeSessions(user, category, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "sessionDate")));
        return ResponseEntity.ok(ApiResponse.success("Practice sessions retrieved", result));
    }

    @GetMapping("/practice-sessions/summary")
    public ResponseEntity<ApiResponse<PracticeHistorySummaryDto>> getPracticeSummary(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Practice history summary retrieved", prepService.getPracticeHistorySummary(user)));
    }

    @DeleteMapping("/practice-sessions/{id}")
    public ResponseEntity<ApiResponse<Void>> deletePracticeSession(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        User user = resolveUser(principal);
        prepService.deletePracticeSession(user, id);
        return ResponseEntity.ok(ApiResponse.success("Practice session deleted", null));
    }

    // =========================================================================
    // Private Notes
    // =========================================================================

    @GetMapping("/notes")
    public ResponseEntity<ApiResponse<List<PrivateNoteDto>>> listNotes(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) Long planId,
            @RequestParam(required = false) Long interviewId,
            @RequestParam(required = false) Long applicationId
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Private notes retrieved", prepService.listNotes(user, planId, interviewId, applicationId)));
    }

    @PostMapping("/notes")
    public ResponseEntity<ApiResponse<PrivateNoteDto>> createNote(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreatePrivateNoteRequest request
    ) {
        User user = resolveUser(principal);
        PrivateNoteDto note = prepService.createNote(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Private note created", note));
    }

    @PutMapping("/notes/{id}")
    public ResponseEntity<ApiResponse<PrivateNoteDto>> updateNote(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody CreatePrivateNoteRequest request
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Private note updated", prepService.updateNote(user, id, request)));
    }

    @DeleteMapping("/notes/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteNote(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        User user = resolveUser(principal);
        prepService.deleteNote(user, id);
        return ResponseEntity.ok(ApiResponse.success("Private note deleted", null));
    }

    // =========================================================================
    // Preparation Templates
    // =========================================================================

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<List<PrepTemplateDto>>> listTemplates(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        User user = resolveUser(principal);
        return ResponseEntity.ok(ApiResponse.success("Preparation templates retrieved", prepService.listTemplates(user)));
    }

    @PostMapping("/templates/apply")
    public ResponseEntity<ApiResponse<PrepPlanDto>> applyTemplate(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ApplyTemplateRequest request
    ) {
        User user = resolveUser(principal);
        PrepPlanDto plan = prepService.applyTemplate(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Template applied to new preparation plan", plan));
    }
}
