package com.hyrrapp.modules.referral.completeness.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.CompletenessRemediationDto;
import com.hyrrapp.modules.referral.completeness.dto.EvaluateCompletenessRequest;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.model.ValidationTriggerSource;

import java.util.List;

public interface ReferralResumeCompletenessService {

    ResumeCompletenessValidationDto evaluateCompleteness(EvaluateCompletenessRequest request, UserPrincipal principal);

    ResumeCompletenessValidationDto evaluateSubmissionCompleteness(Long referralSubmissionId, ValidationTriggerSource triggerSource, UserPrincipal principal);

    ResumeCompletenessValidationDto getCurrentValidation(Long referralSubmissionId, UserPrincipal principal);

    ResumeCompletenessValidationDto getValidationByReference(String validationReference, UserPrincipal principal);

    List<ResumeCompletenessValidationDto> getValidationHistory(Long referralSubmissionId, UserPrincipal principal);

    CompletenessRemediationDto getRemediationGuidance(Long referralSubmissionId, UserPrincipal principal);

    void invalidateStaleValidations(Long candidateUserId, Long documentId);
}

