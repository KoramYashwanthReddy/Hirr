package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineDetailDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineItemDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineSummaryDto;
import com.hyrrapp.modules.referral.dto.ReferralPipelineTimelineEventDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

/**
 * Service interface for Module 79: Recruiter Referral Pipeline Monitoring & Candidate Progress Management.
 */
public interface ReferralPipelineService {

    /**
     * Retrieves aggregated pipeline metrics for the recruiter's company.
     */
    RecruiterReferralPipelineSummaryDto getPipelineSummary(Authentication authentication, Long companyId);

    /**
     * Lists, filters, searches, and paginates referrals in the company pipeline.
     */
    Page<RecruiterReferralPipelineItemDto> listPipeline(
            Authentication authentication,
            Long companyId,
            String search,
            Long jobId,
            Long campaignId,
            String stage,
            Boolean attentionOnly,
            Pageable pageable
    );

    /**
     * Retrieves the comprehensive detail view of a referred candidate in the pipeline.
     */
    RecruiterReferralPipelineDetailDto getPipelineDetail(Authentication authentication, Long companyId, Long submissionId);

    /**
     * Retrieves the unified chronological progress timeline for a referral.
     */
    List<ReferralPipelineTimelineEventDto> getPipelineTimeline(Authentication authentication, Long companyId, Long submissionId);
}

