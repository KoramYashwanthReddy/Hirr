package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.DuplicateInvestigationStatus;
import com.hyrrapp.modules.company.entity.DuplicateMatchConfidence;
import com.hyrrapp.modules.company.service.CompanyDuplicateDetectionEngine;
import com.hyrrapp.modules.company.service.DuplicateInvestigationService;
import com.hyrrapp.modules.company.service.IdempotencyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Optional;

@Slf4j
@RestController
@RequestMapping
@RequiredArgsConstructor
public class CompanyDuplicateController {

    private final CompanyDuplicateDetectionEngine duplicateEngine;
    private final DuplicateInvestigationService investigationService;
    private final IdempotencyService idempotencyService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    /**
     * Pre-submission duplicate check for company registration and verification stages.
     * Sanitizes output to prevent enumeration of third-party company confidential records.
     */
    @PostMapping({"/api/v1/company-verification/check-duplicates", "/api/company/register/check-duplicates"})
    public ResponseEntity<ApiResponse<CompanyDuplicateCheckResponse>> checkDuplicates(
            @Valid @RequestBody CompanyDuplicateCheckRequest request,
            Authentication authentication) {

        Long excludeCompanyId = request.getExcludeCompanyId();
        String currentUserEmail = authentication != null ? authentication.getName() : null;

        CompanyDuplicateDetectionEngine.DetectionResult result = duplicateEngine.evaluateCandidate(
                request.getCompanyName(),
                request.getDomain(),
                request.getWebsite(),
                request.getRegistrationNumber(),
                request.getTaxId(),
                request.getCountry(),
                request.getAddress(),
                excludeCompanyId,
                request.getDocumentChecksums()
        );

        String safeExistingCaseNumber = null;
        if (currentUserEmail != null && result.getMatchedCase() != null) {
            User currentUser = userRepository.findByEmail(currentUserEmail.trim().toLowerCase()).orElse(null);
            if (currentUser != null && result.getMatchedCase().getOwnerUser() != null
                    && result.getMatchedCase().getOwnerUser().getId().equals(currentUser.getId())) {
                // If it belongs to the authenticated user, safely reveal their own case number
                safeExistingCaseNumber = result.getMatchedCase().getCaseNumber();
            }
        }

        CompanyDuplicateCheckResponse response = CompanyDuplicateCheckResponse.builder()
                .hasConflict(!result.isCanProceed())
                .matchConfidence(result.getConfidence())
                .duplicateCheckStatus(result.getLegacyStatus())
                .matchScore(result.getMatchScore())
                .matchedField(result.getMatchedField())
                .safeWarningMessage(result.getSafeWarningMessage())
                .canProceed(result.isCanProceed())
                .existingCaseNumber(safeExistingCaseNumber)
                .matchReasons(currentUserEmail != null ? result.getMatchReasons() : null)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Duplicate check evaluated", response));
    }

    /**
     * Reviewer queue for inspecting flagged duplicate cases.
     */
    @GetMapping({"/api/admin/verifications/duplicates", "/api/super-admin/verifications/duplicates"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
    public ResponseEntity<ApiResponse<Page<DuplicateInvestigationSummaryDto>>> getDuplicateInvestigations(
            @RequestParam(required = false) DuplicateInvestigationStatus status,
            @RequestParam(required = false) DuplicateMatchConfidence confidence,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, size));
        Page<DuplicateInvestigationSummaryDto> results = investigationService.getInvestigations(status, confidence, pageable);
        return ResponseEntity.ok(ApiResponse.success("Duplicate investigations retrieved", results));
    }

    /**
     * Reviewer detail view for authorized company comparison and evidence inspection.
     */
    @GetMapping({"/api/admin/verifications/duplicates/{id}", "/api/super-admin/verifications/duplicates/{id}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
    public ResponseEntity<ApiResponse<DuplicateInvestigationDetailDto>> getInvestigationDetails(
            @PathVariable Long id,
            Authentication authentication) {

        DuplicateInvestigationDetailDto detail = investigationService.getInvestigationDetails(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Duplicate investigation details retrieved", detail));
    }

    /**
     * Reviewer decision recording with transition validation, idempotency, and audit logging.
     */
    @PostMapping({"/api/admin/verifications/duplicates/{id}/resolve", "/api/super-admin/verifications/duplicates/{id}/resolve"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') or hasAuthority('verification.conflict.resolve')")
    public ResponseEntity<ApiResponse<DuplicateResolutionResponse>> resolveInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody DuplicateResolutionRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {

        String actorEmail = authentication.getName();
        String opType = "DUPLICATE_RESOLUTION";

        // Check Idempotency
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<IdempotencyService.IdempotencyExecutionResult> cached = idempotencyService
                    .startOrCheckOperation(idempotencyKey, opType, actorEmail, request);
            if (cached.isPresent()) {
                try {
                    DuplicateResolutionResponse cachedRes = objectMapper
                            .readValue(cached.get().getResponsePayload(), DuplicateResolutionResponse.class);
                    return ResponseEntity.status(cached.get().getStatusCode())
                            .body(ApiResponse.success("Duplicate investigation resolution retrieved (idempotent replay)", cachedRes));
                } catch (Exception ignored) {}
            }
        }

        try {
            DuplicateResolutionResponse response = investigationService.resolveInvestigation(id, request, actorEmail);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.completeOperation(idempotencyKey, opType, actorEmail, response, 200, String.valueOf(id));
            }

            return ResponseEntity.ok(ApiResponse.success("Investigation resolution recorded successfully", response));
        } catch (Exception ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, opType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
    }

    /**
     * Assign reviewer to duplicate investigation.
     */
    @PostMapping({"/api/admin/verifications/duplicates/{id}/assign", "/api/super-admin/verifications/duplicates/{id}/assign"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<DuplicateInvestigationDetailDto>> assignReviewer(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            Authentication authentication) {

        String reviewerEmail = request.get("reviewerEmail");
        DuplicateInvestigationDetailDto detail = investigationService.assignReviewer(id, reviewerEmail, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Reviewer assigned to investigation", detail));
    }
}
