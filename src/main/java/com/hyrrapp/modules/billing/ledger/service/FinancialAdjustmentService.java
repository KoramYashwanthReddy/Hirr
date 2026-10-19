package com.hyrrapp.modules.billing.ledger.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.billing.dto.ledger.FinancialAdjustmentApprovalDto;
import com.hyrrapp.modules.billing.dto.ledger.FinancialAdjustmentRequestDto;
import com.hyrrapp.modules.billing.dto.ledger.FinancialAdjustmentResponseDto;
import com.hyrrapp.modules.billing.entity.FinancialAdjustmentStatus;

public interface FinancialAdjustmentService {

    FinancialAdjustmentResponseDto requestAdjustment(FinancialAdjustmentRequestDto request, String actor);

    FinancialAdjustmentResponseDto approveAdjustment(Long adjustmentId, FinancialAdjustmentApprovalDto approval, String actor);

    FinancialAdjustmentResponseDto reverseAdjustment(Long adjustmentId, String reason, String actor);

    PageResponse<FinancialAdjustmentResponseDto> listAdjustments(FinancialAdjustmentStatus status, int page, int size);

    FinancialAdjustmentResponseDto getAdjustment(Long adjustmentId);
}
