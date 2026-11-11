package com.hyrrapp.modules.referral.consent.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.consent.dto.*;

import java.util.List;

public interface CandidateConsentService {

    CandidateConsentDto captureConsent(CaptureConsentRequest request, String clientIp, String userAgent, UserPrincipal principal);

    CandidateConsentDto withdrawConsent(Long consentId, WithdrawConsentRequest request, String clientIp, String userAgent, UserPrincipal principal);

    CandidateConsentDto getConsentById(Long consentId, UserPrincipal principal);

    List<CandidateConsentDto> getConsentsForCandidate(Long candidateUserId, UserPrincipal principal);

    List<CandidateConsentDto> getConsentsForApplication(Long applicationId, UserPrincipal principal);

    ReferralDisclosureDto recordReferralDisclosure(Long applicationId, Long referralSubmissionId, Long candidateUserId, Long referrerUserId, String referrerDisplayName, Long campaignId, String campaignName, String noticeText);

    ReferralDisclosureDto acknowledgeReferralDisclosure(AcknowledgeDisclosureRequest request, String clientIp, String userAgent, UserPrincipal principal);

    ReferralDisclosureDto getDisclosureByApplicationId(Long applicationId, UserPrincipal principal);
}

