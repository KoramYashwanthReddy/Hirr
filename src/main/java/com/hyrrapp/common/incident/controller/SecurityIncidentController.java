package com.hyrrapp.common.incident.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.incident.dto.*;
import com.hyrrapp.common.incident.service.SecurityIncidentService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/incidents")
@RequiredArgsConstructor
public class SecurityIncidentController {

    private final SecurityIncidentService incidentService;

    @GetMapping("/catalog")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<IncidentCatalogDto>> getCatalog() {
        IncidentCatalogDto catalog = incidentService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Security incident catalog retrieved successfully", catalog));
    }

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<IncidentSummaryDto>> getSummary(
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentSummaryDto summary = incidentService.getSummary(principal);
        return ResponseEntity.ok(ApiResponse.success("Incident summary metrics retrieved successfully", summary));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<SecurityIncidentDto>>> listIncidents(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SecurityIncidentDto> list = incidentService.listIncidents(status, severity, category, companyId, principal);
        return ResponseEntity.ok(ApiResponse.success("Security incidents retrieved successfully", list));
    }

    @GetMapping("/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> getIncident(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto dto = incidentService.getIncident(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Security incident details retrieved successfully", dto));
    }

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> createIncident(
            @Valid @RequestBody CreateIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto created = incidentService.createIncident(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Security incident created successfully", created));
    }

    @PostMapping("/events")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<SecurityEventDto>> ingestSecurityEvent(
            @Valid @RequestBody IngestSecurityEventRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityEventDto event = incidentService.ingestSecurityEvent(request, principal);
        return ResponseEntity.ok(ApiResponse.success("Security event ingested successfully", event));
    }

    @GetMapping("/{reference}/events")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<SecurityEventDto>>> getSecurityEvents(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<SecurityEventDto> events = incidentService.getSecurityEvents(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Correlated security events retrieved successfully", events));
    }

    @PostMapping("/{reference}/events/{eventId}/correlate")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> correlateEvent(
            @PathVariable String reference,
            @PathVariable String eventId,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto updated = incidentService.correlateEvent(reference, eventId, principal);
        return ResponseEntity.ok(ApiResponse.success("Security event correlated with incident successfully", updated));
    }

    @PostMapping("/{reference}/transition")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> transitionLifecycle(
            @PathVariable String reference,
            @Valid @RequestBody TransitionLifecycleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto updated = incidentService.transitionLifecycle(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Incident lifecycle state updated successfully", updated));
    }

    @PostMapping("/{reference}/triage")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> triageIncident(
            @PathVariable String reference,
            @Valid @RequestBody TriageIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto updated = incidentService.triageIncident(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Incident triaged successfully", updated));
    }

    @PostMapping("/{reference}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<IncidentNoteDto>> addNote(
            @PathVariable String reference,
            @Valid @RequestBody AddIncidentNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentNoteDto note = incidentService.addNote(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Investigation note recorded successfully", note));
    }

    @GetMapping("/{reference}/notes")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<IncidentNoteDto>>> getNotes(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentNoteDto> notes = incidentService.getNotes(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Investigation notes retrieved successfully", notes));
    }

    @GetMapping("/{reference}/timeline")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<IncidentTimelineEntryDto>>> getTimeline(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentTimelineEntryDto> timeline = incidentService.getTimeline(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Investigation timeline retrieved successfully", timeline));
    }

    @PostMapping("/{reference}/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<IncidentEvidenceDto>> attachEvidence(
            @PathVariable String reference,
            @Valid @RequestBody AttachEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentEvidenceDto evidence = incidentService.attachEvidence(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Cryptographic forensic evidence attached successfully", evidence));
    }

    @GetMapping("/{reference}/evidence")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<IncidentEvidenceDto>>> getEvidence(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentEvidenceDto> list = incidentService.getEvidence(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Forensic evidence locker retrieved successfully", list));
    }

    @PostMapping("/{reference}/containment")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteContainmentActions()")
    public ResponseEntity<ApiResponse<IncidentContainmentActionDto>> executeContainment(
            @PathVariable String reference,
            @Valid @RequestBody ExecuteContainmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentContainmentActionDto action = incidentService.executeContainment(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Containment action executed successfully", action));
    }

    @PostMapping("/{reference}/containment/{actionId}/reverse")
    @PreAuthorize("@supportSecurityEvaluator.canExecuteContainmentActions()")
    public ResponseEntity<ApiResponse<IncidentContainmentActionDto>> reverseContainment(
            @PathVariable String reference,
            @PathVariable String actionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentContainmentActionDto action = incidentService.reverseContainment(reference, actionId, principal);
        return ResponseEntity.ok(ApiResponse.success("Containment action reversed successfully", action));
    }

    @GetMapping("/{reference}/containment")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<IncidentContainmentActionDto>>> getContainmentActions(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentContainmentActionDto> list = incidentService.getContainmentActions(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Containment actions retrieved successfully", list));
    }

    @PostMapping("/{reference}/remediation")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<IncidentRemediationTaskDto>> createRemediationTask(
            @PathVariable String reference,
            @Valid @RequestBody CreateRemediationTaskRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentRemediationTaskDto task = incidentService.createRemediationTask(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Remediation task created successfully", task));
    }

    @PostMapping("/{reference}/remediation/{taskId}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<IncidentRemediationTaskDto>> verifyRemediationTask(
            @PathVariable String reference,
            @PathVariable String taskId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String verificationEvidence = body.getOrDefault("verificationEvidence", "Remediation verified by security responder");
        IncidentRemediationTaskDto task = incidentService.verifyRemediationTask(reference, taskId, verificationEvidence, principal);
        return ResponseEntity.ok(ApiResponse.success("Remediation task verified successfully", task));
    }

    @GetMapping("/{reference}/remediation")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<IncidentRemediationTaskDto>>> getRemediationTasks(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentRemediationTaskDto> tasks = incidentService.getRemediationTasks(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Remediation tasks retrieved successfully", tasks));
    }

    @GetMapping("/{reference}/breach-assessment")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<IncidentBreachAssessmentDto>> getBreachAssessment(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentBreachAssessmentDto assessment = incidentService.getBreachAssessment(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Data breach assessment retrieved successfully", assessment));
    }

    @PostMapping("/{reference}/breach-assessment")
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachAssessments()")
    public ResponseEntity<ApiResponse<IncidentBreachAssessmentDto>> updateBreachAssessment(
            @PathVariable String reference,
            @Valid @RequestBody UpdateBreachAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentBreachAssessmentDto assessment = incidentService.updateBreachAssessment(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Data breach assessment updated successfully", assessment));
    }

    @PostMapping("/{reference}/notifications")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<IncidentNotificationDto>> createNotificationDecision(
            @PathVariable String reference,
            @Valid @RequestBody CreateNotificationDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentNotificationDto notif = incidentService.createNotificationDecision(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Notification decision registered successfully", notif));
    }

    @PostMapping("/{reference}/notifications/{id}/approve")
    @PreAuthorize("@supportSecurityEvaluator.canApproveIncidentNotifications()")
    public ResponseEntity<ApiResponse<IncidentNotificationDto>> approveNotificationDecision(
            @PathVariable String reference,
            @PathVariable String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentNotificationDto notif = incidentService.approveNotificationDecision(reference, id, principal);
        return ResponseEntity.ok(ApiResponse.success("Notification decision approved and queued for delivery", notif));
    }

    @GetMapping("/{reference}/notifications")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<List<IncidentNotificationDto>>> getNotifications(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<IncidentNotificationDto> list = incidentService.getNotifications(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Incident notification history retrieved successfully", list));
    }

    @PostMapping("/{reference}/recovery/verify")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> verifyRecovery(
            @PathVariable String reference,
            @RequestBody VerifyRecoveryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto resolved = incidentService.verifyRecovery(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Incident recovery verified successfully", resolved));
    }

    @PostMapping("/{reference}/close")
    @PreAuthorize("@supportSecurityEvaluator.canCloseSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> closeIncident(
            @PathVariable String reference,
            @Valid @RequestBody CloseIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto closed = incidentService.closeIncident(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Security incident formally closed", closed));
    }

    @PostMapping("/{reference}/reopen")
    @PreAuthorize("@supportSecurityEvaluator.canCloseSecurityIncidents()")
    public ResponseEntity<ApiResponse<SecurityIncidentDto>> reopenIncident(
            @PathVariable String reference,
            @Valid @RequestBody ReopenIncidentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        SecurityIncidentDto reopened = incidentService.reopenIncident(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Security incident reopened successfully", reopened));
    }

    @GetMapping("/{reference}/post-review")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<IncidentPostReviewDto>> getPostReview(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentPostReviewDto pir = incidentService.getPostReview(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Post-incident review retrieved successfully", pir));
    }

    @PostMapping("/{reference}/post-review")
    @PreAuthorize("@supportSecurityEvaluator.canManageSecurityIncidents()")
    public ResponseEntity<ApiResponse<IncidentPostReviewDto>> createPostReview(
            @PathVariable String reference,
            @Valid @RequestBody CreatePostReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        IncidentPostReviewDto pir = incidentService.createPostReview(reference, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Post-incident review recorded successfully", pir));
    }

    @GetMapping("/{reference}/report")
    @PreAuthorize("@supportSecurityEvaluator.canViewIncidentDashboard()")
    public ResponseEntity<ApiResponse<String>> generateIncidentReport(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        String report = incidentService.generateIncidentReport(reference, principal);
        return ResponseEntity.ok(ApiResponse.success("Incident forensic report generated successfully", report));
    }
}

