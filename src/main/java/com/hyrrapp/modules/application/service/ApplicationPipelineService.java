package com.hyrrapp.modules.application.service;

import com.hyrrapp.modules.application.dto.ApplicationPipelineResponse;
import com.hyrrapp.modules.application.dto.ApplicationPipelineSummaryResponse;
import com.hyrrapp.modules.application.dto.ApplicationStatusHistoryResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;

import java.util.List;

public interface ApplicationPipelineService {

    JobApplicationResponse updateStatus(Long applicationId, ApplicationStatus newStatus, String userEmail);

    JobApplicationResponse withdrawApplication(Long applicationId, String userEmail);

    JobApplicationResponse withdrawApplication(Long applicationId, String reason, String userEmail);

    JobApplicationResponse reopenApplication(Long applicationId, String userEmail);

    List<ApplicationStatusHistoryResponse> getStatusHistory(Long applicationId, String userEmail);

    ApplicationPipelineResponse getPipeline(String userEmail);

    ApplicationPipelineSummaryResponse getPipelineSummary(String userEmail);

    ApplicationPipelineResponse getAdminPipeline();
}
