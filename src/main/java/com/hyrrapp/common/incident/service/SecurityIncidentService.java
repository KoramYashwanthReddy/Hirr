package com.hyrrapp.common.incident.service;

import com.hyrrapp.common.incident.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface SecurityIncidentService {

    IncidentCatalogDto getCatalog();

    IncidentSummaryDto getSummary(UserPrincipal principal);

    List<SecurityIncidentDto> listIncidents(String status, String severity, String category, Long companyId, UserPrincipal principal);

    SecurityIncidentDto getIncident(String reference, UserPrincipal principal);

    SecurityIncidentDto createIncident(CreateIncidentRequest request, UserPrincipal principal);

    SecurityEventDto ingestSecurityEvent(IngestSecurityEventRequest request, UserPrincipal principal);

    List<SecurityEventDto> getSecurityEvents(String reference, UserPrincipal principal);

    SecurityIncidentDto correlateEvent(String reference, String eventId, UserPrincipal principal);

    SecurityIncidentDto transitionLifecycle(String reference, TransitionLifecycleRequest request, UserPrincipal principal);

    SecurityIncidentDto triageIncident(String reference, TriageIncidentRequest request, UserPrincipal principal);

    IncidentNoteDto addNote(String reference, AddIncidentNoteRequest request, UserPrincipal principal);

    List<IncidentNoteDto> getNotes(String reference, UserPrincipal principal);

    List<IncidentTimelineEntryDto> getTimeline(String reference, UserPrincipal principal);

    IncidentEvidenceDto attachEvidence(String reference, AttachEvidenceRequest request, UserPrincipal principal);

    List<IncidentEvidenceDto> getEvidence(String reference, UserPrincipal principal);

    IncidentContainmentActionDto executeContainment(String reference, ExecuteContainmentRequest request, UserPrincipal principal);

    IncidentContainmentActionDto reverseContainment(String reference, String actionId, UserPrincipal principal);

    List<IncidentContainmentActionDto> getContainmentActions(String reference, UserPrincipal principal);

    IncidentRemediationTaskDto createRemediationTask(String reference, CreateRemediationTaskRequest request, UserPrincipal principal);

    IncidentRemediationTaskDto verifyRemediationTask(String reference, String taskId, String verificationEvidence, UserPrincipal principal);

    List<IncidentRemediationTaskDto> getRemediationTasks(String reference, UserPrincipal principal);

    IncidentBreachAssessmentDto getBreachAssessment(String reference, UserPrincipal principal);

    IncidentBreachAssessmentDto updateBreachAssessment(String reference, UpdateBreachAssessmentRequest request, UserPrincipal principal);

    IncidentNotificationDto createNotificationDecision(String reference, CreateNotificationDecisionRequest request, UserPrincipal principal);

    IncidentNotificationDto approveNotificationDecision(String reference, String notificationId, UserPrincipal principal);

    List<IncidentNotificationDto> getNotifications(String reference, UserPrincipal principal);

    SecurityIncidentDto verifyRecovery(String reference, VerifyRecoveryRequest request, UserPrincipal principal);

    SecurityIncidentDto closeIncident(String reference, CloseIncidentRequest request, UserPrincipal principal);

    SecurityIncidentDto reopenIncident(String reference, ReopenIncidentRequest request, UserPrincipal principal);

    IncidentPostReviewDto getPostReview(String reference, UserPrincipal principal);

    IncidentPostReviewDto createPostReview(String reference, CreatePostReviewRequest request, UserPrincipal principal);

    String generateIncidentReport(String reference, UserPrincipal principal);
}

