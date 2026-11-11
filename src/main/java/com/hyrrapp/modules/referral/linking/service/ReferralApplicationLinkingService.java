package com.hyrrapp.modules.referral.linking.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.linking.dto.*;

import java.util.List;

public interface ReferralApplicationLinkingService {

    LinkageValidationResultDto validateLinkage(Long referralSubmissionId, Long jobApplicationId, UserPrincipal principal);

    ReferralApplicationLinkageDto linkReferralToApplication(LinkReferralApplicationRequest request, UserPrincipal principal);

    ReferralApplicationLinkageDto linkOnApplicationSubmission(Long jobApplicationId, Long candidateUserId, Long companyId, Long jobId, String referralToken);

    ApplicationAttributionSummaryDto getApplicationAttribution(Long jobApplicationId, UserPrincipal principal);

    List<ReferralApplicationLinkageDto> getReferralApplications(Long referralSubmissionId, UserPrincipal principal);

    ReferralApplicationLinkageDto getLinkageByReference(String linkageReference, UserPrincipal principal);

    List<LinkageConflictDto> getPendingConflictsForCompany(Long companyId, UserPrincipal principal);

    ReferralApplicationLinkageDto resolveLinkageConflict(Long conflictId, ResolveLinkageConflictRequest request, UserPrincipal principal);

    List<LinkageHistoryDto> getLinkageHistory(Long linkageId, UserPrincipal principal);
}

