package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service contract for Module 90: Administrative Separation of Duties & Dual-Control Approvals.
 */
public interface PrivilegedActionApprovalService {

    PrivilegedActionApprovalRequestDto submitRequest(Authentication auth, SubmitPrivilegedActionRequest request);

    PrivilegedActionApprovalRequestDto approveRequest(Authentication auth, String requestReference, DecisionRequest decision, String clientIp, String userAgent);

    PrivilegedActionApprovalRequestDto rejectRequest(Authentication auth, String requestReference, DecisionRequest decision, String clientIp, String userAgent);

    PrivilegedActionApprovalRequestDto cancelRequest(Authentication auth, String requestReference, String cancellationReason, String clientIp, String userAgent);

    ExecutePrivilegedActionResultDto executeApprovedAction(Authentication auth, String requestReference, String clientIp, String userAgent);

    PrivilegedActionDetailDto getRequestDetail(Authentication auth, String requestReference);

    Page<PrivilegedActionApprovalRequestDto> searchRequests(Authentication auth, ApprovalSearchFilter filter, Pageable pageable);

    ApprovalOverviewMetricsDto getOverviewMetrics(Authentication auth, Long companyId);
}

