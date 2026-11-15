package com.hyrrapp.modules.jobs.trust;

import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import com.hyrrapp.modules.jobs.quality.JobCompletenessStatus;
import com.hyrrapp.modules.jobs.quality.JobFreshnessStatus;
import com.hyrrapp.modules.jobs.quality.JobInformationQualityDto;
import com.hyrrapp.modules.jobs.quality.JobQualityEvaluationService;
import com.hyrrapp.modules.jobs.repository.IndividualPosterVerificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Production implementation of Module 15 Trust Consistency Validation Service.
 * Reconciles trust claims against authoritative domain records:
 * - CompanyRepository for employer verification
 * - IndividualPosterVerificationRepository for recruiter authorization
 * - JobPosting for lifecycle & expiration
 * - JobQualityEvaluationService for freshness and completeness
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TrustConsistencyValidationServiceImpl implements TrustConsistencyValidationService {

    public static final String POLICY_VERSION = "v15.0-trust-consistency";

    private final CompanyRepository companyRepository;
    private final IndividualPosterVerificationRepository posterVerificationRepository;
    private final ObjectProvider<JobQualityEvaluationService> qualityEvaluationServiceProvider;

    @Override
    public JobTrustAssessmentDto evaluateTrustConsistency(JobPosting job) {
        return evaluateTrustConsistency(job, Clock.systemUTC());
    }

    @Override
    public JobTrustAssessmentDto evaluateTrustConsistency(JobPosting job, Clock clock) {
        LocalDateTime now = LocalDateTime.now(clock);

        if (job == null || job.getId() == null) {
            return JobTrustAssessmentDto.builder()
                    .jobId(job != null ? job.getId() : null)
                    .companyStatus("UNVERIFIED")
                    .publisherStatus("NOT_FOUND")
                    .jobLifecycleStatus("UNAPPROVED")
                    .freshnessStatus(JobFreshnessStatus.UNKNOWN.name())
                    .completenessStatus(JobCompletenessStatus.UNEVALUABLE.name())
                    .consistencyStatus("UNKNOWN")
                    .overallAssessment(TrustReasonCode.UNABLE_TO_EVALUATE)
                    .reasonCodes(List.of(TrustReasonCode.UNABLE_TO_EVALUATE))
                    .provenanceRecords(new ArrayList<>())
                    .evaluatedAt(now)
                    .policyVersion(POLICY_VERSION)
                    .build();
        }

        List<String> reasonCodes = new ArrayList<>();
        List<TrustProvenanceRecord> provenanceRecords = new ArrayList<>();
        boolean hasConflict = false;

        // 1. Company Trust Reconciliation
        String companyStatus;
        if (job.getCompanyId() != null) {
            Optional<Company> compOpt = companyRepository.findById(job.getCompanyId());
            if (compOpt.isPresent()) {
                Company c = compOpt.get();
                boolean isAuthoritativeVerified = "VERIFIED".equalsIgnoreCase(c.getVerification())
                        || "VERIFIED".equalsIgnoreCase(c.getVerificationStatus());

                if (isAuthoritativeVerified) {
                    companyStatus = "VERIFIED";
                    reasonCodes.add(TrustReasonCode.COMPANY_VERIFIED_BY_AUTHORITY);
                    provenanceRecords.add(TrustProvenanceRecord.builder()
                            .signalName("COMPANY_VERIFICATION")
                            .authoritativeSource("CompanyRepository")
                            .sourceEntityId(c.getId())
                            .sourceEntityType("Company")
                            .evidenceTimestamp(c.getUpdatedAt() != null ? c.getUpdatedAt() : c.getCreatedAt())
                            .verificationRule("OFFICIAL_BUSINESS_REGISTRATION")
                            .isCurrentValid(true)
                            .notes("Company verified via authoritative entity record")
                            .build());

                    // Check for mismatch: if job says isCompanyVerified=false but company is verified
                    if (Boolean.FALSE.equals(job.getIsCompanyVerified())) {
                        reasonCodes.add(TrustReasonCode.COMPANY_STATUS_MISMATCH);
                        hasConflict = true;
                    }
                } else {
                    companyStatus = "UNVERIFIED";
                    reasonCodes.add(TrustReasonCode.COMPANY_UNVERIFIED);
                    if (Boolean.TRUE.equals(job.getIsCompanyVerified())) {
                        // Critical conflict: Job claims company is verified, but company record is UNVERIFIED!
                        reasonCodes.add(TrustReasonCode.COMPANY_STATUS_MISMATCH);
                        hasConflict = true;
                    }
                }
            } else {
                companyStatus = "NOT_ASSOCIATED";
                reasonCodes.add(TrustReasonCode.COMPANY_NOT_ASSOCIATED);
                if (Boolean.TRUE.equals(job.getIsCompanyVerified())) {
                    reasonCodes.add(TrustReasonCode.COMPANY_STATUS_MISMATCH);
                    hasConflict = true;
                }
            }
        } else {
            companyStatus = "NOT_ASSOCIATED";
            reasonCodes.add(TrustReasonCode.COMPANY_NOT_ASSOCIATED);
            if (Boolean.TRUE.equals(job.getIsCompanyVerified())) {
                reasonCodes.add(TrustReasonCode.COMPANY_STATUS_MISMATCH);
                hasConflict = true;
            }
        }

        // 2. Publisher Trust Reconciliation
        String publisherStatus;
        if (job.getUserId() != null) {
            Optional<IndividualPosterVerification> posterOpt = posterVerificationRepository.findByUserId(job.getUserId());
            if (posterOpt.isPresent()) {
                IndividualPosterVerification pv = posterOpt.get();
                if (pv.getStatus() == PosterVerificationStatus.VERIFIED && !pv.isExpired()) {
                    publisherStatus = "AUTHORIZED";
                    reasonCodes.add(TrustReasonCode.PUBLISHER_AUTHORIZED);
                    provenanceRecords.add(TrustProvenanceRecord.builder()
                            .signalName("PUBLISHER_AUTHORIZATION")
                            .authoritativeSource("IndividualPosterVerificationRepository")
                            .sourceEntityId(pv.getId())
                            .sourceEntityType("IndividualPosterVerification")
                            .evidenceTimestamp(pv.getReviewedAt() != null ? pv.getReviewedAt() : pv.getUpdatedAt())
                            .verificationRule("POSTER_IDENTITY_AND_QUOTA")
                            .isCurrentValid(true)
                            .notes("Publisher verified and authorized")
                            .build());
                } else if (pv.getStatus() == PosterVerificationStatus.REVOKED || pv.getStatus() == PosterVerificationStatus.SUSPENDED) {
                    publisherStatus = "REVOKED";
                    reasonCodes.add(TrustReasonCode.PUBLISHER_MEMBERSHIP_REVOKED);
                    hasConflict = true;
                    provenanceRecords.add(TrustProvenanceRecord.builder()
                            .signalName("PUBLISHER_AUTHORIZATION")
                            .authoritativeSource("IndividualPosterVerificationRepository")
                            .sourceEntityId(pv.getId())
                            .sourceEntityType("IndividualPosterVerification")
                            .evidenceTimestamp(pv.getUpdatedAt())
                            .verificationRule("POSTER_IDENTITY_AND_QUOTA")
                            .isCurrentValid(false)
                            .notes("Publisher membership revoked or suspended")
                            .build());
                } else {
                    publisherStatus = "UNVERIFIED";
                    reasonCodes.add(TrustReasonCode.PUBLISHER_UNVERIFIED);
                }
            } else {
                publisherStatus = "UNVERIFIED";
                reasonCodes.add(TrustReasonCode.PUBLISHER_UNVERIFIED);
            }
        } else {
            publisherStatus = "NOT_FOUND";
            reasonCodes.add(TrustReasonCode.PUBLISHER_NOT_FOUND);
        }

        // 3. Job Lifecycle & Expiration Reconciliation
        String lifecycleStatus;
        boolean isExpired = job.getExpiresAt() != null && job.getExpiresAt().isBefore(now);
        String jobStatusStr = job.getStatus() != null ? job.getStatus().toUpperCase() : "ACTIVE";

        if (isExpired) {
            lifecycleStatus = "EXPIRED";
            reasonCodes.add(TrustReasonCode.JOB_EXPIRED);
            if ("ACTIVE".equalsIgnoreCase(jobStatusStr)) {
                reasonCodes.add(TrustReasonCode.JOB_LIFECYCLE_MISMATCH);
                hasConflict = true;
            }
        } else if ("ACTIVE".equalsIgnoreCase(jobStatusStr)) {
            lifecycleStatus = "ACTIVE";
            reasonCodes.add(TrustReasonCode.JOB_LIFECYCLE_ACTIVE);
        } else if ("CLOSED".equalsIgnoreCase(jobStatusStr) || "ARCHIVED".equalsIgnoreCase(jobStatusStr)) {
            lifecycleStatus = "CLOSED";
            reasonCodes.add(TrustReasonCode.REVOKED_OR_CLOSED_EXPOSED);
        } else if ("PAUSED".equalsIgnoreCase(jobStatusStr)) {
            lifecycleStatus = "RESTRICTED";
        } else {
            lifecycleStatus = "UNAPPROVED";
            reasonCodes.add(TrustReasonCode.JOB_UNAPPROVED);
        }

        provenanceRecords.add(TrustProvenanceRecord.builder()
                .signalName("JOB_LIFECYCLE")
                .authoritativeSource("JobPosting")
                .sourceEntityId(job.getId())
                .sourceEntityType("JobPosting")
                .evidenceTimestamp(job.getPublishedAt() != null ? job.getPublishedAt() : job.getCreatedAt())
                .verificationRule("LIFECYCLE_AND_EXPIRATION")
                .isCurrentValid("ACTIVE".equals(lifecycleStatus))
                .notes("Evaluated status=" + lifecycleStatus)
                .build());

        // 4. Quality (Freshness & Completeness) Reconciliation via Module 14
        String freshnessStatus = JobFreshnessStatus.UNKNOWN.name();
        String completenessStatus = JobCompletenessStatus.UNEVALUABLE.name();

        JobQualityEvaluationService qualityService = qualityEvaluationServiceProvider.getIfAvailable();
        if (qualityService != null) {
            try {
                JobInformationQualityDto quality = qualityService.evaluateQuality(job, clock);
                if (quality != null) {
                    if (quality.getFreshnessStatus() != null) {
                        freshnessStatus = quality.getFreshnessStatus().name();
                        if (quality.getFreshnessStatus() == JobFreshnessStatus.FRESH) {
                            reasonCodes.add(TrustReasonCode.FRESHNESS_EVIDENCE_CONFIRMED);
                        } else if (quality.getFreshnessStatus() == JobFreshnessStatus.STALE) {
                            reasonCodes.add(TrustReasonCode.FRESHNESS_CLAIM_UNSUPPORTED);
                        }
                    }
                    if (quality.getCompletenessStatus() != null) {
                        completenessStatus = quality.getCompletenessStatus().name();
                        if (quality.getCompletenessStatus() == JobCompletenessStatus.COMPLETE) {
                            reasonCodes.add(TrustReasonCode.COMPLETENESS_CONFIRMED);
                        } else if (quality.getCompletenessStatus() == JobCompletenessStatus.INCOMPLETE) {
                            reasonCodes.add(TrustReasonCode.COMPLETENESS_CLAIM_MISMATCH);
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Failed to evaluate job quality during trust reconciliation: {}", ex.getMessage());
                reasonCodes.add(TrustReasonCode.DEPENDENCY_UNAVAILABLE);
            }
        }

        // 5. Synthesis: Consistency & Overall Assessment
        String consistencyStatus;
        String overallAssessment;

        if (hasConflict) {
            consistencyStatus = "CONFLICTING";
            overallAssessment = TrustReasonCode.CONFLICTING_EVIDENCE;
            reasonCodes.add(TrustReasonCode.CONFLICTING_EVIDENCE);
        } else {
            consistencyStatus = "CONSISTENT";
            boolean isStrongEvidence = "VERIFIED".equals(companyStatus) || "AUTHORIZED".equals(publisherStatus);
            if (isStrongEvidence) {
                overallAssessment = TrustReasonCode.CONSISTENT_EVIDENCE;
                reasonCodes.add(TrustReasonCode.CONSISTENT_EVIDENCE);
            } else {
                overallAssessment = TrustReasonCode.LIMITED_EVIDENCE;
                reasonCodes.add(TrustReasonCode.LIMITED_EVIDENCE);
            }
        }

        return JobTrustAssessmentDto.builder()
                .jobId(job.getId())
                .companyStatus(companyStatus)
                .publisherStatus(publisherStatus)
                .jobLifecycleStatus(lifecycleStatus)
                .freshnessStatus(freshnessStatus)
                .completenessStatus(completenessStatus)
                .consistencyStatus(consistencyStatus)
                .overallAssessment(overallAssessment)
                .reasonCodes(reasonCodes)
                .provenanceRecords(provenanceRecords)
                .evaluatedAt(now)
                .policyVersion(POLICY_VERSION)
                .build();
    }
}

