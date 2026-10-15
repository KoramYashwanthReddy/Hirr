package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationBulkItemStatus;
import com.hyrrapp.modules.company.service.VerificationBulkActionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/company-verification/bulk-actions", "/api/admin/verifications/bulk-actions"})
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class VerificationBulkActionController {

    private final VerificationBulkActionService bulkActionService;

    @PostMapping
    public ResponseEntity<ApiResponse<BulkOperationResponse>> executeBulkAction(
            @Valid @RequestBody BulkActionRequest request,
            Authentication authentication) {
        BulkOperationResponse response = bulkActionService.executeBulkAction(request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification bulk operation executed successfully", response));
    }

    @GetMapping("/{operationId}")
    public ResponseEntity<ApiResponse<BulkOperationResponse>> getBulkOperation(
            @PathVariable String operationId,
            Authentication authentication) {
        BulkOperationResponse response = bulkActionService.getBulkOperation(operationId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Bulk operation retrieved successfully", response));
    }

    @GetMapping("/{operationId}/results")
    public ResponseEntity<ApiResponse<PageResponse<BulkItemResultDto>>> getBulkOperationResults(
            @PathVariable String operationId,
            @RequestParam(required = false) VerificationBulkItemStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        PageResponse<BulkItemResultDto> response = bulkActionService.getBulkOperationResults(
                operationId, status, pageable, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Bulk operation results retrieved", response));
    }

    @PostMapping("/{operationId}/retry")
    public ResponseEntity<ApiResponse<BulkOperationResponse>> retryFailedItems(
            @PathVariable String operationId,
            Authentication authentication) {
        BulkOperationResponse response = bulkActionService.retryFailedItems(operationId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Retry of eligible failed items executed successfully", response));
    }

    @GetMapping("/reviewers")
    public ResponseEntity<ApiResponse<List<ReviewerSummaryDto>>> getEligibleReviewers(Authentication authentication) {
        List<ReviewerSummaryDto> reviewers = bulkActionService.getEligibleReviewers(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Eligible reviewers retrieved successfully", reviewers));
    }

    @PostMapping("/export")
    public ResponseEntity<byte[]> exportCases(
            @RequestBody(required = false) BulkExportRequest request,
            Authentication authentication) {
        byte[] csvData = bulkActionService.exportCases(request, authentication.getName());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"verification_cases_export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvData);
    }
}
