package com.hyrrapp.modules.jobs.quality;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Enterprise Production Implementation of JobQualityEvaluationService (Module 14).
 * Evaluates job freshness, staleness boundaries, and multi-dimensional field completeness.
 *
 * Guarantees:
 * - Single source of truth across Search, Details, and Recommendations.
 * - Separation of lifecycle availability from information staleness.
 * - Safe handling of missing, future, and undisclosed fields.
 * - Deterministic boundary testing via injectable java.time.Clock.
 */
@Slf4j
@Service
public class JobQualityEvaluationServiceImpl implements JobQualityEvaluationService {

    public static final String POLICY_VERSION = "v1.4.0";

    @Getter
    @Setter
    private Clock clock = Clock.systemDefaultZone();

    @Getter
    @Setter
    @Value("${hyrrapp.jobs.quality.freshness-threshold-days:30}")
    private int freshnessThresholdDays = 30;

    @Override
    public JobInformationQualityDto evaluateQuality(JobPosting job) {
        return evaluateQuality(job, this.clock);
    }

    @Override
    public JobInformationQualityDto evaluateQuality(JobPosting job, Clock evaluationClock) {
        Clock activeClock = evaluationClock != null ? evaluationClock : this.clock;
        LocalDateTime now = LocalDateTime.now(activeClock);

        if (job == null) {
            return JobInformationQualityDto.builder()
                    .freshnessStatus(JobFreshnessStatus.UNKNOWN)
                    .completenessStatus(JobCompletenessStatus.UNEVALUABLE)
                    .completenessScore(0)
                    .evaluatedAt(now)
                    .policyVersion(POLICY_VERSION)
                    .freshnessReasonCodes(List.of("RECORD_NULL"))
                    .completenessReasonCodes(List.of("RECORD_NULL"))
                    .build();
        }

        // 1. FRESHNESS & STALENESS EVALUATION
        JobFreshnessEvaluationResult freshnessResult = evaluateFreshness(job, now);

        // 2. DATA COMPLETENESS EVALUATION
        JobCompletenessEvaluationResult completenessResult = evaluateCompleteness(job);

        return JobInformationQualityDto.builder()
                .jobId(job.getId())
                .freshnessStatus(freshnessResult.status)
                .freshnessEvidenceAt(freshnessResult.evidenceTimestamp)
                .freshnessAgeDays(freshnessResult.ageDays)
                .freshnessReasonCodes(freshnessResult.reasonCodes)
                .completenessStatus(completenessResult.status)
                .completenessScore(completenessResult.score)
                .completenessReasonCodes(completenessResult.reasonCodes)
                .missingFields(completenessResult.missingFields)
                .evaluatedAt(now)
                .policyVersion(POLICY_VERSION)
                .build();
    }

    private JobFreshnessEvaluationResult evaluateFreshness(JobPosting job, LocalDateTime now) {
        List<String> reasons = new ArrayList<>();
        String lifecycle = job.getStatus() != null ? job.getStatus().toUpperCase() : "DRAFT";

        // Non-discoverable states bypass active freshness scoring
        if ("ARCHIVED".equals(lifecycle) || "REJECTED".equals(lifecycle) || "DRAFT".equals(lifecycle)) {
            reasons.add("LIFECYCLE_NON_DISCOVERABLE");
            return new JobFreshnessEvaluationResult(JobFreshnessStatus.NOT_APPLICABLE, null, null, reasons);
        }

        // Determine authoritative freshness evidence timestamp
        // Priority order:
        // 1. approvedAt (Requisition reviewed and approved by authorized corporate officer)
        // 2. publishedAt (Official listing publication event)
        // 3. createdAt (Initial requisition creation timestamp if approved at creation)
        LocalDateTime evidenceAt = null;
        if (job.getApprovedAt() != null) {
            evidenceAt = job.getApprovedAt();
            reasons.add("EVIDENCE_SOURCE_APPROVAL");
        } else if (job.getPublishedAt() != null) {
            evidenceAt = job.getPublishedAt();
            reasons.add("EVIDENCE_SOURCE_PUBLICATION");
        } else if (job.getCreatedAt() != null) {
            evidenceAt = job.getCreatedAt();
            reasons.add("EVIDENCE_SOURCE_CREATION");
        }

        if (evidenceAt == null) {
            reasons.add("MISSING_FRESHNESS_EVIDENCE");
            return new JobFreshnessEvaluationResult(JobFreshnessStatus.UNKNOWN, null, null, reasons);
        }

        // Future timestamp protection: evidence later than current clock cannot imply super-freshness
        if (evidenceAt.isAfter(now)) {
            log.warn("Future-dated freshness evidence detected for job id={}: evidenceAt={}, clockNow={}",
                    job.getId(), evidenceAt, now);
            reasons.add("FUTURE_TIMESTAMP_ANOMALOUS");
            return new JobFreshnessEvaluationResult(JobFreshnessStatus.UNKNOWN, evidenceAt, 0L, reasons);
        }

        long ageDays = Duration.between(evidenceAt, now).toDays();

        // Exact boundary evaluation: ageDays <= threshold is FRESH; ageDays > threshold is STALE
        if (ageDays <= freshnessThresholdDays) {
            reasons.add("WITHIN_FRESHNESS_POLICY");
            return new JobFreshnessEvaluationResult(JobFreshnessStatus.FRESH, evidenceAt, ageDays, reasons);
        } else {
            reasons.add("FRESHNESS_THRESHOLD_EXCEEDED");
            return new JobFreshnessEvaluationResult(JobFreshnessStatus.STALE, evidenceAt, ageDays, reasons);
        }
    }

