package com.hyrrapp.modules.support.incident.communication.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.communication.dto.IncidentServiceStatusResponse;
import com.hyrrapp.modules.support.incident.communication.dto.UpdateServiceStatusRequest;
import com.hyrrapp.modules.support.incident.communication.service.IncidentServiceStatusService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-service-statuses")
@RequiredArgsConstructor
public class IncidentServiceStatusController {

    private final IncidentServiceStatusService statusService;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<List<IncidentServiceStatusResponse>> getAllStatuses(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(statusService.getAllServiceStatuses(principal));
    }

    @GetMapping("/{serviceName}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<IncidentServiceStatusResponse> getStatusByName(
            @PathVariable String serviceName,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(statusService.getServiceStatusByName(serviceName, principal));
    }

    @PutMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageServiceStatus(principal)")
    public ResponseEntity<IncidentServiceStatusResponse> updateServiceStatus(
            @Valid @RequestBody UpdateServiceStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(statusService.updateServiceStatus(request, principal));
    }
}

