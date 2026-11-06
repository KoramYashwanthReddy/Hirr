package com.hyrrapp.modules.resumeintelligence.candidate.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.CandidateResumeIntelligenceDashboardDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceDetailDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;

public interface CandidateResumeIntelligenceService {

    /**
     * Retrieves unified dashboard metrics and list of candidate resumes with current processing and review statuses.
     */
    CandidateResumeIntelligenceDashboardDto getDashboard(UserPrincipal principal);

    /**
     * Retrieves aggregated intelligence for a specific resume document, including metadata, processing stages,
     * quality diagnostics, structured extractions, staging review state, and profile enrichment.
     */
    ResumeIntelligenceDetailDto getResumeIntelligenceDetail(UserPrincipal principal, Long documentId);

    /**
     * Triggers a safe retry for a failed resume processing job.
     */
    ResumeProcessingJobDto retryProcessing(UserPrincipal principal, Long documentId);
}

