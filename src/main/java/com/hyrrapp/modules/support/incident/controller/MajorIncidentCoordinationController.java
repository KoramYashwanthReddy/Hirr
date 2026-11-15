package com.hyrrapp.modules.support.incident.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.dto.*;
import com.hyrrapp.modules.support.incident.service.MajorIncidentCoordinationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/major-incidents/{incidentId}/coordination")
@RequiredArgsConstructor
public class MajorIncidentCoordinationController {

    private final MajorIncidentCoordinationService coordinationService;

    @PostMapping("/commander")
    @PreAuthorize("@supportSecurityEvaluator.canAssignIncidentCommander(#incidentId)")
    public ResponseEntity<MajorIncidentAssignmentHistoryResponse> assignIncidentCommander(
            @PathVariable Long incidentId,
            @Valid @RequestBody AssignIncidentCommanderRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentAssignmentHistoryResponse response = coordinationService.assignIncidentCommander(incidentId, request, principal);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/commander/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<List<MajorIncidentAssignmentHistoryResponse>> getAssignmentHistory(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<MajorIncidentAssignmentHistoryResponse> list = coordinationService.getAssignmentHistory(incidentId, principal);
        return ResponseEntity.ok(list);
    }

    @PostMapping("/case-links")
    @PreAuthorize("@supportSecurityEvaluator.canLinkSupportCase(#incidentId)")
    public ResponseEntity<MajorIncidentCaseLinkResponse> linkSupportCase(
            @PathVariable Long incidentId,
            @Valid @RequestBody LinkSupportCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentCaseLinkResponse response = coordinationService.linkSupportCase(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/case-links/{caseId}")
    @PreAuthorize("@supportSecurityEvaluator.canUnlinkSupportCase(#incidentId)")
    public ResponseEntity<Void> unlinkSupportCase(
            @PathVariable Long incidentId,
            @PathVariable String caseId,
            @Valid @RequestBody UnlinkSupportCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        coordinationService.unlinkSupportCase(incidentId, caseId, request, principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/case-links")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<List<MajorIncidentCaseLinkResponse>> getLinkedCases(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<MajorIncidentCaseLinkResponse> list = coordinationService.getLinkedCases(incidentId, principal);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/timeline")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<List<MajorIncidentTimelineEventResponse>> getTimelineEvents(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<MajorIncidentTimelineEventResponse> events = coordinationService.getTimelineEvents(incidentId, principal);
        return ResponseEntity.ok(events);
    }

    @PostMapping("/notes")
    @PreAuthorize("@supportSecurityEvaluator.canAddIncidentNote(#incidentId)")
    public ResponseEntity<MajorIncidentNoteResponse> addInternalNote(
            @PathVariable Long incidentId,
            @Valid @RequestBody AddIncidentNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentNoteResponse note = coordinationService.addInternalNote(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(note);
    }

    @GetMapping("/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<List<MajorIncidentNoteResponse>> getInternalNotes(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<MajorIncidentNoteResponse> notes = coordinationService.getInternalNotes(incidentId, principal);
        return ResponseEntity.ok(notes);
    }

    @PostMapping("/tasks")
    @PreAuthorize("@supportSecurityEvaluator.canManageIncidentTasks(#incidentId)")
    public ResponseEntity<MajorIncidentTaskResponse> createTask(
            @PathVariable Long incidentId,
            @Valid @RequestBody CreateIncidentTaskRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentTaskResponse task = coordinationService.createTask(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(task);
    }

    @PutMapping("/tasks/{taskId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageIncidentTasks(#incidentId)")
    public ResponseEntity<MajorIncidentTaskResponse> updateTask(
            @PathVariable Long incidentId,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateIncidentTaskRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentTaskResponse task = coordinationService.updateTask(incidentId, taskId, request, principal);
        return ResponseEntity.ok(task);
    }

    @PostMapping("/tasks/{taskId}/complete")
    @PreAuthorize("@supportSecurityEvaluator.canManageIncidentTasks(#incidentId)")
    public ResponseEntity<MajorIncidentTaskResponse> completeTask(
            @PathVariable Long incidentId,
            @PathVariable Long taskId,
            @RequestBody(required = false) CompleteIncidentTaskRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentTaskResponse task = coordinationService.completeTask(incidentId, taskId, request, principal);
        return ResponseEntity.ok(task);
    }

    @GetMapping("/tasks")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<List<MajorIncidentTaskResponse>> getTasks(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<MajorIncidentTaskResponse> tasks = coordinationService.getTasks(incidentId, principal);
        return ResponseEntity.ok(tasks);
    }

    @PostMapping("/relationships")
    @PreAuthorize("@supportSecurityEvaluator.canManageIncidentRelationships(#incidentId)")
    public ResponseEntity<MajorIncidentRelationshipResponse> linkRelatedIncident(
            @PathVariable Long incidentId,
            @Valid @RequestBody LinkRelatedIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        MajorIncidentRelationshipResponse response = coordinationService.linkRelatedIncident(incidentId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/relationships")
    @PreAuthorize("@supportSecurityEvaluator.canViewMajorIncidents()")
    public ResponseEntity<List<MajorIncidentRelationshipResponse>> getRelationships(
            @PathVariable Long incidentId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<MajorIncidentRelationshipResponse> list = coordinationService.getRelationships(incidentId, principal);
        return ResponseEntity.ok(list);
    }
}

