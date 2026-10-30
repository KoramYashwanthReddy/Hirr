package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.recruitment.dto.CandidateScreeningEvaluationResultDto;
import com.hyrrapp.modules.recruitment.dto.ScreeningAssessmentDto;
import com.hyrrapp.modules.recruitment.dto.ScreeningAssessmentSubmitRequest;
import com.hyrrapp.modules.recruitment.dto.ScreeningCriteriaDto;
import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ScreeningWorkflowService {

    ScreeningCriteriaDto configureScreeningCriteria(Long companyId, Long jobId, ScreeningCriteriaDto dto, String username);

    ScreeningCriteriaDto getActiveCriteriaForJob(Long companyId, Long jobId);

    List<ScreeningCriteriaDto> getCriteriaVersionsForJob(Long companyId, Long jobId);

    ScreeningAssessmentDto submitAssessment(Long companyId, ScreeningAssessmentSubmitRequest request, String username);

    ScreeningAssessmentDto getAssessmentByApplication(Long companyId, Long applicationId);

    PageResponse<ScreeningAssessmentDto> getScreeningQueue(Long companyId, ScreeningAssessmentStatus status, Long reviewerId, Pageable pageable);

    CandidateScreeningEvaluationResultDto evaluateApplication(Long companyId, Long applicationId, String username);
}
