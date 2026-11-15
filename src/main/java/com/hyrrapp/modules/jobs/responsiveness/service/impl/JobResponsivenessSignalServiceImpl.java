package com.hyrrapp.modules.jobs.responsiveness.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.jobs.responsiveness.classification.MeaningfulResponseClassifierService;
import com.hyrrapp.modules.jobs.responsiveness.classification.QualifyingResponseEvent;
import com.hyrrapp.modules.jobs.responsiveness.dto.HistoricalResponsivenessEvidenceDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.RecruiterResponseCommitmentDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.ResponsivenessMeasurementDetailDto;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponsivenessSnapshot;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceLevel;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponsivenessSnapshotRepository;
import com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobResponsivenessSignalServiceImpl implements JobResponsivenessSignalService {

    public static final int OBSERVATION_WINDOW_DAYS = 180;
    public static final int MIN_OBSERVATION_THRESHOLD = 3;

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final RecruiterResponseCommitmentService commitmentService;
    private final JobApplicationRepository jobApplicationRepository;
    private final MeaningfulResponseClassifierService classifierService;
    private final RecruiterResponsivenessSnapshotRepository snapshotRepository;

    @Override
    @Transactional(readOnly = true)
    public JobResponsivenessSignalDto resolveJobResponsivenessSignal(Long jobId) {
        if (jobId == null) {
            throw new ResourceNotFoundException("Job identifier is required");
        }
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        Long companyId = job.getCompanyId();
        String companyName = job.getCompany();
        if (companyId != null && (companyName == null || companyName.isBlank())) {
            companyName = companyRepository.findById(companyId).map(Company::getName).orElse("Enterprise Employer");
        }

        // 1. Resolve Effective Declared Commitment with Precedence (Job > Company)
        Optional<RecruiterResponseCommitment> effectiveCommitmentOpt =
                commitmentService.resolveEffectiveCommitmentEntity(jobId, companyId);

        RecruiterResponseCommitment effectiveCommitment = effectiveCommitmentOpt.orElse(null);
        String precedence = "NONE";
        if (effectiveCommitment != null) {
            precedence = effectiveCommitment.getScope() == CommitmentScope.JOB ? "JOB_SPECIFIC" : "COMPANY_WIDE";
        }

        // 2. Compute Historical Responsiveness Evidence from Verified Domain Records
        HistoricalResponsivenessEvidenceDto evidence = computeHistoricalEvidence(companyId, jobId, effectiveCommitment);

        // 3. Assemble User Presentation Labels
        return buildSignalDto(jobId, companyId, companyName, effectiveCommitment, precedence, evidence);
    }

    @Override
    @Transactional(readOnly = true)
    public JobResponsivenessSignalDto resolveCompanyResponsivenessSignal(Long companyId) {
        if (companyId == null) {
            throw new ResourceNotFoundException("Company identifier is required");
        }
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

        Optional<RecruiterResponseCommitment> companyCommitmentOpt =
                commitmentService.resolveEffectiveCommitmentEntity(null, companyId);

        RecruiterResponseCommitment commitment = companyCommitmentOpt.orElse(null);
        String precedence = commitment != null ? "COMPANY_WIDE" : "NONE";

        HistoricalResponsivenessEvidenceDto evidence = computeHistoricalEvidence(companyId, null, commitment);

        return buildSignalDto(null, companyId, company.getName(), commitment, precedence, evidence);
    }

    @Override
    @Transactional
    public HistoricalResponsivenessEvidenceDto computeHistoricalEvidence(
            Long companyId, Long jobId, RecruiterResponseCommitment activeCommitment) {

        if (companyId == null && jobId == null) {
            return HistoricalResponsivenessEvidenceDto.insufficient(0, OBSERVATION_WINDOW_DAYS);
        }

        LocalDateTime now = LocalDateTime.now();

        // Check if fresh pre-computed snapshot exists in repository before scanning raw records
        if (snapshotRepository != null && jobId != null) {
            try {
                Optional<RecruiterResponsivenessSnapshot> cachedSnapshot = snapshotRepository.findValidSnapshotForJob(jobId, OBSERVATION_WINDOW_DAYS, now);
                if (cachedSnapshot.isPresent()) {
                    return toEvidenceDto(cachedSnapshot.get());
                }
            } catch (Exception ex) {
                log.debug("Snapshot lookup failed for jobId {}: {}", jobId, ex.getMessage());
            }
        }
        if (snapshotRepository != null && companyId != null && jobId == null) {
            try {
                Optional<RecruiterResponsivenessSnapshot> cachedSnapshot = snapshotRepository.findValidSnapshotForCompany(companyId, OBSERVATION_WINDOW_DAYS, now);
                if (cachedSnapshot.isPresent()) {
                    return toEvidenceDto(cachedSnapshot.get());
                }
            } catch (Exception ex) {
                log.debug("Snapshot lookup failed for companyId {}: {}", companyId, ex.getMessage());
            }
        }

        LocalDateTime windowStart = now.minusDays(OBSERVATION_WINDOW_DAYS);

        // Fetch candidate applications in the observation window
        List<JobApplication> applications = Collections.emptyList();
        if (jobId != null) {
            try {
                applications = jobApplicationRepository.findByJobId(jobId, PageRequest.of(0, 500)).getContent();
            } catch (Exception ex) {
                log.debug("Could not query applications by jobId {}: {}", jobId, ex.getMessage());
            }
        }

        // Fallback to company-wide applications if job-level evidence is insufficient (< 3 applications)
        // Bound query to PageRequest.of(0, 100) to protect database memory under high tenant volume
        if (applications.size() < MIN_OBSERVATION_THRESHOLD && companyId != null) {
            try {
                applications = jobApplicationRepository.findByCompanyId(companyId, PageRequest.of(0, 100)).getContent();
            } catch (Exception ex) {
                log.debug("Could not query applications by companyId {}: {}", companyId, ex.getMessage());
            }
        }

        if (applications.isEmpty()) {
            return HistoricalResponsivenessEvidenceDto.insufficient(0, OBSERVATION_WINDOW_DAYS);
        }

        int totalApplicationsInWindow = 0;
        int eligibleApplicationsCount = 0;
        int respondedCount = 0;
        int unansweredCount = 0;
        int withdrawnCount = 0;
        List<Double> responseDurationsInDays = new ArrayList<>();
        List<Double> responseDurationsInHours = new ArrayList<>();

        for (JobApplication app : applications) {
            if (app.getCreatedAt() != null && app.getCreatedAt().isBefore(windowStart)) {
                continue;
            }

            totalApplicationsInWindow++;

            LocalDateTime submissionTime = app.getAppliedDate() != null
                    ? app.getAppliedDate().atStartOfDay()
                    : app.getCreatedAt();
            if (submissionTime == null) {
                continue;
            }

            // Exclude voluntary candidate withdrawals where no recruiter response ever occurred
            if (app.getStatus() == ApplicationStatus.WITHDRAWN) {
                boolean hasPriorResponse = classifierService.hasMeaningfulResponse(app, submissionTime);
                if (!hasPriorResponse) {
                    withdrawnCount++;
                    continue; // Excluded from the eligible denominator
                }
            }

            eligibleApplicationsCount++;

            Optional<QualifyingResponseEvent> firstResponseOpt = classifierService.findFirstMeaningfulResponse(app, submissionTime);
            if (firstResponseOpt.isPresent()) {
                QualifyingResponseEvent firstResponse = firstResponseOpt.get();
                LocalDateTime firstResponseTime = firstResponse.getEventTimestamp();
                if (firstResponseTime != null && !firstResponseTime.isBefore(submissionTime)) {
                    respondedCount++;
                    long durationMinutes = Duration.between(submissionTime, firstResponseTime).toMinutes();
                    double durationHours = Math.max(0.1, durationMinutes / 60.0);
                    double durationDays = Math.max(0.1, durationMinutes / (24.0 * 60.0));
                    responseDurationsInDays.add(durationDays);
                    responseDurationsInHours.add(durationHours);
                } else {
                    unansweredCount++;
                }
            } else {
                unansweredCount++;
            }
        }

        ResponsivenessEvidenceSufficiency sufficiency = ResponsivenessEvidenceSufficiency.fromSampleCount(eligibleApplicationsCount);
        PublicDisplayMode displayMode = PublicDisplayMode.fromSampleCount(eligibleApplicationsCount);

        if (eligibleApplicationsCount < MIN_OBSERVATION_THRESHOLD) {
            HistoricalResponsivenessEvidenceDto insufficientDto = HistoricalResponsivenessEvidenceDto.insufficient(eligibleApplicationsCount, OBSERVATION_WINDOW_DAYS);
            insufficientDto.setRespondedApplicationsCount(respondedCount);
            insufficientDto.setUnansweredApplicationsCount(unansweredCount);
            insufficientDto.setWithdrawnApplicationsCount(withdrawnCount);
            insufficientDto.setEligibleApplicationsCount(eligibleApplicationsCount);
            insufficientDto.setHistoricalResponseRatePct(eligibleApplicationsCount > 0 ? Math.round(((double) respondedCount / eligibleApplicationsCount * 100.0) * 10.0) / 10.0 : 0.0);
            return insufficientDto;
        }

        double responseRatePct = Math.round(((double) respondedCount / eligibleApplicationsCount * 100.0) * 10.0) / 10.0;
        Double medianDays = null;
        Double medianHours = null;
        Double averageDays = null;
        Double averageHours = null;
        Double complianceRatePct = null;

        if (!responseDurationsInDays.isEmpty()) {
            Collections.sort(responseDurationsInDays);
            Collections.sort(responseDurationsInHours);
            int size = responseDurationsInDays.size();

            double medD = (size % 2 == 1)
                    ? responseDurationsInDays.get(size / 2)
                    : (responseDurationsInDays.get((size / 2) - 1) + responseDurationsInDays.get(size / 2)) / 2.0;
            medianDays = Math.round(medD * 10.0) / 10.0;

            double medH = (size % 2 == 1)
                    ? responseDurationsInHours.get(size / 2)
                    : (responseDurationsInHours.get((size / 2) - 1) + responseDurationsInHours.get(size / 2)) / 2.0;
            medianHours = Math.round(medH * 10.0) / 10.0;

            double sumDays = responseDurationsInDays.stream().mapToDouble(Double::doubleValue).sum();
            averageDays = Math.round((sumDays / size) * 10.0) / 10.0;

            double sumHours = responseDurationsInHours.stream().mapToDouble(Double::doubleValue).sum();
            averageHours = Math.round((sumHours / size) * 10.0) / 10.0;

            if (activeCommitment != null) {
                double targetDays = activeCommitment.getExpectedDurationUnit()
                        .toApproximateCalendarDays(activeCommitment.getExpectedDurationValue());
                long compliant = responseDurationsInDays.stream()
                        .filter(d -> d <= targetDays)
                        .count();
                complianceRatePct = Math.round(((double) compliant / size * 100.0) * 10.0) / 10.0;
            }
        }

        ResponsivenessEvidenceLevel level = ResponsivenessEvidenceLevel.fromSampleCount(eligibleApplicationsCount);
        String caveatText = (displayMode == PublicDisplayMode.LIMITED_CAVEAT)
                ? "Based on a limited sample of " + eligibleApplicationsCount + " applications over the past " + OBSERVATION_WINDOW_DAYS + " days. Interpret with caution as variance may be high."
                : "Calculated from verified candidate-facing events across " + eligibleApplicationsCount + " applications over the past " + OBSERVATION_WINDOW_DAYS + " days.";

        HistoricalResponsivenessEvidenceDto evidenceDto = HistoricalResponsivenessEvidenceDto.builder()
                .hasSufficientEvidence(true)
                .evidenceLevel(level)
                .evidenceLevelLabel(level.getLabel())
                .evidenceDescription("Calculated from " + eligibleApplicationsCount + " candidate applications (" + respondedCount + " responded, " + unansweredCount + " unanswered) over the past " + OBSERVATION_WINDOW_DAYS + " days.")
                .totalApplicationsObserved(eligibleApplicationsCount)
                .eligibleApplicationsCount(eligibleApplicationsCount)
                .respondedApplicationsCount(respondedCount)
                .unansweredApplicationsCount(unansweredCount)
                .withdrawnApplicationsCount(withdrawnCount)
                .historicalResponseRatePct(responseRatePct)
                .medianResponseDays(medianDays)
                .medianResponseHours(medianHours)
                .averageResponseDays(averageDays)
                .averageResponseHours(averageHours)
                .complianceRatePct(complianceRatePct)
                .observationPeriodDays(OBSERVATION_WINDOW_DAYS)
                .evidenceSufficiency(sufficiency)
                .publicDisplayMode(displayMode)
                .isPubliclyDisplayable(displayMode != PublicDisplayMode.SUPPRESSED)
                .evidenceCaveatText(caveatText)
                .build();

        // Materialize / snapshot for audit and fast cached retrieval
        try {
            saveSnapshot(companyId, jobId, evidenceDto);
        } catch (Exception ex) {
            log.debug("Failed to record responsiveness snapshot: {}", ex.getMessage());
        }

        return evidenceDto;
    }

    @Override
    @Transactional(readOnly = true)
    public ResponsivenessMeasurementDetailDto getDetailedMeasurement(Long jobId, Long companyId) {
        JobPosting job = (jobId != null) ? jobPostingRepository.findById(jobId).orElse(null) : null;
        if (companyId == null && job != null) {
            companyId = job.getCompanyId();
        }
        Company company = (companyId != null) ? companyRepository.findById(companyId).orElse(null) : null;
        String companyName = job != null && job.getCompany() != null ? job.getCompany() : (company != null ? company.getName() : "Enterprise Company");

        Optional<RecruiterResponseCommitment> commitmentOpt = commitmentService.resolveEffectiveCommitmentEntity(jobId, companyId);
        RecruiterResponseCommitment commitment = commitmentOpt.orElse(null);

        HistoricalResponsivenessEvidenceDto evidence = computeHistoricalEvidence(companyId, jobId, commitment);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime windowStart = now.minusDays(OBSERVATION_WINDOW_DAYS);

        return ResponsivenessMeasurementDetailDto.builder()
                .jobId(jobId)
                .companyId(companyId)
                .companyName(companyName)
                .observationWindowDays(OBSERVATION_WINDOW_DAYS)
                .observationWindowStart(windowStart)
                .observationWindowEnd(now)
                .totalApplicationsInWindow(evidence.getTotalApplicationsObserved())
                .eligibleApplicationsCount(evidence.getEligibleApplicationsCount())
                .respondedApplicationsCount(evidence.getRespondedApplicationsCount())
                .unansweredApplicationsCount(evidence.getUnansweredApplicationsCount())
                .withdrawnApplicationsCount(evidence.getWithdrawnApplicationsCount())
                .responseRatePct(evidence.getHistoricalResponseRatePct())
                .medianFirstResponseDays(evidence.getMedianResponseDays())
                .medianFirstResponseHours(evidence.getMedianResponseHours())
                .averageFirstResponseDays(evidence.getAverageResponseDays())
                .averageFirstResponseHours(evidence.getAverageResponseHours())
                .complianceRatePct(evidence.getComplianceRatePct())
                .commitmentStatus(commitment != null ? commitment.getStatus().name() : "NO_COMMITMENT")
                .commitmentTargetFormatted(commitment != null ? commitment.formatDuration() : null)
                .evidenceSufficiency(evidence.getEvidenceSufficiency())
                .evidenceSufficiencyLabel(evidence.getEvidenceSufficiency() != null ? evidence.getEvidenceSufficiency().getLabel() : null)
                .publicDisplayMode(evidence.getPublicDisplayMode())
                .isPubliclyDisplayable(evidence.getIsPubliclyDisplayable())
                .evidenceCaveatText(evidence.getEvidenceCaveatText())
                .methodologyExplanation("Measured strictly over the rolling 180-day window. Qualifying events require verified recruiter actions (status advancement beyond APPLIED, recruiter direct messaging, or interview invitation). Voluntary candidate withdrawals are excluded from the eligible denominator. Unanswered applications are factored into the response rate but excluded from duration medians.")
                .calculatedAt(now)
                .build();
    }

    private void saveSnapshot(Long companyId, Long jobId, HistoricalResponsivenessEvidenceDto evidence) {
        if (companyId == null) return;
        RecruiterResponsivenessSnapshot snapshot = RecruiterResponsivenessSnapshot.builder()
                .companyId(companyId)
                .jobId(jobId)
                .observationWindowDays(OBSERVATION_WINDOW_DAYS)
                .totalApplicationsObserved(evidence.getTotalApplicationsObserved() != null ? evidence.getTotalApplicationsObserved() : 0)
                .eligibleApplicationsCount(evidence.getEligibleApplicationsCount() != null ? evidence.getEligibleApplicationsCount() : 0)
                .respondedApplicationsCount(evidence.getRespondedApplicationsCount() != null ? evidence.getRespondedApplicationsCount() : 0)
                .unansweredApplicationsCount(evidence.getUnansweredApplicationsCount() != null ? evidence.getUnansweredApplicationsCount() : 0)
                .withdrawnApplicationsCount(evidence.getWithdrawnApplicationsCount() != null ? evidence.getWithdrawnApplicationsCount() : 0)
                .responseRatePct(evidence.getHistoricalResponseRatePct() != null ? BigDecimal.valueOf(evidence.getHistoricalResponseRatePct()).setScale(2, RoundingMode.HALF_UP) : null)
                .medianResponseDays(evidence.getMedianResponseDays() != null ? BigDecimal.valueOf(evidence.getMedianResponseDays()).setScale(2, RoundingMode.HALF_UP) : null)
                .medianResponseHours(evidence.getMedianResponseHours() != null ? BigDecimal.valueOf(evidence.getMedianResponseHours()).setScale(2, RoundingMode.HALF_UP) : null)
                .averageResponseDays(evidence.getAverageResponseDays() != null ? BigDecimal.valueOf(evidence.getAverageResponseDays()).setScale(2, RoundingMode.HALF_UP) : null)
                .averageResponseHours(evidence.getAverageResponseHours() != null ? BigDecimal.valueOf(evidence.getAverageResponseHours()).setScale(2, RoundingMode.HALF_UP) : null)
                .complianceRatePct(evidence.getComplianceRatePct() != null ? BigDecimal.valueOf(evidence.getComplianceRatePct()).setScale(2, RoundingMode.HALF_UP) : null)
                .evidenceSufficiency(evidence.getEvidenceSufficiency() != null ? evidence.getEvidenceSufficiency() : ResponsivenessEvidenceSufficiency.NO_DATA)
                .publicDisplayMode(evidence.getPublicDisplayMode() != null ? evidence.getPublicDisplayMode() : PublicDisplayMode.SUPPRESSED)
                .isPubliclyDisplayable(Boolean.TRUE.equals(evidence.getIsPubliclyDisplayable()))
                .evidenceCaveatText(evidence.getEvidenceCaveatText())
                .calculatedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(6))
                .build();

        snapshotRepository.save(snapshot);
    }

    private HistoricalResponsivenessEvidenceDto toEvidenceDto(RecruiterResponsivenessSnapshot s) {
        ResponsivenessEvidenceSufficiency sufficiency = s.getEvidenceSufficiency() != null
                ? s.getEvidenceSufficiency()
                : ResponsivenessEvidenceSufficiency.fromSampleCount(s.getEligibleApplicationsCount() != null ? s.getEligibleApplicationsCount() : 0);
        ResponsivenessEvidenceLevel level = ResponsivenessEvidenceLevel.fromSampleCount(s.getEligibleApplicationsCount() != null ? s.getEligibleApplicationsCount() : 0);

        return HistoricalResponsivenessEvidenceDto.builder()
                .hasSufficientEvidence(s.getEligibleApplicationsCount() != null && s.getEligibleApplicationsCount() >= MIN_OBSERVATION_THRESHOLD)
                .evidenceLevel(level)
                .evidenceLevelLabel(level.getLabel())
                .evidenceDescription("Calculated from " + s.getEligibleApplicationsCount() + " candidate applications (" + s.getRespondedApplicationsCount() + " responded, " + s.getUnansweredApplicationsCount() + " unanswered) over the past " + s.getObservationWindowDays() + " days.")
                .totalApplicationsObserved(s.getTotalApplicationsObserved())
                .eligibleApplicationsCount(s.getEligibleApplicationsCount())
                .respondedApplicationsCount(s.getRespondedApplicationsCount())
                .unansweredApplicationsCount(s.getUnansweredApplicationsCount())
                .withdrawnApplicationsCount(s.getWithdrawnApplicationsCount())
                .historicalResponseRatePct(s.getResponseRatePct() != null ? s.getResponseRatePct().doubleValue() : null)
                .medianResponseDays(s.getMedianResponseDays() != null ? s.getMedianResponseDays().doubleValue() : null)
                .medianResponseHours(s.getMedianResponseHours() != null ? s.getMedianResponseHours().doubleValue() : null)
                .averageResponseDays(s.getAverageResponseDays() != null ? s.getAverageResponseDays().doubleValue() : null)
                .averageResponseHours(s.getAverageResponseHours() != null ? s.getAverageResponseHours().doubleValue() : null)
                .complianceRatePct(s.getComplianceRatePct() != null ? s.getComplianceRatePct().doubleValue() : null)
                .observationPeriodDays(s.getObservationWindowDays())
                .evidenceSufficiency(sufficiency)
                .publicDisplayMode(s.getPublicDisplayMode())
                .isPubliclyDisplayable(Boolean.TRUE.equals(s.getIsPubliclyDisplayable()))
                .evidenceCaveatText(s.getEvidenceCaveatText())
                .build();
    }

    private JobResponsivenessSignalDto buildSignalDto(
            Long jobId, Long companyId, String companyName,
            RecruiterResponseCommitment commitment, String precedence,
            HistoricalResponsivenessEvidenceDto evidence) {

        boolean hasCommitment = commitment != null && commitment.isCurrentlyEffective(LocalDateTime.now());
        boolean hasEvidence = evidence != null && Boolean.TRUE.equals(evidence.getHasSufficientEvidence());
        PublicDisplayMode displayMode = evidence != null ? evidence.getPublicDisplayMode() : PublicDisplayMode.SUPPRESSED;
        boolean isDisplayable = evidence != null && Boolean.TRUE.equals(evidence.getIsPubliclyDisplayable());

        String displayLabel;
        String compactBadgeText;
        String compactBadgeType;

        if (hasCommitment && hasEvidence && displayMode != PublicDisplayMode.SUPPRESSED) {
            displayLabel = "Employer SLA: Responds within " + commitment.formatDuration() + " (" + evidence.getMedianResponseDays() + "d observed median)";
            compactBadgeText = "⚡ Responds in ~" + commitment.formatDuration();
            compactBadgeType = "COMMITMENT_HIGH";
        } else if (hasCommitment) {
            displayLabel = "Employer SLA: Responds within " + commitment.formatDuration();
            compactBadgeText = "⚡ Responds in " + commitment.formatDuration();
            compactBadgeType = "COMMITMENT_STANDARD";
        } else if (hasEvidence && displayMode != PublicDisplayMode.SUPPRESSED) {
            displayLabel = "Historical Responsiveness: " + evidence.getMedianResponseDays() + " days median (" + evidence.getHistoricalResponseRatePct() + "% response rate)";
            compactBadgeText = "⏱ ~" + evidence.getMedianResponseDays() + "d median response";
            compactBadgeType = "HISTORICAL_ONLY";
        } else {
            displayLabel = "No declared response commitment • Insufficient historical evidence";
            compactBadgeText = "Responsive data pending";
            compactBadgeType = "INSUFFICIENT_DATA";
        }

        return JobResponsivenessSignalDto.builder()
                .jobId(jobId)
                .companyId(companyId)
                .companyName(companyName)
                .hasDeclaredCommitment(hasCommitment)
                .declaredCommitment(hasCommitment ? RecruiterResponseCommitmentDto.fromEntity(commitment) : null)
                .commitmentPrecedence(precedence)
                .hasHistoricalEvidence(hasEvidence)
                .historicalEvidence(evidence)
                .displayLabel(displayLabel)
                .disclaimerText("Stated response commitments reflect active employer policy. Historical evidence is computed from verified recruitment events.")
                .compactBadgeText(compactBadgeText)
                .compactBadgeType(compactBadgeType)
                .publicDisplayMode(displayMode)
                .isPubliclyDisplayable(isDisplayable)
                .build();
    }
}
