package com.hyrrapp.modules.user.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.lifecycle.*;
import com.hyrrapp.modules.user.service.UserDataLifecycleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/profile", "/api/v1/profile"})
@RequiredArgsConstructor
public class UserDataLifecycleController {

    private final UserDataLifecycleService dataLifecycleService;

    // =========================================================================
    // 1. CONSENT MANAGEMENT
    // =========================================================================

    @GetMapping("/consents")
    public ResponseEntity<ApiResponse<List<ConsentPreferenceDto>>> getMyConsents(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        List<ConsentPreferenceDto> consents = dataLifecycleService.getConsents(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Consent preferences retrieved successfully", consents));
    }

    @PutMapping("/consents")
    public ResponseEntity<ApiResponse<List<ConsentPreferenceDto>>> updateMyConsents(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateConsentRequest request,
            HttpServletRequest servletRequest) {
        ensureAuthenticated(principal);
        String ipAddress = servletRequest.getRemoteAddr();
        String userAgent = servletRequest.getHeader("User-Agent");
        List<ConsentPreferenceDto> updated = dataLifecycleService.updateConsents(principal.getId(), request, ipAddress, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Consent preferences updated successfully", updated));
    }

    @GetMapping("/consents/history")
    public ResponseEntity<ApiResponse<List<ConsentHistoryDto>>> getMyConsentHistory(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        List<ConsentHistoryDto> history = dataLifecycleService.getConsentHistory(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Consent history retrieved successfully", history));
    }

    // =========================================================================
    // 2. DATA INVENTORY
    // =========================================================================

    @GetMapping("/data-inventory")
    public ResponseEntity<ApiResponse<DataInventoryDto.InventoryListResponse>> getDataInventory(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        DataInventoryDto.InventoryListResponse inventory = dataLifecycleService.getDataInventory(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Data inventory categories retrieved successfully", inventory));
    }

    // =========================================================================
    // 3. PERSONAL DATA ACCESS AND EXPORT
    // =========================================================================

    @PostMapping("/data-export")
    public ResponseEntity<ApiResponse<DataExportRequestDto>> requestDataExport(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        DataExportRequestDto exportDto = dataLifecycleService.requestDataExport(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Personal data export created successfully", exportDto));
    }

    @GetMapping("/data-export/{exportId}")
    public ResponseEntity<ApiResponse<DataExportRequestDto>> getExportStatus(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long exportId) {
        ensureAuthenticated(principal);
        DataExportRequestDto status = dataLifecycleService.getDataExportStatus(principal.getId(), exportId);
        return ResponseEntity.ok(ApiResponse.success("Export status retrieved successfully", status));
    }

    @GetMapping("/data-export/download")
    public ResponseEntity<byte[]> downloadDataExport(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam String token) {
        ensureAuthenticated(principal);
        byte[] payload = dataLifecycleService.downloadDataExport(principal.getId(), token);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setContentDispositionFormData("attachment", "hirrapp_personal_data_export_" + principal.getId() + ".json");
        headers.setContentLength(payload.length);

        return ResponseEntity.ok()
                .headers(headers)
                .body(payload);
    }

    @GetMapping("/data-export")
    public ResponseEntity<ApiResponse<List<DataExportRequestDto>>> getUserExports(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        List<DataExportRequestDto> list = dataLifecycleService.getUserDataExports(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Data export requests retrieved successfully", list));
    }

    // =========================================================================
    // 4. ACCOUNT DELETION LIFECYCLE
    // =========================================================================

    @PostMapping("/deletion-requests")
    public ResponseEntity<ApiResponse<DeletionRequestDto>> requestAccountDeletion(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody(required = false) CreateDeletionRequest request) {
        ensureAuthenticated(principal);
        CreateDeletionRequest safeReq = request != null ? request : new CreateDeletionRequest();
        DeletionRequestDto deletion = dataLifecycleService.requestAccountDeletion(principal.getId(), safeReq);
        return ResponseEntity.ok(ApiResponse.success("Account deletion request processed", deletion));
    }

    @GetMapping("/deletion-requests")
    public ResponseEntity<ApiResponse<DeletionRequestDto>> getDeletionStatus(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        DeletionRequestDto status = dataLifecycleService.getDeletionStatus(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Account deletion status retrieved successfully", status));
    }

    @PostMapping("/deletion-requests/cancel")
    public ResponseEntity<ApiResponse<DeletionRequestDto>> cancelDeletionRequest(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        DeletionRequestDto cancelled = dataLifecycleService.cancelDeletionRequest(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Account deletion request cancelled successfully", cancelled));
    }

    @DeleteMapping("/deletion-requests")
    public ResponseEntity<ApiResponse<DeletionRequestDto>> cancelDeletionRequestViaDelete(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        DeletionRequestDto cancelled = dataLifecycleService.cancelDeletionRequest(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Account deletion request cancelled successfully", cancelled));
    }

    // =========================================================================
    // 5. PERSONAL DATA CORRECTION
    // =========================================================================

    @PostMapping("/correction-requests")
    public ResponseEntity<ApiResponse<CorrectionRequestDto>> submitCorrectionRequest(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateCorrectionRequest request) {
        ensureAuthenticated(principal);
        CorrectionRequestDto correction = dataLifecycleService.submitCorrectionRequest(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Personal data correction request submitted successfully", correction));
    }

    @GetMapping("/correction-requests")
    public ResponseEntity<ApiResponse<List<CorrectionRequestDto>>> getUserCorrectionRequests(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        List<CorrectionRequestDto> list = dataLifecycleService.getUserCorrectionRequests(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Correction requests retrieved successfully", list));
    }

    // =========================================================================
    // 6. UNIFIED PRIVACY REQUESTS
    // =========================================================================

    @GetMapping("/privacy-requests")
    public ResponseEntity<ApiResponse<List<PrivacyRequestSummaryDto>>> getAllPrivacyRequests(
            @AuthenticationPrincipal UserPrincipal principal) {
        ensureAuthenticated(principal);
        List<PrivacyRequestSummaryDto> requests = dataLifecycleService.getAllPrivacyRequests(principal.getId());
        return ResponseEntity.ok(ApiResponse.success("Privacy requests history retrieved successfully", requests));
    }

    private void ensureAuthenticated(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required to perform this privacy operation");
        }
    }
}
