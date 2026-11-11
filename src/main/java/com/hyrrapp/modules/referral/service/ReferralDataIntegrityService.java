package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralQuarantineRecordEntity;
import com.hyrrapp.modules.referral.model.ReferralDefectCategory;
import com.hyrrapp.modules.referral.model.ReferralRemediationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

/**
 * Service interface for Module 09: Referral Data Integrity, Backward Compatibility & Migration Safety.
 */
public interface ReferralDataIntegrityService {

    ReferralIntegrityOverviewDto getIntegrityOverview(Authentication authentication, Long companyId);

    ReferralIntegrityAuditResultDto runIntegrityAuditSweep(Authentication authentication, Long companyId, boolean autoRemediateSafeDefects);

    Page<ReferralQuarantineRecordDto> getQuarantinedRecords(
            Authentication authentication,
            Long companyId,
            ReferralRemediationStatus status,
            Pageable pageable
    );

    ReferralQuarantineRecordDto getQuarantineRecordByUuid(Authentication authentication, String quarantineUuid);

    ReferralQuarantineRecordDto remediateQuarantinedRecord(
            Authentication authentication,
            String quarantineUuid,
            ReferralQuarantineRemediationRequest request
    );

    ReferralQuarantineRecordEntity quarantineRecord(
            String entityType,
            Long recordId,
            Long companyId,
            ReferralDefectCategory defectCategory,
            String description,
            String payloadSnapshot
    );

    void validateSubmissionIntegrity(
            Long companyId,
            Long campaignId,
            Long referrerUserId,
            Long candidateUserId,
            String candidateEmail,
            Long jobId,
            Long referralLinkId
    );
}

