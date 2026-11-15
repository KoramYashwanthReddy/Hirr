package com.hyrrapp.modules.support.improvement.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.*;
import com.hyrrapp.modules.support.improvement.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/improvement")
@RequiredArgsConstructor
public class ImprovementCoachingController {

    private final ImprovementPlanService planService;
    private final ImprovementObjectiveService objectiveService;
    private final AgentCoachingService coachingService;
    private final EvidenceIntegrationService evidenceService;
    private final FollowUpAssessmentService assessmentService;
    private final ProcessOptimizationService processService;
    private final ImprovementDashboardService dashboardService;

    // -------------------------------------------------------------------------
    // 1. Dashboard
    // -------------------------------------------------------------------------
    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<ImprovementDashboardDto> getDashboard(
            @RequestParam(name = "companyId", required = false) String companyId) {
        return ResponseEntity.ok(dashboardService.getDashboard(companyId));
    }

    // -------------------------------------------------------------------------
    // 2. Improvement Plans
    // -------------------------------------------------------------------------
    @GetMapping("/plans")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<Page<ImprovementPlanDto>> searchPlans(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "planType", required = false) String planType,
            @RequestParam(name = "targetAgentId", required = false) Long targetAgentId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(planService.searchPlans(companyId, status, planType, targetAgentId, pageable));
    }

    @GetMapping("/plans/{id}")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<ImprovementPlanDto> getPlan(@PathVariable("id") String planId) {
        return ResponseEntity.ok(planService.getPlan(planId));
    }

    @PostMapping("/plans")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> createPlan(
            @Valid @RequestBody CreatePlanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(planService.createPlan(request, principal));
    }

    @PutMapping("/plans/{id}")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> updatePlan(
            @PathVariable("id") String planId,
            @Valid @RequestBody UpdatePlanRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.updatePlan(planId, request, principal));
    }

    @PostMapping("/plans/{id}/submit")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> submitPlan(
            @PathVariable("id") String planId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.submitPlan(planId, principal));
    }

    @PostMapping("/plans/{id}/approve")
    @PreAuthorize("@supportSecurity.canApproveImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> approvePlan(
            @PathVariable("id") String planId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.approvePlan(planId, principal));
    }

    @PostMapping("/plans/{id}/reject")
    @PreAuthorize("@supportSecurity.canApproveImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> rejectPlan(
            @PathVariable("id") String planId,
            @RequestParam(name = "reason", required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.rejectPlan(planId, reason, principal));
    }

    @PostMapping("/plans/{id}/activate")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> activatePlan(
            @PathVariable("id") String planId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.activatePlan(planId, principal));
    }

    @PostMapping("/plans/{id}/hold")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> holdPlan(
            @PathVariable("id") String planId,
            @RequestParam(name = "reason", required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.holdPlan(planId, reason, principal));
    }

    @PostMapping("/plans/{id}/resume")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> resumePlan(
            @PathVariable("id") String planId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.resumePlan(planId, principal));
    }

    @PostMapping("/plans/{id}/cancel")
    @PreAuthorize("@supportSecurity.canCreateImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> cancelPlan(
            @PathVariable("id") String planId,
            @RequestParam(name = "reason", required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.cancelPlan(planId, reason, principal));
    }

    @PostMapping("/plans/{id}/complete")
    @PreAuthorize("@supportSecurity.canApproveImprovementPlan()")
    public ResponseEntity<ImprovementPlanDto> completePlan(
            @PathVariable("id") String planId,
            @RequestParam(name = "completionSummary", required = false) String completionSummary,
            @RequestParam(name = "overallOutcome") String overallOutcome,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(planService.completePlan(planId, completionSummary, overallOutcome, principal));
    }

    // -------------------------------------------------------------------------
    // 3. Objectives & Actions
    // -------------------------------------------------------------------------
    @PostMapping("/plans/{id}/objectives")
    @PreAuthorize("@supportSecurity.canManageObjectives()")
    public ResponseEntity<ImprovementObjectiveDto> addObjective(
            @PathVariable("id") String planId,
            @Valid @RequestBody CreateObjectiveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(objectiveService.addObjective(planId, request, principal));
    }

    @PutMapping("/objectives/{id}")
    @PreAuthorize("@supportSecurity.canManageObjectives()")
    public ResponseEntity<ImprovementObjectiveDto> updateObjective(
            @PathVariable("id") String objectiveId,
            @Valid @RequestBody UpdateObjectiveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(objectiveService.updateObjective(objectiveId, request, principal));
    }

    @GetMapping("/plans/{id}/objectives")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<List<ImprovementObjectiveDto>> getObjectivesByPlan(@PathVariable("id") String planId) {
        return ResponseEntity.ok(objectiveService.getObjectivesByPlan(planId));
    }

    @PostMapping("/plans/{id}/actions")
    @PreAuthorize("@supportSecurity.canAssignActions()")
    public ResponseEntity<ImprovementActionDto> addAction(
            @PathVariable("id") String planId,
            @Valid @RequestBody CreateActionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(objectiveService.addAction(planId, request, principal));
    }

    @PutMapping("/actions/{id}/status")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<ImprovementActionDto> updateActionStatus(
            @PathVariable("id") String actionId,
            @Valid @RequestBody UpdateActionStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(objectiveService.updateActionStatus(actionId, request, principal));
    }

    @GetMapping("/actions")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<Page<ImprovementActionDto>> searchActions(
            @RequestParam(name = "assignedOwnerId", required = false) Long assignedOwnerId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(objectiveService.searchActions(assignedOwnerId, status, pageable));
    }

    // -------------------------------------------------------------------------
    // 4. Coaching Sessions
    // -------------------------------------------------------------------------
    @PostMapping("/coaching/sessions")
    @PreAuthorize("@supportSecurity.canScheduleCoaching()")
    public ResponseEntity<CoachingSessionDto> scheduleSession(
            @Valid @RequestBody ScheduleCoachingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(coachingService.scheduleSession(request, principal));
    }

    @GetMapping("/coaching/sessions/{id}")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<CoachingSessionDto> getSession(
            @PathVariable("id") String sessionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(coachingService.getSession(sessionId, principal));
    }

    @PostMapping("/coaching/sessions/{id}/reschedule")
    @PreAuthorize("@supportSecurity.canScheduleCoaching()")
    public ResponseEntity<CoachingSessionDto> rescheduleSession(
            @PathVariable("id") String sessionId,
            @RequestParam("newStart") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime newStart,
            @RequestParam("newEnd") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime newEnd,
            @RequestParam(name = "reason", required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(coachingService.rescheduleSession(sessionId, newStart, newEnd, reason, principal));
    }

    @PostMapping("/coaching/sessions/{id}/cancel")
    @PreAuthorize("@supportSecurity.canScheduleCoaching()")
    public ResponseEntity<CoachingSessionDto> cancelSession(
            @PathVariable("id") String sessionId,
            @RequestParam(name = "reason", required = false) String reason,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(coachingService.cancelSession(sessionId, reason, principal));
    }

    @PostMapping("/coaching/sessions/{id}/complete")
    @PreAuthorize("@supportSecurity.canScheduleCoaching()")
    public ResponseEntity<CoachingSessionDto> completeSession(
            @PathVariable("id") String sessionId,
            @Valid @RequestBody CompleteCoachingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(coachingService.completeSession(sessionId, request, principal));
    }

    @GetMapping("/coaching/sessions")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<Page<CoachingSessionDto>> searchSessions(
            @RequestParam(name = "coachId", required = false) Long coachId,
            @RequestParam(name = "agentId", required = false) Long agentId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(coachingService.searchSessions(coachId, agentId, status, pageable, principal));
    }

    // -------------------------------------------------------------------------
    // 5. Evidence References
    // -------------------------------------------------------------------------
    @PostMapping("/plans/{id}/evidence")
    @PreAuthorize("@supportSecurity.canManageObjectives()")
    public ResponseEntity<EvidenceReferenceDto> attachEvidence(
            @PathVariable("id") String planId,
            @Valid @RequestBody AttachEvidenceRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(evidenceService.attachEvidence(planId, request, principal));
    }

    @GetMapping("/plans/{id}/evidence")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<List<EvidenceReferenceDto>> getEvidenceByPlan(
            @PathVariable("id") String planId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(evidenceService.getEvidenceByPlan(planId, principal));
    }

    // -------------------------------------------------------------------------
    // 6. Follow-Up Assessments & Verification
    // -------------------------------------------------------------------------
    @PostMapping("/plans/{id}/assessments")
    @PreAuthorize("@supportSecurity.canRecordAssessment()")
    public ResponseEntity<FollowUpAssessmentDto> recordAssessment(
            @PathVariable("id") String planId,
            @Valid @RequestBody RecordAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assessmentService.recordAssessment(planId, request, principal));
    }

    @PostMapping("/assessments/{id}/verify")
    @PreAuthorize("@supportSecurity.canVerifyOutcome()")
    public ResponseEntity<FollowUpAssessmentDto> verifyAssessment(
            @PathVariable("id") String assessmentId,
            @Valid @RequestBody VerifyAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(assessmentService.verifyAssessment(assessmentId, request, principal));
    }

    @GetMapping("/assessments")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<Page<FollowUpAssessmentDto>> searchAssessments(
            @RequestParam(name = "planId", required = false) String planId,
            @RequestParam(name = "verificationStatus", required = false) String verificationStatus,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(assessmentService.searchAssessments(planId, verificationStatus, pageable));
    }

    // -------------------------------------------------------------------------
    // 7. Process Optimization Initiatives
    // -------------------------------------------------------------------------
    @PostMapping("/process/proposals")
    @PreAuthorize("@supportSecurity.canManageProcessInitiatives()")
    public ResponseEntity<ProcessInitiativeDto> createProcessProposal(
            @Valid @RequestBody CreateProcessProposalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(processService.createProposal(request, principal));
    }

    @GetMapping("/process/proposals/{id}")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<ProcessInitiativeDto> getProcessInitiative(@PathVariable("id") String initiativeId) {
        return ResponseEntity.ok(processService.getInitiative(initiativeId));
    }

    @PostMapping("/process/proposals/{id}/review")
    @PreAuthorize("@supportSecurity.canApproveProcessInitiative()")
    public ResponseEntity<ProcessInitiativeDto> reviewProcessProposal(
            @PathVariable("id") String initiativeId,
            @Valid @RequestBody ReviewProcessProposalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(processService.reviewProposal(initiativeId, request, principal));
    }

    @PostMapping("/process/proposals/{id}/pilot")
    @PreAuthorize("@supportSecurity.canManageProcessInitiatives()")
    public ResponseEntity<ProcessInitiativeDto> startPilot(
            @PathVariable("id") String initiativeId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(processService.startPilot(initiativeId, principal));
    }

    @PostMapping("/process/proposals/{id}/complete")
    @PreAuthorize("@supportSecurity.canApproveProcessInitiative()")
    public ResponseEntity<ProcessInitiativeDto> completeInitiative(
            @PathVariable("id") String initiativeId,
            @RequestParam(name = "outcomeSummary", required = false) String outcomeSummary,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(processService.completeInitiative(initiativeId, outcomeSummary, principal));
    }

    @PostMapping("/process/proposals/{id}/rollback")
    @PreAuthorize("@supportSecurity.canApproveProcessInitiative()")
    public ResponseEntity<ProcessInitiativeDto> rollbackInitiative(
            @PathVariable("id") String initiativeId,
            @Valid @RequestBody RollbackProcessRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(processService.rollbackInitiative(initiativeId, request, principal));
    }

    @GetMapping("/process/proposals")
    @PreAuthorize("@supportSecurity.canViewImprovementPlans()")
    public ResponseEntity<Page<ProcessInitiativeDto>> searchProcessInitiatives(
            @RequestParam(name = "companyId", required = false) String companyId,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(processService.searchInitiatives(companyId, status, pageable));
    }
}

