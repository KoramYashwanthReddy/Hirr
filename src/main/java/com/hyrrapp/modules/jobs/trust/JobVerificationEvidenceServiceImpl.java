package com.hyrrapp.modules.jobs.trust;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Production implementation of Module 32 Verification Evidence Resolution.
 * Grounded in authoritative repository records for:
 * - CompanyVerificationRepository (Company Verification)
 * - CompanyMemberRepository (Recruiter Authorization)
 * - JobPostingRepository (Job Authenticity & Moderation)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobVerificationEvidenceServiceImpl implements JobVerificationEvidenceService {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final CompanyVerificationRepository companyVerificationRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public JobVerificationEvidenceDto resolveVerificationEvidence(Long jobId) {
        if (jobId == null) {
            throw new ResourceNotFoundException("Job posting ID must not be null");
        }
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found with id: " + jobId));
        return resolveVerificationEvidence(job);
    }

    @Override
    @Transactional(readOnly = true)
    public JobVerificationEvidenceDto resolveVerificationEvidence(JobPosting job) {
        if (job == null) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        List<String> reasonCodes = new ArrayList<>();
        List<TrustProvenanceRecord> provenanceRecords = new ArrayList<>();
        boolean hasConflict = false;

        // -------------------------------------------------------------
        // 1. Employer Identity & Verification Evidence
        // -------------------------------------------------------------
        JobVerificationEvidenceDto.EmployerVerificationEvidence empEvidence;
        String companyName = job.getCompany() != null ? job.getCompany() : "Company";
        Long companyId = job.getCompanyId();

        if (companyId != null) {
            Optional<Company> compOpt = companyRepository.findById(companyId);
            if (compOpt.isPresent()) {
                Company c = compOpt.get();
                if (c.getName() != null && !c.getName().isBlank()) {
                    companyName = c.getName();
                }

                Optional<CompanyVerification> verifOpt = companyVerificationRepository.findByCompanyId(companyId);
                if (verifOpt.isPresent()) {
                    CompanyVerification cv = verifOpt.get();
                    VerificationStatus vStatus = cv.getStatus();

                    if (vStatus == VerificationStatus.APPROVED) {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("VERIFIED")
                                .badgeText("Verified Employer")
                                .isVerified(true)
                                .emailDomainVerified(cv.isEmailVerified())
                                .businessWebsiteVerified(cv.isWebsiteVerified())
                                .domainMatched(cv.isDomainMatched())
                                .verifiedAt(cv.getReviewedAt() != null ? cv.getReviewedAt() : cv.getUpdatedAt())
                                .reviewMethod("OFFICIAL_BUSINESS_REGISTRATION")
                                .limitations("Platform verification confirms legal business registration and corporate domain control. It does not independently guarantee specific hiring decisions.")
                                .build();
                        reasonCodes.add(TrustReasonCode.COMPANY_VERIFIED_BY_AUTHORITY);
                        provenanceRecords.add(TrustProvenanceRecord.builder()
                                .signalName("COMPANY_VERIFICATION")
                                .authoritativeSource("CompanyVerificationRepository")
                                .sourceEntityId(cv.getId())
                                .sourceEntityType("CompanyVerification")
                                .evidenceTimestamp(cv.getReviewedAt() != null ? cv.getReviewedAt() : cv.getUpdatedAt())
                                .verificationRule("OFFICIAL_BUSINESS_REGISTRATION")
                                .isCurrentValid(true)
                                .notes("Company verification approved by administrative review")
                                .build());
                    } else if (vStatus == VerificationStatus.UNDER_REVIEW || vStatus == VerificationStatus.VERIFICATION_PENDING
                            || vStatus == VerificationStatus.SUBMITTED || vStatus == VerificationStatus.EMAIL_PENDING
                            || vStatus == VerificationStatus.ADDITIONAL_INFO_REQUIRED) {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("PENDING_REVIEW")
                                .badgeText("Verification Pending")
                                .isVerified(false)
                                .emailDomainVerified(cv.isEmailVerified())
                                .businessWebsiteVerified(cv.isWebsiteVerified())
                                .domainMatched(cv.isDomainMatched())
                                .verifiedAt(null)
                                .reviewMethod("PENDING_ADMINISTRATIVE_REVIEW")
                                .limitations("Employer verification has been submitted and is currently undergoing review.")
                                .build();
                        reasonCodes.add("COMPANY_VERIFICATION_PENDING");
                    } else if (vStatus == VerificationStatus.REJECTED) {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("REJECTED")
                                .badgeText("Verification Rejected")
                                .isVerified(false)
                                .emailDomainVerified(cv.isEmailVerified())
                                .businessWebsiteVerified(cv.isWebsiteVerified())
                                .domainMatched(cv.isDomainMatched())
                                .verifiedAt(null)
                                .reviewMethod("ADMINISTRATIVE_REJECTION")
                                .limitations("Employer credentials did not satisfy verification requirements.")
                                .build();
                        reasonCodes.add("COMPANY_VERIFICATION_REJECTED");
                    } else if (vStatus == VerificationStatus.SUSPENDED) {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("SUSPENDED")
                                .badgeText("Verification Suspended")
                                .isVerified(false)
                                .emailDomainVerified(cv.isEmailVerified())
                                .businessWebsiteVerified(cv.isWebsiteVerified())
                                .domainMatched(cv.isDomainMatched())
                                .verifiedAt(null)
                                .reviewMethod("SECURITY_SUSPENSION")
                                .limitations("Employer verification is temporarily suspended pending compliance review.")
                                .build();
                        reasonCodes.add("COMPANY_VERIFICATION_SUSPENDED");
                        hasConflict = true;
                    } else {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("UNVERIFIED")
                                .badgeText("Unverified Employer")
                                .isVerified(false)
                                .emailDomainVerified(false)
                                .businessWebsiteVerified(false)
                                .domainMatched(false)
                                .verifiedAt(null)
                                .reviewMethod("STANDARD_REGISTRATION")
                                .limitations("Employer has not completed corporate business verification.")
                                .build();
                        reasonCodes.add(TrustReasonCode.COMPANY_UNVERIFIED);
                    }
                } else {
                    // Fallback to company-level status field if verification row absent
                    boolean isCompVerified = "VERIFIED".equalsIgnoreCase(c.getVerification())
                            || "VERIFIED".equalsIgnoreCase(c.getVerificationStatus());
                    if (isCompVerified) {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("VERIFIED")
                                .badgeText("Verified Employer")
                                .isVerified(true)
                                .emailDomainVerified(true)
                                .businessWebsiteVerified(c.getWebsite() != null && !c.getWebsite().isBlank())
                                .domainMatched(c.getDomain() != null && !c.getDomain().isBlank())
                                .verifiedAt(c.getUpdatedAt() != null ? c.getUpdatedAt() : c.getCreatedAt())
                                .reviewMethod("ADMINISTRATIVE_VERIFICATION")
                                .limitations("Platform verification confirms legal business registration and corporate domain control.")
                                .build();
                        reasonCodes.add(TrustReasonCode.COMPANY_VERIFIED_BY_AUTHORITY);
                    } else {
                        empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                                .status("UNVERIFIED")
                                .badgeText("Unverified Employer")
                                .isVerified(false)
                                .emailDomainVerified(false)
                                .businessWebsiteVerified(false)
                                .domainMatched(false)
                                .verifiedAt(null)
                                .reviewMethod("STANDARD_REGISTRATION")
                                .limitations("Employer has not completed corporate business verification.")
                                .build();
                        reasonCodes.add(TrustReasonCode.COMPANY_UNVERIFIED);
                    }
                }
            } else {
                empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                        .status("NOT_ASSOCIATED")
                        .badgeText("Independent Posting")
                        .isVerified(false)
                        .emailDomainVerified(false)
                        .businessWebsiteVerified(false)
                        .domainMatched(false)
                        .verifiedAt(null)
                        .reviewMethod("NONE")
                        .limitations("This job posting is not linked to an enterprise company profile.")
                        .build();
                reasonCodes.add(TrustReasonCode.COMPANY_NOT_ASSOCIATED);
            }
        } else {
            empEvidence = JobVerificationEvidenceDto.EmployerVerificationEvidence.builder()
                    .status("NOT_ASSOCIATED")
                    .badgeText("Independent Posting")
                    .isVerified(false)
                    .emailDomainVerified(false)
                    .businessWebsiteVerified(false)
                    .domainMatched(false)
                    .verifiedAt(null)
                    .reviewMethod("NONE")
                    .limitations("This job posting is not linked to an enterprise company profile.")
                    .build();
            reasonCodes.add(TrustReasonCode.COMPANY_NOT_ASSOCIATED);
        }

        // -------------------------------------------------------------
        // 2. Recruiter Identity & Authorization Evidence
        // -------------------------------------------------------------
        JobVerificationEvidenceDto.RecruiterAuthorizationEvidence recruiterEvidence = null;

        if (companyId != null) {
            Optional<CompanyMember> memberOpt = Optional.empty();
            if (job.getUserId() != null) {
                memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, job.getUserId());
            }

            if (memberOpt.isEmpty() && job.getPostedBy() != null && !job.getPostedBy().isBlank()) {
                Optional<User> uOpt = userRepository.findByEmail(job.getPostedBy().trim().toLowerCase());
                if (uOpt.isPresent()) {
                    memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, uOpt.get().getId());
                }
            }

            if (memberOpt.isPresent()) {
                CompanyMember cm = memberOpt.get();
                User u = cm.getUser();
                String recName = (u != null && u.getFirstName() != null)
                        ? (u.getFirstName() + (u.getLastName() != null ? " " + u.getLastName() : "")).trim()
                        : (job.getPostedBy() != null ? job.getPostedBy() : "Hiring Team Member");

                String recTitle = cm.getTitle() != null && !cm.getTitle().isBlank()
                        ? cm.getTitle()
                        : (cm.getRole() != null ? cm.getRole().name().replace("_", " ") : "Talent Acquisition");

                String avatarUrl = (u != null && u.getUserProfile() != null) ? u.getUserProfile().getProfilePhotoUrl() : null;

                if (cm.getStatus() == CompanyMemberStatus.ACTIVE) {
                    recruiterEvidence = JobVerificationEvidenceDto.RecruiterAuthorizationEvidence.builder()
                            .hasRecruiter(true)
                            .name(recName)
                            .title(recTitle)
                            .companyName(companyName)
                            .authorizationStatus("AUTHORIZED")
                            .authorizationBadge("Authorized Company Representative")
                            .isAuthorized(true)
                            .role(cm.getRole() != null ? cm.getRole().name() : "RECRUITER")
                            .joinedAt(cm.getCreatedAt())
                            .identityVerificationStatus("COMPANY_AFFILIATED")
                            .avatarUrl(avatarUrl)
                            .limitations("Recruiter is an active, authorized member of the employer organization. Personal identity verification is company-delegated.")
                            .build();
                    reasonCodes.add(TrustReasonCode.PUBLISHER_AUTHORIZED);
                    provenanceRecords.add(TrustProvenanceRecord.builder()
                            .signalName("RECRUITER_AUTHORIZATION")
                            .authoritativeSource("CompanyMemberRepository")
                            .sourceEntityId(cm.getId())
                            .sourceEntityType("CompanyMember")
                            .evidenceTimestamp(cm.getUpdatedAt() != null ? cm.getUpdatedAt() : cm.getCreatedAt())
                            .verificationRule("ACTIVE_COMPANY_MEMBERSHIP")
                            .isCurrentValid(true)
                            .notes("Recruiter active and authorized to represent employer")
                            .build());
                } else if (cm.getStatus() == CompanyMemberStatus.INVITED || cm.getStatus() == CompanyMemberStatus.PENDING) {
                    recruiterEvidence = JobVerificationEvidenceDto.RecruiterAuthorizationEvidence.builder()
                            .hasRecruiter(true)
                            .name(recName)
                            .title(recTitle)
                            .companyName(companyName)
                            .authorizationStatus("PENDING_INVITATION")
                            .authorizationBadge("Authorization Pending")
                            .isAuthorized(false)
                            .role(cm.getRole() != null ? cm.getRole().name() : "RECRUITER")
                            .joinedAt(cm.getCreatedAt())
                            .identityVerificationStatus("UNVERIFIED")
                            .avatarUrl(avatarUrl)
                            .limitations("Recruiter invitation to the company organization is pending acceptance.")
                            .build();
                    reasonCodes.add("RECRUITER_AUTHORIZATION_PENDING");
                } else if (cm.getStatus() == CompanyMemberStatus.SUSPENDED || cm.getStatus() == CompanyMemberStatus.REMOVED || cm.getStatus() == CompanyMemberStatus.DELETED) {
                    recruiterEvidence = JobVerificationEvidenceDto.RecruiterAuthorizationEvidence.builder()
                            .hasRecruiter(true)
                            .name(recName)
                            .title(recTitle)
                            .companyName(companyName)
                            .authorizationStatus("REVOKED")
                            .authorizationBadge("Authorization Revoked")
                            .isAuthorized(false)
                            .role(cm.getRole() != null ? cm.getRole().name() : "RECRUITER")
                            .joinedAt(cm.getCreatedAt())
                            .identityVerificationStatus("REVOKED")
                            .avatarUrl(avatarUrl)
                            .limitations("Recruiter membership with this company has been suspended or revoked.")
                            .build();
                    reasonCodes.add(TrustReasonCode.PUBLISHER_MEMBERSHIP_REVOKED);
                    hasConflict = true;
                } else {
                    recruiterEvidence = JobVerificationEvidenceDto.RecruiterAuthorizationEvidence.builder()
                            .hasRecruiter(true)
                            .name(recName)
                            .title(recTitle)
                            .companyName(companyName)
                            .authorizationStatus("UNVERIFIED")
                            .authorizationBadge("Unverified Representative")
                            .isAuthorized(false)
                            .role(cm.getRole() != null ? cm.getRole().name() : "MEMBER")
                            .joinedAt(cm.getCreatedAt())
                            .identityVerificationStatus("UNVERIFIED")
                            .avatarUrl(avatarUrl)
                            .limitations("Recruiter membership status cannot be authoritatively validated.")
                            .build();
                    reasonCodes.add(TrustReasonCode.PUBLISHER_UNVERIFIED);
                }
            } else if (job.getPostedBy() != null && !job.getPostedBy().isBlank()) {
                recruiterEvidence = JobVerificationEvidenceDto.RecruiterAuthorizationEvidence.builder()
                        .hasRecruiter(true)
                        .name(job.getPostedBy())
                        .title("Job Poster")
                        .companyName(companyName)
                        .authorizationStatus("UNVERIFIED")
                        .authorizationBadge("Standard Poster")
                        .isAuthorized(false)
                        .role("POSTER")
                        .joinedAt(job.getCreatedAt())
                        .identityVerificationStatus("UNVERIFIED")
                        .avatarUrl(null)
                        .limitations("Poster is not linked to an active company member record.")
                        .build();
                reasonCodes.add(TrustReasonCode.PUBLISHER_UNVERIFIED);
            }
        }

        if (recruiterEvidence == null) {
            recruiterEvidence = JobVerificationEvidenceDto.RecruiterAuthorizationEvidence.builder()
                    .hasRecruiter(false)
                    .authorizationStatus("NOT_SPECIFIED")
                    .authorizationBadge("Company Listing")
                    .isAuthorized(false)
                    .identityVerificationStatus("UNVERIFIED")
                    .limitations("No specific recruiter has been publicly linked to this job posting.")
                    .build();
        }

        // -------------------------------------------------------------
        // 3. Job Authenticity & Moderation Evidence
        // -------------------------------------------------------------
        String approvalStatus = job.getApprovalStatus() != null ? job.getApprovalStatus() : "APPROVED";
        String lifecycleStatus = job.getStatus() != null ? job.getStatus() : "ACTIVE";
        LocalDateTime publishedAt = job.getPublishedAt() != null ? job.getPublishedAt() : job.getCreatedAt();
        boolean isDirectEmployer = companyId != null;

        String authenticityStatus;
        String authBadge;
        boolean isAuthenticityConfirmed;

        if ("APPROVED".equalsIgnoreCase(approvalStatus) && isDirectEmployer && ("ACTIVE".equalsIgnoreCase(lifecycleStatus) || "CLOSED".equalsIgnoreCase(lifecycleStatus))) {
            authenticityStatus = "AUTHENTICITY_CONFIRMED";
            authBadge = "Authenticity Confirmed";
            isAuthenticityConfirmed = true;
            reasonCodes.add(TrustReasonCode.JOB_LIFECYCLE_ACTIVE);
            provenanceRecords.add(TrustProvenanceRecord.builder()
                    .signalName("JOB_AUTHENTICITY")
                    .authoritativeSource("JobPostingRepository")
                    .sourceEntityId(job.getId())
                    .sourceEntityType("JobPosting")
                    .evidenceTimestamp(publishedAt)
                    .verificationRule("DIRECT_EMPLOYER_PUBLISHED")
                    .isCurrentValid(true)
                    .notes("Job published under verified employer credentials")
                    .build());
        } else if ("PENDING_APPROVAL".equalsIgnoreCase(approvalStatus)) {
            authenticityStatus = "UNDER_REVIEW";
            authBadge = "Under Review";
            isAuthenticityConfirmed = false;
            reasonCodes.add(TrustReasonCode.JOB_UNAPPROVED);
        } else if ("PAUSED".equalsIgnoreCase(lifecycleStatus)) {
            authenticityStatus = "RESTRICTED";
            authBadge = "Restricted";
            isAuthenticityConfirmed = false;
            reasonCodes.add("JOB_PAUSED");
        } else {
            authenticityStatus = "UNAPPROVED";
            authBadge = "Unapproved Listing";
            isAuthenticityConfirmed = false;
            reasonCodes.add(TrustReasonCode.JOB_UNAPPROVED);
        }

        JobVerificationEvidenceDto.JobAuthenticityEvidence authEvidence = JobVerificationEvidenceDto.JobAuthenticityEvidence.builder()
                .authenticityStatus(authenticityStatus)
                .badgeText(authBadge)
                .isAuthenticityConfirmed(isAuthenticityConfirmed)
                .approvalStatus(approvalStatus)
                .lifecycleStatus(lifecycleStatus)
                .publishedAt(publishedAt)
                .isDirectEmployerPost(isDirectEmployer)
                .limitations("Authenticity confirms this posting originated from authorized employer credentials. HirrApp will never request fees, bank passwords, or financial transactions.")
                .build();

        // -------------------------------------------------------------
        // 4. Trust Summary Synthesis
        // -------------------------------------------------------------
        String summaryLabel;
        if (Boolean.TRUE.equals(empEvidence.getIsVerified()) && isAuthenticityConfirmed) {
            summaryLabel = "Verified Employer & Authenticity Confirmed";
        } else if (Boolean.TRUE.equals(empEvidence.getIsVerified())) {
            summaryLabel = "Verified Employer";
        } else if ("PENDING_REVIEW".equals(empEvidence.getStatus())) {
            summaryLabel = "Verification Pending";
        } else if ("REJECTED".equals(empEvidence.getStatus())) {
            summaryLabel = "Verification Rejected";
        } else if ("SUSPENDED".equals(empEvidence.getStatus())) {
            summaryLabel = "Verification Suspended";
        } else if (isAuthenticityConfirmed) {
            summaryLabel = "Authenticity Confirmed";
        } else if ("UNDER_REVIEW".equals(authenticityStatus)) {
            summaryLabel = "Under Authenticity Review";
        } else {
            summaryLabel = "Standard Listing";
        }

        String overallAssessment;
        if (hasConflict) {
            overallAssessment = "CONFLICTING_EVIDENCE";
        } else if (Boolean.TRUE.equals(empEvidence.getIsVerified()) && isAuthenticityConfirmed) {
            overallAssessment = "CONSISTENT_EVIDENCE";
        } else {
            overallAssessment = "LIMITED_EVIDENCE";
        }

        return JobVerificationEvidenceDto.builder()
                .jobId(job.getId())
                .companyId(companyId)
                .companyName(companyName)
                .employerVerification(empEvidence)
                .recruiterAuthorization(recruiterEvidence)
                .jobAuthenticity(authEvidence)
                .trustBadgeLabel(summaryLabel)
                .overallAssessment(overallAssessment)
                .hasConflictingSignals(hasConflict)
                .reasonCodes(reasonCodes)
                .provenanceRecords(provenanceRecords)
                .evaluatedAt(now)
                .build();
    }
}
