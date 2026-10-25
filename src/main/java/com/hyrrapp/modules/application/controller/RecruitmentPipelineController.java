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

    @GetMapping("/board")
    public ResponseEntity<ApiResponse<PipelineBoardResponse>> getPipelineBoard(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long assignedRecruiterId,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        PipelineBoardResponse board = pipelineService.getPipelineBoard(
                companyId, jobId, assignedRecruiterId, search, userPrincipal.getUsername());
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
}
