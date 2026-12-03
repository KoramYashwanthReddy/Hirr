package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto.*;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionScope;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.service.PrivilegedActionApprovalService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * Super Admin Controller for Module 90:
 * Administrative Separation of Duties, Dual-Control Approvals & Privileged Action Governance.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/superadmin/governance/dual-control")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_SYSTEM_ADMIN') or hasAuthority('PRIVILEGED_GOVERNANCE_READ')")
public class SuperAdminDualControlApprovalController {

    private final PrivilegedActionApprovalService approvalService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ApprovalOverviewMetricsDto>> getOverview(
            @RequestParam(required = false) Long companyId,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get dual-control overview metrics companyId={}", companyId);
        ApprovalOverviewMetricsDto metrics = approvalService.getOverviewMetrics(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Dual-control overview metrics retrieved", metrics));
    }

    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> submitRequest(
            @Valid @RequestBody SubmitPrivilegedActionRequest request,
            Authentication authentication
    ) {
        log.info("SuperAdmin submit privileged action request type={}", request.getActionType());
        PrivilegedActionApprovalRequestDto result = approvalService.submitRequest(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Privileged action submitted for dual-control approval", result));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<Page<PrivilegedActionApprovalRequestDto>>> searchRequests(
            @RequestParam(required = false) PrivilegedActionType actionType,
            @RequestParam(required = false) ApprovalRequestStatus status,
            @RequestParam(required = false) PrivilegedActionScope scope,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long requesterUserId,
            @RequestParam(required = false) Long approverUserId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        ApprovalSearchFilter filter = ApprovalSearchFilter.builder()
                .actionType(actionType)
                .status(status)
                .scope(scope)
                .companyId(companyId)
                .requesterUserId(requesterUserId)
                .approverUserId(approverUserId)
                .search(search)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        Page<PrivilegedActionApprovalRequestDto> page = approvalService.searchRequests(authentication, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Approval requests retrieved successfully", page));
    }

    @GetMapping("/requests/{requestReference}")
    public ResponseEntity<ApiResponse<PrivilegedActionDetailDto>> getRequestDetail(
            @PathVariable String requestReference,
            Authentication authentication
    ) {
        log.debug("SuperAdmin get approval request detail ref={}", requestReference);
        PrivilegedActionDetailDto detail = approvalService.getRequestDetail(authentication, requestReference);
        return ResponseEntity.ok(ApiResponse.success("Approval request detail retrieved", detail));
    }

    @PostMapping("/requests/{requestReference}/approve")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> approveRequest(
            @PathVariable String requestReference,
            @Valid @RequestBody DecisionRequest decision,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("SuperAdmin approve request ref={}", requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        PrivilegedActionApprovalRequestDto result = approvalService.approveRequest(
                authentication, requestReference, decision, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Privileged action request approved successfully", result));
    }

    @PostMapping("/requests/{requestReference}/reject")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> rejectRequest(
            @PathVariable String requestReference,
            @Valid @RequestBody DecisionRequest decision,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("SuperAdmin reject request ref={}", requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        PrivilegedActionApprovalRequestDto result = approvalService.rejectRequest(
                authentication, requestReference, decision, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Privileged action request rejected successfully", result));
    }

    @PostMapping("/requests/{requestReference}/cancel")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> cancelRequest(
            @PathVariable String requestReference,
            @RequestParam(required = false, defaultValue = "Cancelled by user") String reason,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("SuperAdmin cancel request ref={}", requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        PrivilegedActionApprovalRequestDto result = approvalService.cancelRequest(
                authentication, requestReference, reason, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Privileged action request cancelled successfully", result));
    }

    @PostMapping("/requests/{requestReference}/execute")
    public ResponseEntity<ApiResponse<ExecutePrivilegedActionResultDto>> executeApprovedAction(
            @PathVariable String requestReference,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("SuperAdmin execute approved action ref={}", requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        ExecutePrivilegedActionResultDto result = approvalService.executeApprovedAction(
                authentication, requestReference, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Privileged action execution completed", result));
    }
}
