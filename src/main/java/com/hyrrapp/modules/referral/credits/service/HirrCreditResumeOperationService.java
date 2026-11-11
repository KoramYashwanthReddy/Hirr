package com.hyrrapp.modules.referral.credits.service;

import com.hyrrapp.modules.referral.credits.dto.PreviewResumeCreditOperationRequest;
import com.hyrrapp.modules.referral.credits.dto.ResumeCreditOperationPreviewDto;
import com.hyrrapp.modules.referral.credits.dto.ResumeCreditOperationResultDto;
import com.hyrrapp.modules.referral.credits.dto.SubmitResumeCreditOperationRequest;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface HirrCreditResumeOperationService {

    /**
     * Read-only preview of a resume intelligence or profile enrichment operation,
     * evaluating included subscription quota, active add-on entitlements, and Module 65 credit pricing.
     */
    ResumeCreditOperationPreviewDto previewOperation(
            PreviewResumeCreditOperationRequest request,
            Authentication authentication
    );

    /**
     * Authorizes, reserves quota or Hirr Credits, and executes or enqueues a supported
     * resume intelligence or profile enrichment operation idempotently.
     */
    ResumeCreditOperationResultDto executeOperation(
            SubmitResumeCreditOperationRequest request,
            Authentication authentication
    );

    /**
     * Retrieves and reconciles the status of a resume operation without re-charging or starting duplicate work.
     */
    ResumeCreditOperationResultDto getOperationStatus(
            String operationReference,
            Authentication authentication
    );

    /**
     * Lists resume credit/quota operations for the authenticated user.
     */
    Page<ResumeCreditOperationResultDto> listOperations(
            Long documentId,
            Pageable pageable,
            Authentication authentication
    );

    /**
     * Safely reconciles or retries an interrupted or failed resume operation without duplicate billing.
     */
    ResumeCreditOperationResultDto retryOrReconcileOperation(
            String operationReference,
            Authentication authentication
    );

    /**
     * Finalizes or releases credit reservations when an asynchronous resume processing job reaches
     * a terminal state (COMPLETED, FAILED, CANCELLED).
     */
    void handleProcessingJobOutcome(
            String jobKey,
            ProcessingJobStatus newStatus,
            String errorMessage
    );
}

