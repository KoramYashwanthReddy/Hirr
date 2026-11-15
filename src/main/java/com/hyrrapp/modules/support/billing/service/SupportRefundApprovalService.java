package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.RefundApprovalPolicyDto;
import com.hyrrapp.modules.support.billing.dto.RefundApprovalResponse;
import com.hyrrapp.modules.support.billing.dto.SubmitRefundApprovalRequest;

import java.util.List;

public interface SupportRefundApprovalService {
    RefundApprovalResponse submitApproval(Long refundRequestId, SubmitRefundApprovalRequest request, UserPrincipal principal);
    List<RefundApprovalResponse> getApprovalsForRequest(Long refundRequestId, UserPrincipal principal);
    List<RefundApprovalPolicyDto> getApprovalPolicies(UserPrincipal principal);
}