    private JobCompletenessEvaluationResult evaluateCompleteness(JobPosting job) {
        List<String> missingFields = new ArrayList<>();
        List<String> reasons = new ArrayList<>();

        int totalWeight = 10;
        int earnedWeight = 0;

        // 1. Job Title (Mandatory, Weight: 1)
        if (job.getTitle() != null && !job.getTitle().trim().isBlank()) {
            earnedWeight++;
        } else {
            missingFields.add("title");
        }

        // 2. Description (Mandatory, Weight: 1, min length 20 chars)
        if (job.getDescription() != null && job.getDescription().trim().length() >= 20) {
            earnedWeight++;
        } else {
            missingFields.add("description");
        }

        // 3. Company Association (Mandatory, Weight: 1)
        if (job.getCompanyId() != null || (job.getCompany() != null && !job.getCompany().trim().isBlank())) {
            earnedWeight++;
        } else {
            missingFields.add("company");
        }

        // 4. Employment Type (Mandatory, Weight: 1)
        if (job.getEmploymentType() != null && !job.getEmploymentType().trim().isBlank()) {
            earnedWeight++;
        } else {
            missingFields.add("employmentType");
        }

        // 5. Workplace Mode & Location (Conditional, Weight: 1)
        String workMode = job.getWorkMode() != null ? job.getWorkMode() : job.getWorkplaceType();
        boolean isRemote = workMode != null && workMode.equalsIgnoreCase("Remote");
        boolean hasLocation = job.getLocation() != null && !job.getLocation().trim().isBlank();
        if (isRemote || hasLocation) {
            earnedWeight++;
        } else {
            missingFields.add("location");
            reasons.add("ONSITE_LOCATION_REQUIRED");
        }

        // 6. Experience Requirements (Recommended, Weight: 1)
        if (job.getMinExperienceYears() != null || (job.getExperienceLevel() != null && !job.getExperienceLevel().isBlank())) {
            earnedWeight++;
        } else {
            missingFields.add("experienceRequirements");
        }

        // 7. Skills & Qualifications (Recommended, Weight: 1)
        boolean hasSkills = (job.getSkills() != null && !job.getSkills().isBlank())
                || (job.getRequiredSkills() != null && !job.getRequiredSkills().isBlank())
                || (job.getRequiredQualifications() != null && !job.getRequiredQualifications().isBlank());
        if (hasSkills) {
            earnedWeight++;
        } else {
            missingFields.add("skillsOrQualifications");
        }

        // 8. Department / Category (Recommended, Weight: 1)
        if ((job.getDepartment() != null && !job.getDepartment().isBlank()) || job.getCategoryId() != null) {
            earnedWeight++;
        } else {
            missingFields.add("departmentOrCategory");
        }

        // 9. Compensation Disclosure Integrity (Weight: 1)
        // Legitimate non-disclosure (isSalaryDisclosed = false) is valid and NOT marked missing/invalid
        boolean salarySpecified = (job.getSalaryMin() != null && job.getSalaryMax() != null)
                || (job.getSalaryRange() != null && !job.getSalaryRange().isBlank());
        boolean undisclosedByDesign = Boolean.FALSE.equals(job.getIsSalaryDisclosed());

        if (salarySpecified || undisclosedByDesign) {
            earnedWeight++;
        } else {
            missingFields.add("compensation");
            reasons.add("COMPENSATION_NOT_SPECIFIED");
        }

        // 10. Role Responsibilities / Structured Outline (Recommended, Weight: 1)
        if (job.getResponsibilities() != null && !job.getResponsibilities().trim().isBlank()) {
            earnedWeight++;
        } else {
            missingFields.add("responsibilities");
        }

        int score = (int) Math.round(((double) earnedWeight / (double) totalWeight) * 100.0);

        // Classify Completeness Status
        JobCompletenessStatus status;
        boolean hasCoreMandatory = (job.getTitle() != null && !job.getTitle().trim().isBlank())
                && (job.getDescription() != null && job.getDescription().trim().length() >= 20)
                && (job.getCompanyId() != null || (job.getCompany() != null && !job.getCompany().trim().isBlank()))
                && (isRemote || hasLocation);

        if (!hasCoreMandatory) {
            status = JobCompletenessStatus.INCOMPLETE;
            reasons.add("CORE_MANDATORY_FIELDS_MISSING");
        } else if (missingFields.isEmpty()) {
            status = JobCompletenessStatus.COMPLETE;
            reasons.add("ALL_DIMENSIONS_SATISFIED");
        } else {
            status = JobCompletenessStatus.PARTIALLY_COMPLETE;
            reasons.add("OPTIONAL_OR_RECOMMENDED_INFORMATION_MISSING");
        }

        return new JobCompletenessEvaluationResult(status, score, reasons, missingFields);
    }

    private record JobFreshnessEvaluationResult(
            JobFreshnessStatus status,
            LocalDateTime evidenceTimestamp,
            Long ageDays,
            List<String> reasonCodes
    ) {}

    private record JobCompletenessEvaluationResult(
            JobCompletenessStatus status,
            int score,
            List<String> reasonCodes,
            List<String> missingFields
    ) {}
}

