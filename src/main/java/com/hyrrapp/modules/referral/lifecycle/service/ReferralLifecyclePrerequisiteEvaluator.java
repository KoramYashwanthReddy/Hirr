package com.hyrrapp.modules.referral.lifecycle.service;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.completeness.dto.ResumeCompletenessValidationDto;
import com.hyrrapp.modules.referral.completeness.model.CompletenessEligibilityStatus;
import com.hyrrapp.modules.referral.completeness.service.ReferralResumeCompletenessService;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleValidationCode;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionDefinition;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Validates business preconditions for referral lifecycle transitions.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReferralLifecyclePrerequisiteEvaluator {

    private final ObjectProvider<ReferralResumeCompletenessService> completenessServiceProvider;
    private final ObjectProvider<ReferralApplicationLinkageRepository> linkageRepositoryProvider;
    private final ObjectProvider<JobApplicationRepository> jobApplicationRepositoryProvider;

    public record PrerequisiteEvaluationResult(
            boolean satisfied,
            ReferralLifecycleValidationCode validationCode,
            String failureReason,
            List<String> unresolvedPrerequisites
    ) {
        public static PrerequisiteEvaluationResult ok() {
            return new PrerequisiteEvaluationResult(true, ReferralLifecycleValidationCode.VALID, null, List.of());
        }

        public static PrerequisiteEvaluationResult fail(ReferralLifecycleValidationCode code, String reason) {
            return new PrerequisiteEvaluationResult(false, code, reason, List.of(reason));
        }
    }

    /**
     * Evaluates all business prerequisites for a transition.
     */
    public PrerequisiteEvaluationResult evaluate(
            ReferralSubmissionEntity submission,
            ReferralTransitionDefinition transition,
            String reason,
            UserPrincipal principal
    ) {
        List<String> unresolved = new ArrayList<>();

        // Reason check
        if (transition.isRequiresReason() && (reason == null || reason.trim().isEmpty())) {
            return PrerequisiteEvaluationResult.fail(
                    ReferralLifecycleValidationCode.REASON_REQUIRED,
                    "A valid business reason or justification is mandatory for transition: " + transition.getTransitionId()
            );
        }

        ReferralTransitionId tid = transition.getTransitionId();

        // 1. Candidate Acceptance
        if (tid == ReferralTransitionId.TR_CANDIDATE_ACCEPT) {
            if (principal != null && !isRecruiterOrAdmin(principal)) {
                boolean isCandidateUser = submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(principal.getId());
                boolean isCandidateEmail = submission.getCandidateEmail() != null && submission.getCandidateEmail().equalsIgnoreCase(principal.getEmail());
                if (!isCandidateUser && !isCandidateEmail) {
                    return PrerequisiteEvaluationResult.fail(
                            ReferralLifecycleValidationCode.UNAUTHORIZED_ROLE,
                            "Only the referred candidate or an authorized recruiter can accept this referral"
                    );
                }
            }
        }

        // 2. Resume Eligibility Gate (Module 29)
        if (tid == ReferralTransitionId.TR_MARK_ELIGIBLE) {
            ReferralResumeCompletenessService completenessService = completenessServiceProvider.getIfAvailable();
            if (completenessService != null) {
                try {
                    ResumeCompletenessValidationDto val = completenessService.getCurrentValidation(submission.getId(), null);
                    if (val != null && val.getEligibilityStatus() == CompletenessEligibilityStatus.INELIGIBLE) {
                        return PrerequisiteEvaluationResult.fail(
                                ReferralLifecycleValidationCode.RESUME_ELIGIBILITY_GATE_UNMET,
                                "Resume does not meet completeness criteria: " + val.getCompletenessStatus() + " / " + val.getEligibilityStatus()
                        );
                    }
                } catch (Exception ex) {
                    log.warn("Could not check current completeness for referral {}: {}", submission.getId(), ex.getMessage());
                }
            }
        }

        // 3. Application Linkage Check (Module 30)
        if (tid == ReferralTransitionId.TR_LINK_APPLICATION || tid == ReferralTransitionId.TR_START_RECRUITMENT || tid == ReferralTransitionId.TR_COMPLETE) {
            boolean hasLinkedApplication = false;
            if (submission.getJobApplicationId() != null) {
                hasLinkedApplication = true;
            } else {
                ReferralApplicationLinkageRepository linkageRepo = linkageRepositoryProvider.getIfAvailable();
                if (linkageRepo != null) {
                    hasLinkedApplication = linkageRepo.findFirstByReferralSubmissionIdAndIsAuthoritativeTrue(submission.getId()).isPresent();
                }
            }

            if (tid == ReferralTransitionId.TR_LINK_APPLICATION && !hasLinkedApplication) {
                // If attempting to mark application linked but neither repository nor submission has application id
                return PrerequisiteEvaluationResult.fail(
                        ReferralLifecycleValidationCode.APPLICATION_NOT_LINKED,
                        "No recruitment job application is linked to this referral (Module 30)"
                );
            }

            if ((tid == ReferralTransitionId.TR_START_RECRUITMENT || tid == ReferralTransitionId.TR_COMPLETE) && !hasLinkedApplication) {
                return PrerequisiteEvaluationResult.fail(
                        ReferralLifecycleValidationCode.APPLICATION_NOT_LINKED,
                        "An authoritative recruitment application must be linked before recruitment progression or completion"
                );
            }
        }

        return PrerequisiteEvaluationResult.ok();
    }

    private boolean isRecruiterOrAdmin(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) return false;
        return principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN") ||
                               a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                               a.getAuthority().equals("ROLE_RECRUITER") ||
                               a.getAuthority().equals("ROLE_COMPANY_ADMIN"));
    }
}

