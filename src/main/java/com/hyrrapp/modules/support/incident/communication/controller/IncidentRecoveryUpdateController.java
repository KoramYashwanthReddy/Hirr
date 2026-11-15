package com.hyrrapp.modules.support.incident.communication.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.communication.dto.*;
import com.hyrrapp.modules.support.incident.communication.service.IncidentRecoveryUpdateService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/incident-recovery-updates")
@RequiredArgsConstructor
public class IncidentRecoveryUpdateController {

    private final IncidentRecoveryUpdateService recoveryService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageRecoveryUpdates(principal)")
    public ResponseEntity<IncidentRecoveryUpdateResponse> createRecoveryUpdate(
            @Valid @RequestBody CreateRecoveryUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentRecoveryUpdateResponse response = recoveryService.createRecoveryUpdate(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<IncidentRecoveryUpdateResponse> getRecoveryUpdateById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recoveryService.getRecoveryUpdateById(id, principal));
    }

    @GetMapping("/incident/{incidentId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<List<IncidentRecoveryUpdateResponse>> getRecoveryUpdatesByIncidentId(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recoveryService.getRecoveryUpdatesByIncidentId(incidentId, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentCommunications(principal)")
    public ResponseEntity<Page<IncidentRecoveryUpdateResponse>> searchRecoveryUpdates(
            @RequestParam(required = false) Long incidentId,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility,
            @PageableDefault(size = 20) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recoveryService.searchRecoveryUpdates(
                incidentId, stage, status, visibility, pageable, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageRecoveryUpdates(principal)")
    public ResponseEntity<IncidentRecoveryUpdateResponse> updateRecoveryUpdate(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRecoveryUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recoveryService.updateRecoveryUpdate(id, request, principal));
    }

    @PostMapping("/{id}/publication")
    @PreAuthorize("@supportSecurityEvaluator.canPublishIncidentCommunication(principal)")
    public ResponseEntity<IncidentRecoveryUpdateResponse> publishRecoveryUpdate(
            @PathVariable Long id,
            @RequestBody(required = false) PublishRecoveryUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(recoveryService.publishRecoveryUpdate(id, request, principal));
    }
}

