package com.hyrrapp.modules.referral.tax.service;

import com.hyrrapp.modules.referral.tax.dto.*;
import com.hyrrapp.modules.referral.tax.enums.TaxClassificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ReferralTaxComplianceService {

    // ── Policy Management ──
    TaxPolicyDto createDraftPolicy(Long companyId, CreateTaxPolicyRequest request, Long actorUserId);

    TaxPolicyDto updateDraftPolicy(Long companyId, Long policyId, UpdateTaxPolicyRequest request, Long actorUserId);

    TaxPolicyDto submitPolicyForReview(Long companyId, Long policyId, Long actorUserId);

    TaxPolicyDto approvePolicy(Long companyId, Long policyId, Long actorUserId);

    TaxPolicyDto publishPolicy(Long companyId, Long policyId, Long actorUserId);

    TaxPolicyDto suspendPolicy(Long companyId, Long policyId, String reason, Long actorUserId);

    TaxPolicyDto retirePolicy(Long companyId, Long policyId, String reason, Long actorUserId);

    TaxPolicyDto getPolicyById(Long companyId, Long policyId);

    List<TaxPolicyVersionDto> getPolicyVersions(Long companyId, Long policyId);

    Page<TaxPolicyDto> getPolicies(Long companyId, Pageable pageable);

    // ── Recipient Tax Profiles ──
    RecipientTaxProfileDto getRecipientTaxProfile(Long companyId, Long recipientUserId);

    RecipientTaxProfileDto updateRecipientTaxProfile(Long companyId, Long recipientUserId, UpdateRecipientTaxProfileRequest request, Long actorUserId);

    RecipientTaxProfileDto verifyRecipientTaxDocumentation(Long companyId, Long recipientUserId, Long actorUserId, String notes);

    // ── Classification & Withholding ──
    RewardTaxClassificationDto classifyRewardTax(ClassifyRewardTaxRequest request, Long actorUserId);

    RewardTaxClassificationDto getClassificationByReference(Long companyId, String classificationReference);

    RewardTaxClassificationDto getClassificationByRewardObligation(Long companyId, String rewardObligationReference);

    RewardTaxClassificationDto reviewTaxClassification(Long companyId, String classificationReference, ReviewTaxClassificationRequest request, Long actorUserId);

    ComplianceClearanceDto verifyComplianceClearance(Long companyId, String rewardObligationReference);

    Page<RewardTaxClassificationDto> getClassifications(Long companyId, TaxClassificationStatus status, Pageable pageable);
}
