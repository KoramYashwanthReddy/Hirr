package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.ExecuteRefundRequestDto;
import com.hyrrapp.modules.support.billing.dto.RefundExecutionResultDto;

public interface SupportRefundExecutionService {
    RefundExecutionResultDto executeRefund(Long refundRequestId, ExecuteRefundRequestDto dto, UserPrincipal principal);
}
