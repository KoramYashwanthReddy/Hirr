package com.hyrrapp.modules.support.incident.impact.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.impact.dto.ImpactDashboardMetricsResponse;
import com.hyrrapp.modules.support.incident.impact.service.CustomerImpactAssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/support/major-incidents/impact-metrics")
@RequiredArgsConstructor
public class ImpactDashboardMetricsController {

    private final CustomerImpactAssessmentService assessmentService;

    @GetMapping
    public ResponseEntity<ImpactDashboardMetricsResponse> getMetrics(
            @AuthenticationPrincipal UserPrincipal principal) {
        ImpactDashboardMetricsResponse metrics = assessmentService.getImpactDashboardMetrics(principal);
        return ResponseEntity.ok(metrics);
    }
}

