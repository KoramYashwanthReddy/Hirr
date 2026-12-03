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
 * Company-scoped Dual-Control Approval Controller (Module 90).
 * Strictly guarantees tenant isolation: company owners, admins, and recruiters
 * can only view, request, and approve actions strictly scoped to their company tenant.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/company/{companyId}/governance/dual-control", "/api/v1/companies/{companyId}/governance/dual-control", "/api/company/{companyId}/governance/dual-control"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
public class CompanyDualControlApprovalController {

    private final PrivilegedActionApprovalService approvalService;

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<ApprovalOverviewMetricsDto>> getCompanyOverview(
            @PathVariable Long companyId,
            Authentication authentication
    ) {
        log.debug("Get company dual-control overview metrics companyId={}", companyId);
        ApprovalOverviewMetricsDto metrics = approvalService.getOverviewMetrics(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company dual-control overview metrics retrieved", metrics));
    }

    @PostMapping("/requests")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> submitCompanyRequest(
            @PathVariable Long companyId,
            @Valid @RequestBody SubmitPrivilegedActionRequest request,
            Authentication authentication
    ) {
        log.info("Submit company dual-control request companyId={}, type={}", companyId, request.getActionType());
        request.setCompanyId(companyId);
        PrivilegedActionApprovalRequestDto result = approvalService.submitRequest(authentication, request);
        return ResponseEntity.ok(ApiResponse.success("Company privileged action submitted for dual-control approval", result));
    }

    @GetMapping("/requests")
    public ResponseEntity<ApiResponse<Page<PrivilegedActionApprovalRequestDto>>> searchCompanyRequests(
            @PathVariable Long companyId,
            @RequestParam(required = false) PrivilegedActionType actionType,
            @RequestParam(required = false) ApprovalRequestStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            Authentication authentication
    ) {
        ApprovalSearchFilter filter = ApprovalSearchFilter.builder()
                .actionType(actionType)
                .status(status)
                .scope(PrivilegedActionScope.TENANT)
                .companyId(companyId)
                .search(search)
                .fromDate(fromDate)
                .toDate(toDate)
                .build();

        Page<PrivilegedActionApprovalRequestDto> page = approvalService.searchRequests(authentication, filter, pageable);
        return ResponseEntity.ok(ApiResponse.success("Company approval requests retrieved successfully", page));
    }

    @GetMapping("/requests/{requestReference}")
    public ResponseEntity<ApiResponse<PrivilegedActionDetailDto>> getCompanyRequestDetail(
            @PathVariable Long companyId,
            @PathVariable String requestReference,
            Authentication authentication
    ) {
        log.debug("Get company approval request detail companyId={}, ref={}", companyId, requestReference);
        PrivilegedActionDetailDto detail = approvalService.getRequestDetail(authentication, requestReference);
        if (detail.getRequest().getCompanyId() != null && !detail.getRequest().getCompanyId().equals(companyId)) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(ApiResponse.success("Approval request detail retrieved", detail));
    }

    @PostMapping("/requests/{requestReference}/approve")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> approveCompanyRequest(
            @PathVariable Long companyId,
            @PathVariable String requestReference,
            @Valid @RequestBody DecisionRequest decision,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("Approve company request companyId={}, ref={}", companyId, requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        PrivilegedActionApprovalRequestDto result = approvalService.approveRequest(
                authentication, requestReference, decision, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Company action request approved successfully", result));
    }

    @PostMapping("/requests/{requestReference}/reject")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> rejectCompanyRequest(
            @PathVariable Long companyId,
            @PathVariable String requestReference,
            @Valid @RequestBody DecisionRequest decision,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("Reject company request companyId={}, ref={}", companyId, requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        PrivilegedActionApprovalRequestDto result = approvalService.rejectRequest(
                authentication, requestReference, decision, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Company action request rejected", result));
    }

    @PostMapping("/requests/{requestReference}/cancel")
    public ResponseEntity<ApiResponse<PrivilegedActionApprovalRequestDto>> cancelCompanyRequest(
            @PathVariable Long companyId,
            @PathVariable String requestReference,
            @RequestParam(required = false) String reason,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("Cancel company request companyId={}, ref={}", companyId, requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        PrivilegedActionApprovalRequestDto result = approvalService.cancelRequest(
                authentication, requestReference, reason, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Company action request cancelled", result));
    }

    @PostMapping("/requests/{requestReference}/execute")
    public ResponseEntity<ApiResponse<ExecutePrivilegedActionResultDto>> executeApprovedCompanyAction(
            @PathVariable Long companyId,
            @PathVariable String requestReference,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        log.info("Execute approved company action companyId={}, ref={}", companyId, requestReference);
        String clientIp = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;

        ExecutePrivilegedActionResultDto result = approvalService.executeApprovedAction(
                authentication, requestReference, clientIp, userAgent);
        return ResponseEntity.ok(ApiResponse.success("Company privileged action execution completed", result));
    }
}

