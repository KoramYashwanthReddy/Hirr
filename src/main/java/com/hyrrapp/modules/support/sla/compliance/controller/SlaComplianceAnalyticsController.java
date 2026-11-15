package com.hyrrapp.modules.support.sla.compliance.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.sla.compliance.dto.*;
import com.hyrrapp.modules.support.sla.compliance.service.SlaComplianceAnalyticsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/sla/compliance")
@RequiredArgsConstructor
public class SlaComplianceAnalyticsController {

    private final SlaComplianceAnalyticsService analyticsService;
    private final SupportSecurityEvaluator securityEvaluator;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaCompliance()")
    public ResponseEntity<SlaComplianceOverviewDto> getOverview(
            @RequestParam(defaultValue = "LAST_30_DAYS") String period,
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(analyticsService.getComplianceOverview(period, fromTime, toTime, companyId, callerScope));
    }

    @GetMapping("/first-response")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaCompliance()")
    public ResponseEntity<SlaMetricBreakdownDto> getFirstResponseCompliance(
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(analyticsService.getFirstResponseCompliance(fromTime, toTime, companyId, callerScope));
    }

    @GetMapping("/resolution")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaCompliance()")
    public ResponseEntity<SlaMetricBreakdownDto> getResolutionCompliance(
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @RequestParam(required = false) String companyId,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(analyticsService.getResolutionCompliance(fromTime, toTime, companyId, callerScope));
    }

    @GetMapping("/breaches")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaCompliance()")
    public ResponseEntity<List<BreachReportItemDto>> listBreachRecords(
            @RequestParam(defaultValue = "LAST_30_DAYS") String period,
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) String queueId,
            @RequestParam(required = false) String priority,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(analyticsService.listBreachRecords(period, fromTime, toTime, companyId, queueId, priority, page, size, callerScope));
    }

    @GetMapping("/export")
    @PreAuthorize("@supportSecurityEvaluator.canExportSlaCompliance()")
    public ResponseEntity<ComplianceExportDto> exportReport(
            @RequestParam(defaultValue = "LAST_30_DAYS") String period,
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @RequestParam(required = false) String companyId,
            @RequestParam(defaultValue = "CSV") String format,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "ADMIN";
        String role = extractRole(authentication);
        return ResponseEntity.ok(analyticsService.exportComplianceReport(period, fromTime, toTime, companyId, format, userId, userName, role, callerScope));
    }

    private String resolveCallerScope(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            if (securityEvaluator != null) {
                return securityEvaluator.resolveUserCompanyScope(p.getId());
            }
        }
        return "GLOBAL";
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p.getId();
        }
        return 1L;
    }

    private String extractRole(Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()) {
            return authentication.getAuthorities().iterator().next().getAuthority();
        }
        return "ROLE_SUPPORT_AGENT";
    }
}

