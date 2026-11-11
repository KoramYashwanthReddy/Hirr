package com.hyrrapp.modules.application.service;

import com.hyrrapp.modules.application.dto.*;

import java.util.List;
import java.util.Map;

/**
 * Service contract for Module 22: Recruitment Pipeline and Candidate Workflow.
 * Coordinates configurable stages, candidate movement, recruiter assignments,
 * evaluations, audit history, cache invalidation, and transactional outbox events.
 */
public interface RecruitmentPipelineService {

    /**
     * Retrieves the rich Kanban recruitment pipeline board with candidate cards grouped by stage.
     */
    PipelineBoardResponse getPipelineBoard(Long companyId, Long jobId, Long assignedRecruiterId, String search, String userEmail);

    /**
     * Retrieves the rich Kanban recruitment pipeline board supporting advanced multi-attribute filtering.
     */
    default PipelineBoardResponse getPipelineBoard(Long companyId, Long jobId, Long assignedRecruiterId, Long assignedHiringManagerId, String tag, Boolean overdueOnly, String search, String userEmail) {
        return getPipelineBoard(companyId, jobId, assignedRecruiterId, search, userEmail);
    }

    default PipelineBoardResponse getPipelineBoard(Long companyId, Long jobId, Long assignedRecruiterId,
                                                    Long assignedHiringManagerId, String tag, Boolean overdueOnly,
                                                    String search, int page, int size, String userEmail) {
        return getPipelineBoard(companyId, jobId, assignedRecruiterId, assignedHiringManagerId, tag, overdueOnly, search, userEmail);
    }

    /**
     * Resolves the active recruitment stages configured for a company (or platform defaults).
     */
    List<RecruitmentStageDto> getStagesForCompany(Long companyId, String userEmail);

    /**
     * Creates or updates a recruitment stage configuration for a company.
     */
    RecruitmentStageDto configureStage(Long companyId, RecruitmentStageDto stageDto, String userEmail);

    /**
     * Moves an application to a new stage in the recruitment pipeline, enforcing transitions and invariants.
     */
    JobApplicationResponse moveApplicationStage(Long applicationId, PipelineStageMoveRequest request, String userEmail);

    /**
     * Assigns an application to an authorized company recruiter or hiring manager.
     */
    JobApplicationResponse assignRecruiter(Long applicationId, RecruiterAssignmentRequest request, String userEmail);

    /**
     * Removes the recruiter assignment from an application.
     */
    JobApplicationResponse unassignRecruiter(Long applicationId, String notes, String userEmail);

    /**
     * Submits a confidential candidate evaluation/review record.
     */
    CandidateEvaluationResponse addEvaluation(Long applicationId, CandidateEvaluationRequest request, String userEmail);

    /**
     * Retrieves all confidential candidate evaluations for an application (recruiter/company only).
     */
    List<CandidateEvaluationResponse> getEvaluations(Long applicationId, String userEmail);

    /**
     * Updates an existing candidate evaluation.
     */
    CandidateEvaluationResponse updateEvaluation(Long evaluationId, CandidateEvaluationRequest request, String userEmail);

    /**
     * Computes legacy pipeline distribution stats for backward compatibility with existing tests and dashboards.
     */
    Map<String, Object> getLegacyPipelineStats(Long explicitCompanyId, String userEmail);
}
