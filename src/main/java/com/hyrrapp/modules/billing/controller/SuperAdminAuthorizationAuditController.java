package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.security.BillingSecurityAuthorizationAuditEntity;
import com.hyrrapp.modules.billing.security.BillingSecurityAuthorizationAuditRepository;
import com.hyrrapp.modules.billing.security.dto.BillingSecurityAuditMetricsDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/billing/admin/security/authorization", "/api/super-admin/billing/security/authorization"})
@RequiredArgsConstructor
@Slf4j
public class SuperAdminAuthorizationAuditController {

    private final BillingSecurityAuthorizationAuditRepository auditRepository;

    @GetMapping("/audits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Page<BillingSecurityAuthorizationAuditEntity>>> getAudits(
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String actorEmail,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        LocalDateTime effectiveStart = startDate != null ? startDate : LocalDateTime.now().minusDays(90);
        LocalDateTime effectiveEnd = endDate != null ? endDate : LocalDateTime.now().plusDays(1);

        Page<BillingSecurityAuthorizationAuditEntity> audits = auditRepository.filterAudits(
                outcome, resourceType, severity, actorEmail, effectiveStart, effectiveEnd, pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Billing security authorization audits retrieved", audits));
    }

    @GetMapping("/recent")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<BillingSecurityAuthorizationAuditEntity>>> getRecentAudits() {
        List<BillingSecurityAuthorizationAuditEntity> recent = auditRepository.findTop50ByOrderByCreatedAtDesc();
        return ResponseEntity.ok(ApiResponse.success("Recent security authorization audits retrieved", recent));
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN') or hasAuthority('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<BillingSecurityAuditMetricsDto>> getMetrics() {
        long totalEvents = auditRepository.count();
        long deniedIdor = auditRepository.countByOutcome("DENIED_IDOR_ATTEMPT");
        long deniedTenant = auditRepository.countByOutcome("DENIED_UNAUTHORIZED_TENANT");
        long deniedRole = auditRepository.countByOutcome("DENIED_INSUFFICIENT_ROLE");
        long deniedPerm = auditRepository.countByOutcome("DENIED_INSUFFICIENT_PERMISSION");
        long allowedAdmin = auditRepository.countByOutcome("ALLOWED_PRIVILEGED_ADMIN");
        long highSeverity = auditRepository.countBySeverity("HIGH");

        Map<String, Long> breakdown = new HashMap<>();
        breakdown.put("DENIED_IDOR_ATTEMPT", deniedIdor);
        breakdown.put("DENIED_UNAUTHORIZED_TENANT", deniedTenant);
        breakdown.put("DENIED_INSUFFICIENT_ROLE", deniedRole);
        breakdown.put("DENIED_INSUFFICIENT_PERMISSION", deniedPerm);
        breakdown.put("ALLOWED_PRIVILEGED_ADMIN", allowedAdmin);

        BillingSecurityAuditMetricsDto metrics = BillingSecurityAuditMetricsDto.builder()
                .totalEvents(totalEvents)
                .deniedIdorAttempts(deniedIdor)
                .deniedUnauthorizedTenants(deniedTenant)
                .deniedInsufficientRoles(deniedRole)
                .deniedInsufficientPermissions(deniedPerm)
                .allowedPrivilegedAdminOperations(allowedAdmin)
                .highSeverityIncidents(highSeverity)
                .outcomeBreakdown(breakdown)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Billing security audit metrics retrieved", metrics));
    }
}
