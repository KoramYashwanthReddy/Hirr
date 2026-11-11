package com.hyrrapp.modules.referral.credits.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.credits.dto.PreviewResumeCreditOperationRequest;
import com.hyrrapp.modules.referral.credits.dto.ResumeCreditOperationPreviewDto;
import com.hyrrapp.modules.referral.credits.dto.ResumeCreditOperationResultDto;
import com.hyrrapp.modules.referral.credits.dto.SubmitResumeCreditOperationRequest;
import com.hyrrapp.modules.referral.credits.service.HirrCreditResumeOperationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/credit-resume-operations")
@RequiredArgsConstructor
public class HirrCreditResumeOperationController {

    private final HirrCreditResumeOperationService resumeOperationService;

    @PostMapping("/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeCreditOperationPreviewDto>> previewOperation(
            @RequestBody PreviewResumeCreditOperationRequest request,
            Authentication authentication
    ) {
        ResumeCreditOperationPreviewDto preview = resumeOperationService.previewOperation(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence operation preview evaluated", preview));
    }

    @PostMapping("/execute")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeCreditOperationResultDto>> executeOperation(
            @Valid @RequestBody SubmitResumeCreditOperationRequest request,
            Authentication authentication
    ) {
        ResumeCreditOperationResultDto result = resumeOperationService.executeOperation(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence operation processed", result));
    }

    @GetMapping("/{operationReference}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeCreditOperationResultDto>> getOperationStatus(
            @PathVariable String operationReference,
            Authentication authentication
    ) {
        ResumeCreditOperationResultDto result = resumeOperationService.getOperationStatus(operationReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence operation status retrieved", result));
    }

    @GetMapping("/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ResumeCreditOperationResultDto>>> listOperations(
            @RequestParam(required = false) Long documentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication
    ) {
        Page<ResumeCreditOperationResultDto> history = resumeOperationService.listOperations(
                documentId, PageRequest.of(page, Math.min(size, 100)), authentication
        );
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence operation history retrieved", history));
    }

    @PostMapping("/{operationReference}/reconcile")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ResumeCreditOperationResultDto>> retryOrReconcileOperation(
            @PathVariable String operationReference,
            Authentication authentication
    ) {
        ResumeCreditOperationResultDto result = resumeOperationService.retryOrReconcileOperation(operationReference, authentication);
        return ResponseEntity.ok(ApiResponse.success("Resume intelligence operation reconciled", result));
    }
}

