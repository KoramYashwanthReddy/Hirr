package com.hyrrapp.modules.support.incident.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.service.MajorIncidentLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/major-incidents/{incidentId}/lifecycle")
@RequiredArgsConstructor
public class MajorIncidentLifecycleController {

    private final MajorIncidentLifecycleService lifecycleService;

    @PostMapping("/severity")
    @PreAuthorize("@supportSecurityEvaluator.canChangeMajorIncidentSeverity(#incidentId)")
    public ResponseEntity<MajorIncidentResponse> changeSeverity(
            @PathVariable Long incidentId,
            @Valid @RequestBody ChangeIncidentSeverityRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = lifecycleService.changeSeverity(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/transition")
    @PreAuthorize("@supportSecurityEvaluator.canTransitionMajorIncidentStatus(#incidentId)")
    public ResponseEntity<MajorIncidentResponse> transitionStatus(
            @PathVariable Long incidentId,
            @Valid @RequestBody TransitionIncidentStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = lifecycleService.transitionStatus(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/resolve")
    @PreAuthorize("@supportSecurityEvaluator.canResolveMajorIncident(#incidentId)")
    public ResponseEntity<MajorIncidentResponse> resolveIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody ResolveMajorIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = lifecycleService.resolveIncident(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/close")
    @PreAuthorize("@supportSecurityEvaluator.canCloseMajorIncident(#incidentId)")
    public ResponseEntity<MajorIncidentResponse> closeIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody CloseMajorIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = lifecycleService.closeIncident(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canCancelMajorIncident(#incidentId)")
    public ResponseEntity<MajorIncidentResponse> cancelIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody CancelMajorIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentResponse response = lifecycleService.cancelIncident(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }
}

