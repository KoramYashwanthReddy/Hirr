package com.hyrrapp.modules.support.incident.impact.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.impact.dto.*;
import com.hyrrapp.modules.support.incident.impact.service.CrossDepartmentResponseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/major-incidents/{incidentId}/department-response")
@RequiredArgsConstructor
public class CrossDepartmentResponseController {

    private final CrossDepartmentResponseService responseService;

    @PostMapping("/participations")
    public ResponseEntity<DepartmentParticipationResponse> requestParticipation(
            @PathVariable Long incidentId,
            @Valid @RequestBody RequestDepartmentParticipationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        DepartmentParticipationResponse response = responseService.requestParticipation(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/participations")
    public ResponseEntity<List<DepartmentParticipationResponse>> getParticipations(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<DepartmentParticipationResponse> response = responseService.getDepartmentParticipations(incidentId, principal);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/participations/{participationId}")
    public ResponseEntity<DepartmentParticipationResponse> updateParticipation(
            @PathVariable Long incidentId,
            @PathVariable Long participationId,
            @Valid @RequestBody UpdateDepartmentParticipationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        DepartmentParticipationResponse response = responseService.updateParticipationStatus(incidentId, participationId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/requests")
    public ResponseEntity<IncidentResponseRequestResponse> createResponseRequest(
            @PathVariable Long incidentId,
            @Valid @RequestBody CreateResponseRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentResponseRequestResponse response = responseService.createResponseRequest(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/requests")
    public ResponseEntity<List<IncidentResponseRequestResponse>> getResponseRequests(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentResponseRequestResponse> response = responseService.getResponseRequests(incidentId, principal);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/requests/{requestId}")
    public ResponseEntity<IncidentResponseRequestResponse> getResponseRequestById(
            @PathVariable Long incidentId,
            @PathVariable Long requestId,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentResponseRequestResponse response = responseService.getResponseRequestById(incidentId, requestId, principal);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/requests/{requestId}/assign")
    public ResponseEntity<IncidentResponseRequestResponse> assignResponseRequest(
            @PathVariable Long incidentId,
            @PathVariable Long requestId,
            @Valid @RequestBody AssignResponseRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentResponseRequestResponse response = responseService.assignResponseRequest(incidentId, requestId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/requests/{requestId}/status")
    public ResponseEntity<IncidentResponseRequestResponse> updateResponseRequestStatus(
            @PathVariable Long incidentId,
            @PathVariable Long requestId,
            @Valid @RequestBody UpdateResponseRequestStatusDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentResponseRequestResponse response = responseService.updateResponseRequestStatus(incidentId, requestId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/requests/{requestId}/blocker")
    public ResponseEntity<IncidentResponseRequestResponse> recordBlocker(
            @PathVariable Long incidentId,
            @PathVariable Long requestId,
            @Valid @RequestBody RecordRequestBlockerDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentResponseRequestResponse response = responseService.recordBlocker(incidentId, requestId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/requests/{requestId}/submit")
    public ResponseEntity<IncidentResponseRequestResponse> submitResponse(
            @PathVariable Long incidentId,
            @PathVariable Long requestId,
            @Valid @RequestBody SubmitResponseRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentResponseRequestResponse response = responseService.submitResponse(incidentId, requestId, request, principal);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/dependencies")
    public ResponseEntity<ResponseDependencyResponse> addDependency(
            @PathVariable Long incidentId,
            @Valid @RequestBody AddResponseDependencyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ResponseDependencyResponse response = responseService.addDependency(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/dependencies/{dependencyId}")
    public ResponseEntity<Void> removeDependency(
            @PathVariable Long incidentId,
            @PathVariable Long dependencyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        responseService.removeDependency(incidentId, dependencyId, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/coordination-summary")
    public ResponseEntity<IncidentCoordinationSummaryResponse> getCoordinationSummary(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentCoordinationSummaryResponse response = responseService.getCoordinationSummary(incidentId, principal);
        return ResponseEntity.ok(response);
    }
}

