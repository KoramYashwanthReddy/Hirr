package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationBulkItemStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface VerificationBulkActionService {

    BulkOperationResponse executeBulkAction(BulkActionRequest request, String adminEmail);

    BulkOperationResponse getBulkOperation(String operationId, String adminEmail);

    PageResponse<BulkItemResultDto> getBulkOperationResults(String operationId, VerificationBulkItemStatus statusFilter, Pageable pageable, String adminEmail);

    BulkOperationResponse retryFailedItems(String operationId, String adminEmail);

    List<ReviewerSummaryDto> getEligibleReviewers(String adminEmail);

    byte[] exportCases(BulkExportRequest request, String adminEmail);
}
