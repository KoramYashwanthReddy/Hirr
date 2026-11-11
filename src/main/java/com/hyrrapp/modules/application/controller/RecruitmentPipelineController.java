package com.hyrrapp.modules.application.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.application.dto.*;
import com.hyrrapp.modules.application.service.RecruitmentPipelineService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller exposing recruitment pipeline workflow, Kanban board,
 * stage progression, recruiter assignment, and candidate evaluations.
 */
@RestController
@RequestMapping({"/api/recruiter/pipeline", "/api/v1/recruiter/pipeline"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruitmentPipelineController {

    private final RecruitmentPipelineService pipelineService;
    private final com.hyrrapp.modules.application.service.CandidateCollaborationService collaborationService;

    @GetMapping("/board")
    public ResponseEntity<ApiResponse<PipelineBoardResponse>> getPipelineBoard(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long assignedRecruiterId,
            @RequestParam(required = false) Long assignedHiringManagerId,
            @RequestParam(required = false) String tag,
            @RequestParam(required = false) Boolean overdueOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PipelineBoardResponse board = pipelineService.getPipelineBoard(
                companyId, jobId, assignedRecruiterId, assignedHiringManagerId, tag, overdueOnly, search, page, size,
                userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruitment pipeline board retrieved successfully", board));
    }

    @GetMapping("/stages")
    public ResponseEntity<ApiResponse<List<RecruitmentStageDto>>> getStages(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<RecruitmentStageDto> stages = pipelineService.getStagesForCompany(companyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruitment stages retrieved successfully", stages));
    }

    @PostMapping("/stages")
    public ResponseEntity<ApiResponse<RecruitmentStageDto>> configureStage(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody RecruitmentStageDto stageDto,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        RecruitmentStageDto saved = pipelineService.configureStage(companyId, stageDto, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruitment stage configured successfully", saved));
    }

    @PostMapping("/move")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> moveStage(
            @Valid @RequestBody PipelineStageMoveRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = pipelineService.moveApplicationStage(
                request.getApplicationId(), request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application stage moved successfully", response));
    }

    @PostMapping("/applications/{id}/assign")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> assignRecruiter(
            @PathVariable Long id,
            @Valid @RequestBody RecruiterAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = pipelineService.assignRecruiter(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruiter assigned to application successfully", response));
    }

    @PostMapping("/applications/{id}/unassign")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> unassignRecruiter(
            @PathVariable Long id,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = pipelineService.unassignRecruiter(id, notes, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Recruiter unassigned from application successfully", response));
    }

    @PostMapping("/applications/{id}/evaluations")
    public ResponseEntity<ApiResponse<CandidateEvaluationResponse>> addEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody CandidateEvaluationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        CandidateEvaluationResponse response = pipelineService.addEvaluation(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate evaluation submitted successfully", response));
    }

    @GetMapping("/applications/{id}/evaluations")
    public ResponseEntity<ApiResponse<List<CandidateEvaluationResponse>>> getEvaluations(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<CandidateEvaluationResponse> evals = pipelineService.getEvaluations(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate evaluations retrieved successfully", evals));
    }

    @PutMapping("/evaluations/{evaluationId}")
    public ResponseEntity<ApiResponse<CandidateEvaluationResponse>> updateEvaluation(
            @PathVariable Long evaluationId,
            @Valid @RequestBody CandidateEvaluationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        CandidateEvaluationResponse response = pipelineService.updateEvaluation(evaluationId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate evaluation updated successfully", response));
    }

    // --- Module 62: Collaborative Pipeline & Candidate Workflow Endpoints ---

    @PostMapping("/applications/{id}/hiring-manager")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> assignHiringManager(
            @PathVariable Long id,
            @Valid @RequestBody HiringManagerAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = collaborationService.assignHiringManager(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring manager assigned successfully", response));
    }

    @PostMapping("/applications/{id}/hiring-manager/unassign")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> unassignHiringManager(
            @PathVariable Long id,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = collaborationService.unassignHiringManager(id, notes, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Hiring manager unassigned successfully", response));
    }

    @PostMapping("/applications/{id}/comments")
    public ResponseEntity<ApiResponse<ApplicationCommentDto>> addComment(
            @PathVariable Long id,
            @Valid @RequestBody CreateApplicationCommentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationCommentDto response = collaborationService.addComment(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Internal collaboration comment added", response));
    }

    @GetMapping("/applications/{id}/comments")
    public ResponseEntity<ApiResponse<List<ApplicationCommentDto>>> getComments(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<ApplicationCommentDto> response = collaborationService.getComments(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Internal comments retrieved successfully", response));
    }

    @DeleteMapping("/applications/{id}/comments/{commentId}")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
            @PathVariable Long id,
            @PathVariable Long commentId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        collaborationService.deleteComment(id, commentId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Comment deleted successfully", null));
    }

    @PostMapping("/applications/{id}/tasks")
    public ResponseEntity<ApiResponse<ApplicationFollowupTaskDto>> createTask(
            @PathVariable Long id,
            @Valid @RequestBody CreateFollowupTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationFollowupTaskDto response = collaborationService.createTask(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Follow-up task created successfully", response));
    }

    @GetMapping("/applications/{id}/tasks")
    public ResponseEntity<ApiResponse<List<ApplicationFollowupTaskDto>>> getTasks(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<ApplicationFollowupTaskDto> response = collaborationService.getTasks(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Follow-up tasks retrieved successfully", response));
    }

    @PutMapping("/applications/{id}/tasks/{taskId}")
    public ResponseEntity<ApiResponse<ApplicationFollowupTaskDto>> updateTask(
            @PathVariable Long id,
            @PathVariable Long taskId,
            @RequestBody UpdateFollowupTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationFollowupTaskDto response = collaborationService.updateTask(id, taskId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Follow-up task updated successfully", response));
    }

    @PostMapping("/applications/{id}/tasks/{taskId}/complete")
    public ResponseEntity<ApiResponse<ApplicationFollowupTaskDto>> completeTask(
            @PathVariable Long id,
            @PathVariable Long taskId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationFollowupTaskDto response = collaborationService.completeTask(id, taskId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Task completed successfully", response));
    }

    @PostMapping("/applications/{id}/tasks/{taskId}/cancel")
    public ResponseEntity<ApiResponse<ApplicationFollowupTaskDto>> cancelTask(
            @PathVariable Long id,
            @PathVariable Long taskId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationFollowupTaskDto response = collaborationService.cancelTask(id, taskId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Task cancelled successfully", response));
    }

    @PostMapping("/applications/{id}/tags")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateTags(
            @PathVariable Long id,
            @RequestBody CandidateTagsUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = collaborationService.updateTags(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate tags updated successfully", response));
    }

    @PostMapping("/applications/{id}/next-action")
    public ResponseEntity<ApiResponse<JobApplicationResponse>> updateNextAction(
            @PathVariable Long id,
            @RequestBody NextActionUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        JobApplicationResponse response = collaborationService.updateNextAction(id, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Next action updated successfully", response));
    }

    @GetMapping("/applications/{id}/timeline")
    public ResponseEntity<ApiResponse<List<ApplicationTimelineEventDto>>> getTimeline(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<ApplicationTimelineEventDto> response = collaborationService.getTimeline(id, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application timeline retrieved successfully", response));
    }

    @PostMapping("/bulk/assign-collaborator")
    public ResponseEntity<ApiResponse<AtsBulkOperationResponse>> bulkAssign(
            @Valid @RequestBody CollaborativeBulkAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        AtsBulkOperationResponse response = collaborationService.executeBulkAssignment(request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Bulk assignment completed", response));
    }

    @PostMapping("/bulk/tags")
    public ResponseEntity<ApiResponse<AtsBulkOperationResponse>> bulkTags(
            @Valid @RequestBody CollaborativeBulkTagsRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        AtsBulkOperationResponse response = collaborationService.executeBulkTags(request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Bulk tags updated", response));
    }

    @PostMapping("/bulk/tasks")
    public ResponseEntity<ApiResponse<AtsBulkOperationResponse>> bulkTasks(
            @Valid @RequestBody CollaborativeBulkTaskRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        AtsBulkOperationResponse response = collaborationService.executeBulkTasks(request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Bulk tasks created", response));
    }
}
