package com.hyrrapp.modules.referral.maturation.service;

import com.hyrrapp.modules.referral.maturation.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface ReferralRewardMaturationService {

    RetentionPolicyDto createRetentionPolicy(Long companyId, CreateRetentionPolicyRequest request, Authentication authentication);

    RetentionPolicyDto getEffectiveRetentionPolicy(Long companyId, Long campaignId);

    Page<RetentionPolicyDto> getRetentionPolicies(Long companyId, Pageable pageable, Authentication authentication);

    RewardMaturationEvaluationResultDto evaluatePayableMaturation(
            Long companyId,
            Long payableId,
            EvaluatePayableMaturationRequest request,
            Authentication authentication
    );

    BatchMaturationExecutionSummaryDto evaluateCompanyOverdueMaturationBatch(
            Long companyId,
            int batchLimit,
            Authentication authentication
    );

    BatchMaturationExecutionSummaryDto executeScheduledMaturationRun(int batchLimit);

    Page<RewardMaturationEvaluationResultDto> getMaturationRecords(
            Long companyId,
            Pageable pageable,
            Authentication authentication
    );
}

