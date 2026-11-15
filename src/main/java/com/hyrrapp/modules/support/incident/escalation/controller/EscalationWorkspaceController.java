package com.hyrrapp.modules.support.incident.escalation.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.escalation.dto.EscalationDashboardMetricsResponse;
import com.hyrrapp.modules.support.incident.escalation.dto.EscalationWorkspaceOverviewResponse;
import com.hyrrapp.modules.support.incident.escalation.service.EscalationManagementService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support/escalation-workspace")
@RequiredArgsConstructor
public class EscalationWorkspaceController {

    private final EscalationManagementService escalationService;

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<EscalationDashboardMetricsResponse> getMetrics(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getDashboardMetrics(principal));
    }

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations(principal)")
    public ResponseEntity<EscalationWorkspaceOverviewResponse> getWorkspaceOverview(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(escalationService.getWorkspaceOverview(principal));
    }
}

