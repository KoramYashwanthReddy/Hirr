package com.hyrrapp.modules.support.incident.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.service.MajorIncidentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/major-incidents")
@RequiredArgsConstructor
public class MajorIncidentController {

    private final MajorIncidentService incidentService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canDeclareMajorIncident()")
    public ResponseEntity<MajorIncidentResponse> createMajorIncident(
            @Valid @RequestBody CreateMajorIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = incidentService.createMajorIncident(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<Page<MajorIncidentResponse>> searchIncidents(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String commanderId,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Page<MajorIncidentResponse> page = incidentService.searchIncidents(keyword, severity, status, category, commanderId, pageable, principal);
        return ResponseEntity.ok(page);
    }

    @GetMapping("/dashboard-overview")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<MajorIncidentDashboardOverviewDto> getDashboardOverview(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentDashboardOverviewDto overview = incidentService.getDashboardOverview(principal);
        return ResponseEntity.ok(overview);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<MajorIncidentResponse> getMajorIncidentById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = incidentService.getMajorIncidentById(id, principal);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/reference/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<MajorIncidentResponse> getMajorIncidentByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = incidentService.getMajorIncidentByReference(reference, principal);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/detail")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<MajorIncidentDetailResponse> getMajorIncidentDetail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentDetailResponse detail = incidentService.getMajorIncidentDetail(id, principal);
        return ResponseEntity.ok(detail);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canUpdateMajorIncident(#id)")
    public ResponseEntity<MajorIncidentResponse> updateMajorIncident(
            @PathVariable Long id,
            @Valid @RequestBody UpdateMajorIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = incidentService.updateMajorIncident(id, request, principal);
        return ResponseEntity.ok(response);
    }
}

