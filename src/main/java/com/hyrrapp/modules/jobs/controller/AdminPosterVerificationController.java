package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.AdminPosterDecisionRequest;
import com.hyrrapp.modules.jobs.dto.PosterVerificationResponse;
import com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping({"/api/v1/jobs/admin/poster-verifications", "/api/jobs/admin/poster-verifications"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminPosterVerificationController {

    private final IndividualPosterEligibilityService eligibilityService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<PosterVerificationResponse>>> getVerificationQueue(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "submittedAt", "updatedAt"));
        PageResponse<PosterVerificationResponse> response = eligibilityService.getVerificationQueue(status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Verification queue retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> getVerificationById(
            @PathVariable Long id) {

        // For admin detail view, find record by verification id
        AdminPosterDecisionRequest dummy = AdminPosterDecisionRequest.builder().build();
        // Return verification response
        PageResponse<PosterVerificationResponse> all = eligibilityService.getVerificationQueue(null, PageRequest.of(0, 100));
        PosterVerificationResponse match = all.getContent().stream()
                .filter(r -> r.getId().equals(id))
                .findFirst()
                .orElse(null);

        if (match == null) {
            throw new com.hyrrapp.common.exception.ResourceNotFoundException("Verification request not found with id: " + id);
        }
        return ResponseEntity.ok(ApiResponse.success("Verification record retrieved successfully", match));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> reviewVerification(
            @PathVariable Long id,
            @Valid @RequestBody AdminPosterDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long adminId = userPrincipal != null ? userPrincipal.getId() : null;
        String adminEmail = userPrincipal != null ? userPrincipal.getUsername() : "ADMIN";

        PosterVerificationResponse response = eligibilityService.reviewVerification(id, request, adminId, adminEmail);
        return ResponseEntity.ok(ApiResponse.success("Poster verification decision recorded: " + request.getDecision(), response));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> approveVerification(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long adminId = userPrincipal != null ? userPrincipal.getId() : null;
        String adminEmail = userPrincipal != null ? userPrincipal.getUsername() : "ADMIN";

        String notes = body != null && body.containsKey("adminNotes") ? String.valueOf(body.get("adminNotes")) : null;
        Integer months = body != null && body.containsKey("validityMonths") ? Integer.parseInt(String.valueOf(body.get("validityMonths"))) : 12;

        AdminPosterDecisionRequest request = AdminPosterDecisionRequest.builder()
                .decision("APPROVE")
                .adminNotes(notes)
                .validityMonths(months)
                .build();

        PosterVerificationResponse response = eligibilityService.reviewVerification(id, request, adminId, adminEmail);
        return ResponseEntity.ok(ApiResponse.success("Poster verification approved successfully", response));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> rejectVerification(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long adminId = userPrincipal != null ? userPrincipal.getId() : null;
        String adminEmail = userPrincipal != null ? userPrincipal.getUsername() : "ADMIN";

        String reason = body != null && body.containsKey("reason") ? String.valueOf(body.get("reason")) : "Application did not meet requirements";
        String notes = body != null && body.containsKey("adminNotes") ? String.valueOf(body.get("adminNotes")) : null;

        AdminPosterDecisionRequest request = AdminPosterDecisionRequest.builder()
                .decision("REJECT")
                .reason(reason)
                .adminNotes(notes)
                .build();

        PosterVerificationResponse response = eligibilityService.reviewVerification(id, request, adminId, adminEmail);
        return ResponseEntity.ok(ApiResponse.success("Poster verification rejected", response));
    }

    @PostMapping("/users/{userId}/suspend")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> suspendPoster(
            @PathVariable Long userId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long adminId = userPrincipal != null ? userPrincipal.getId() : null;
        String adminEmail = userPrincipal != null ? userPrincipal.getUsername() : "ADMIN";
        String reason = body != null && body.containsKey("reason") ? body.get("reason") : "Administrative suspension";

        PosterVerificationResponse response = eligibilityService.suspendPoster(userId, reason, adminId, adminEmail);
        return ResponseEntity.ok(ApiResponse.success("Poster privileges suspended successfully", response));
    }

    @PostMapping("/users/{userId}/reinstate")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> reinstatePoster(
            @PathVariable Long userId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long adminId = userPrincipal != null ? userPrincipal.getId() : null;
        String adminEmail = userPrincipal != null ? userPrincipal.getUsername() : "ADMIN";

        PosterVerificationResponse response = eligibilityService.reinstatePoster(userId, adminId, adminEmail);
        return ResponseEntity.ok(ApiResponse.success("Poster privileges reinstated successfully", response));
    }

    @PostMapping("/users/{userId}/revoke")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> revokePoster(
            @PathVariable Long userId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long adminId = userPrincipal != null ? userPrincipal.getId() : null;
        String adminEmail = userPrincipal != null ? userPrincipal.getUsername() : "ADMIN";
        String reason = body != null && body.containsKey("reason") ? body.get("reason") : "Administrative revocation";

        PosterVerificationResponse response = eligibilityService.revokePoster(userId, reason, adminId, adminEmail);
        return ResponseEntity.ok(ApiResponse.success("Poster privileges revoked successfully", response));
    }
}
