package com.hyrrapp.search.eligibility;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Pure, deterministic evaluation engine for candidate eligibility matching (Module 67).
 * <p>
 * Zero AI, LLMs, or machine learning heuristics. Evaluates professional experience (with
 * overlapping interval deduplication), educational qualifications, certifications, and
 * employment eligibility against configured requisition rules.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CandidateEligibilityEngine {

    private final QualificationTaxonomyRegistry qualificationRegistry;
    private final EmploymentIntervalMerger intervalMerger;

    /**
     * Executes deterministic eligibility evaluation between candidate profile data and job requirements.
     */
    public CandidateEligibilityResponseDto evaluateEligibility(
            Long candidateId,
            Long jobId,
            String candidateName,
            String jobTitle,
            Double fallbackCandidateExperienceYears,
            List<EmploymentPeriodDto> employmentHistory,
            List<CandidateEducationInputDto> educations,
            List<CandidateCertificationInputDto> certifications,
            String candidateLocation,
            List<String> candidateWorkModes,
            List<String> candidateEmploymentTypes,
            JobEligibilityRequirementDto requirements,
            LocalDate referenceDate
    ) {
        if (referenceDate == null) {
            referenceDate = LocalDate.now();
        }

        List<EligibilityEvidenceItemDto> allEvidence = new ArrayList<>();
        List<String> missingInfoFields = new ArrayList<>();
        boolean anyMandatoryFailed = false;
        boolean anyMandatoryMissingInfo = false;
        boolean anyUnverifiedMandatory = false;

        // 1. Experience Evaluation
        ExperienceEvaluationResultDto expResult = evaluateExperience(
                fallbackCandidateExperienceYears,
                employmentHistory,
                requirements,
                referenceDate,
                allEvidence,
                missingInfoFields
        );
        if (expResult.getTotalExperienceStatus() == ExperienceMatchStatus.BELOW ||
                expResult.getRelevantExperienceStatus() == ExperienceMatchStatus.BELOW) {
            anyMandatoryFailed = true;
        } else if (expResult.getTotalExperienceStatus() == ExperienceMatchStatus.INSUFFICIENT_INFORMATION) {
            anyMandatoryMissingInfo = true;
        }

        // 2. Education Evaluation
        EducationEvaluationResultDto eduResult = evaluateEducation(
                educations,
                requirements,
                allEvidence,
                missingInfoFields
        );
        if (eduResult.getQualificationMatchStatus() == QualificationMatchStatus.QUALIFICATION_NOT_MET) {
            anyMandatoryFailed = true;
        } else if (eduResult.getQualificationMatchStatus() == QualificationMatchStatus.QUALIFICATION_NOT_PROVIDED) {
            if (requirements != null && requirements.getRequiredQualificationLevel() != null &&
                    requirements.getRequiredQualificationLevel() != QualificationLevel.NONE) {
                anyMandatoryMissingInfo = true;
            }
        } else if (eduResult.getQualificationMatchStatus() == QualificationMatchStatus.QUALIFICATION_UNVERIFIED) {
            anyUnverifiedMandatory = true;
        }

        // 3. Certification Evaluation
        CertificationEvaluationResultDto certResult = evaluateCertifications(
                certifications,
                requirements,
                referenceDate,
                allEvidence,
                missingInfoFields
        );
        if (certResult.getExpiredCount() > 0 ||
                (requirements != null && requirements.getRequiredCertifications() != null &&
                        certResult.getMatchedRequired() < certResult.getTotalRequired())) {
            anyMandatoryFailed = true;
        } else if (certResult.getUnverifiedCount() > 0) {
            anyUnverifiedMandatory = true;
        }

        // 4. Employment Type & Work Mode Evaluation
        evaluateEmploymentTypeAndWorkMode(
                candidateEmploymentTypes,
                candidateWorkModes,
                candidateLocation,
                requirements,
                allEvidence,
                missingInfoFields
        );

        // 5. Determine Overall Eligibility Status
        EligibilityStatus overallStatus;
        boolean hasAnyRequirements = hasConfiguredRequirements(requirements);

        if (!hasAnyRequirements) {
            overallStatus = EligibilityStatus.NOT_EVALUATED;
        } else if (anyMandatoryFailed) {
            overallStatus = EligibilityStatus.INELIGIBLE;
        } else if (anyMandatoryMissingInfo) {
            overallStatus = EligibilityStatus.INSUFFICIENT_INFORMATION;
        } else if (anyUnverifiedMandatory) {
            overallStatus = EligibilityStatus.POTENTIALLY_ELIGIBLE;
        } else {
            overallStatus = EligibilityStatus.ELIGIBLE;
        }

        boolean requiresManualReview = (overallStatus == EligibilityStatus.POTENTIALLY_ELIGIBLE ||
                overallStatus == EligibilityStatus.INSUFFICIENT_INFORMATION ||
                !missingInfoFields.isEmpty());

        return CandidateEligibilityResponseDto.builder()
                .candidateId(candidateId)
                .jobId(jobId)
                .candidateName(candidateName != null ? candidateName : "Candidate Profile")
                .jobTitle(jobTitle != null ? jobTitle : "Job Requisition")
                .overallStatus(overallStatus)
                .evaluationTimestamp(LocalDateTime.now())
                .requirementVersion("1.0.0")
                .experienceEvaluation(expResult)
                .educationEvaluation(eduResult)
                .certificationEvaluation(certResult)
                .evidenceItems(allEvidence)
                .missingInformationFields(missingInfoFields)
                .requiresManualReview(requiresManualReview)
                .build();
    }

    private ExperienceEvaluationResultDto evaluateExperience(
            Double fallbackExp,
            List<EmploymentPeriodDto> periods,
            JobEligibilityRequirementDto reqs,
            LocalDate refDate,
            List<EligibilityEvidenceItemDto> allEvidence,
            List<String> missingInfo
    ) {
        Double minTotal = (reqs != null && reqs.getMinTotalExperienceYears() != null) ? reqs.getMinTotalExperienceYears() : 0.0;
        Double maxTotal = (reqs != null && reqs.getMaxTotalExperienceYears() != null) ? reqs.getMaxTotalExperienceYears() : null;
        String relDomain = (reqs != null) ? reqs.getRelevantExperienceDomain() : null;
        Double minRelevant = (reqs != null && reqs.getMinRelevantExperienceYears() != null) ? reqs.getMinRelevantExperienceYears() : 0.0;

        Double evaluatedTotal = 0.0;
        Double evaluatedRelevant = 0.0;
        boolean overlapping = false;
        int deduplicatedMonths = 0;
        ExperienceMatchStatus totalStatus = ExperienceMatchStatus.NOT_SPECIFIED;
        ExperienceMatchStatus relevantStatus = ExperienceMatchStatus.NOT_SPECIFIED;

        if (periods != null && !periods.isEmpty()) {
            EmploymentIntervalMerger.ExperienceCalculationResult calc =
                    intervalMerger.calculateExperience(periods, relDomain, refDate);

            evaluatedTotal = calc.getTotalYears();
            evaluatedRelevant = calc.getRelevantYears();
            overlapping = calc.isOverlappingPeriodsDetected();
            deduplicatedMonths = calc.getDeduplicatedMonths();
        } else if (fallbackExp != null && fallbackExp >= 0) {
            evaluatedTotal = fallbackExp;
            evaluatedRelevant = 0.0; // Cannot infer relevant experience from scalar years alone!
        } else {
            missingInfo.add("employmentHistory");
            totalStatus = ExperienceMatchStatus.INSUFFICIENT_INFORMATION;
            relevantStatus = ExperienceMatchStatus.INSUFFICIENT_INFORMATION;
        }

        // Compare Total Experience
        if (totalStatus != ExperienceMatchStatus.INSUFFICIENT_INFORMATION) {
            if (minTotal > 0) {
                if (evaluatedTotal < minTotal) {
                    totalStatus = ExperienceMatchStatus.BELOW;
                } else if (evaluatedTotal >= (minTotal + 2.0)) {
                    totalStatus = ExperienceMatchStatus.EXCEEDS;
                } else {
                    totalStatus = ExperienceMatchStatus.MET;
                }
            } else {
                totalStatus = ExperienceMatchStatus.MET;
            }

            // Check Max Experience if specified
            if (maxTotal != null && maxTotal > 0 && evaluatedTotal > maxTotal) {
                totalStatus = ExperienceMatchStatus.EXCEEDS;
            }
        }

        // Compare Relevant Experience
        if (relevantStatus != ExperienceMatchStatus.INSUFFICIENT_INFORMATION) {
            if (relDomain != null && !relDomain.isBlank() && minRelevant > 0) {
                if (periods == null || periods.isEmpty()) {
                    relevantStatus = ExperienceMatchStatus.INSUFFICIENT_INFORMATION;
                } else if (evaluatedRelevant < minRelevant) {
                    relevantStatus = ExperienceMatchStatus.BELOW;
                } else if (evaluatedRelevant >= (minRelevant + 2.0)) {
                    relevantStatus = ExperienceMatchStatus.EXCEEDS;
                } else {
                    relevantStatus = ExperienceMatchStatus.MET;
                }
            } else {
                relevantStatus = ExperienceMatchStatus.NOT_SPECIFIED;
            }
        }

        // Evidence Item: Total Experience
        EligibilityEvidenceItemDto totalEv = EligibilityEvidenceItemDto.builder()
                .dimension(EligibilityDimension.TOTAL_EXPERIENCE)
                .criterionName("Minimum Total Professional Experience")
                .mandatory(minTotal > 0)
                .requiredValue(minTotal + " years")
                .candidateValue(evaluatedTotal + " years")
                .evaluationStatus(totalStatus.name())
                .passed(totalStatus == ExperienceMatchStatus.MET || totalStatus == ExperienceMatchStatus.EXCEEDS)
                .explanation(String.format("Candidate possesses %.1f years total professional experience against %.1f years required (Status: %s).",
                        evaluatedTotal, minTotal, totalStatus))
                .build();
        allEvidence.add(totalEv);

        // Evidence Item: Relevant Experience
        if (relDomain != null && !relDomain.isBlank() && minRelevant > 0) {
            EligibilityEvidenceItemDto relEv = EligibilityEvidenceItemDto.builder()
                    .dimension(EligibilityDimension.RELEVANT_EXPERIENCE)
                    .criterionName("Relevant Experience in " + relDomain)
                    .mandatory(true)
                    .requiredValue(minRelevant + " years in " + relDomain)
                    .candidateValue(evaluatedRelevant + " years")
                    .evaluationStatus(relevantStatus.name())
                    .passed(relevantStatus == ExperienceMatchStatus.MET || relevantStatus == ExperienceMatchStatus.EXCEEDS)
                    .explanation(String.format("Candidate has %.1f years relevant experience in '%s' against %.1f years required (Status: %s).",
                            evaluatedRelevant, relDomain, minRelevant, relevantStatus))
                    .build();
            allEvidence.add(relEv);
        }

        return ExperienceEvaluationResultDto.builder()
                .totalExperienceYears(evaluatedTotal)
                .totalExperienceStatus(totalStatus)
                .relevantExperienceYears(evaluatedRelevant)
                .relevantExperienceStatus(relevantStatus)
                .overlappingPeriodsDetected(overlapping)
                .deduplicatedMonths(deduplicatedMonths)
                .evidence(List.of(totalEv))
                .build();
    }

    private EducationEvaluationResultDto evaluateEducation(
            List<CandidateEducationInputDto> educations,
            JobEligibilityRequirementDto reqs,
            List<EligibilityEvidenceItemDto> allEvidence,
            List<String> missingInfo
    ) {
        QualificationLevel requiredLevel = (reqs != null && reqs.getRequiredQualificationLevel() != null)
                ? reqs.getRequiredQualificationLevel() : QualificationLevel.NONE;
        String requiredField = (reqs != null) ? reqs.getRequiredFieldOfStudy() : null;
        boolean allowEquivalencies = (reqs == null || reqs.getAllowEquivalentQualifications() == null || reqs.getAllowEquivalentQualifications());

        if (requiredLevel == QualificationLevel.NONE && (requiredField == null || requiredField.isBlank())) {
            return EducationEvaluationResultDto.builder()
                    .highestCompletedLevel(QualificationLevel.NONE)
                    .qualificationMatchStatus(QualificationMatchStatus.NOT_EVALUATED)
                    .build();
        }

        if (educations == null || educations.isEmpty()) {
            missingInfo.add("educations");
            EligibilityEvidenceItemDto ev = EligibilityEvidenceItemDto.builder()
                    .dimension(EligibilityDimension.EDUCATION)
                    .criterionName("Educational Qualifications")
                    .mandatory(requiredLevel != QualificationLevel.NONE)
                    .requiredValue(requiredLevel.getDisplayName())
                    .candidateValue("None Provided")
                    .evaluationStatus(QualificationMatchStatus.QUALIFICATION_NOT_PROVIDED.name())
                    .passed(false)
                    .explanation("No educational background records provided on candidate profile.")
                    .build();
            allEvidence.add(ev);

            return EducationEvaluationResultDto.builder()
                    .highestCompletedLevel(QualificationLevel.NONE)
                    .qualificationMatchStatus(QualificationMatchStatus.QUALIFICATION_NOT_PROVIDED)
                    .evidence(List.of(ev))
                    .build();
        }

        // Find highest completed qualification level
        QualificationLevel highestLevel = QualificationLevel.NONE;
        CandidateEducationInputDto matchedEdu = null;
        boolean fieldMatched = false;
        boolean unverified = false;

        for (CandidateEducationInputDto edu : educations) {
            QualificationLevel level = edu.getLevel();
            if (level == null || level == QualificationLevel.NONE || level == QualificationLevel.OTHER) {
                level = qualificationRegistry.resolveLevel(edu.getDegree());
            }

            if (Boolean.TRUE.equals(edu.getCompleted()) || edu.getGraduationYear() != null) {
                if (level.getRank() > highestLevel.getRank()) {
                    highestLevel = level;
                    matchedEdu = edu;
                }
            }

            if (qualificationRegistry.isFieldMatching(edu.getFieldOfStudy(), requiredField, allowEquivalencies)) {
                fieldMatched = true;
            }

            if (Boolean.FALSE.equals(edu.getVerified())) {
                unverified = true;
            }
        }

        boolean levelMeets = highestLevel.meetsOrExceeds(requiredLevel);
        boolean fieldRequirementPresent = (requiredField != null && !requiredField.isBlank());
        boolean fieldMeets = !fieldRequirementPresent || fieldMatched;

        QualificationMatchStatus status;
        if (!levelMeets) {
            status = QualificationMatchStatus.QUALIFICATION_NOT_MET;
        } else if (!fieldMeets) {
            status = QualificationMatchStatus.QUALIFICATION_PARTIAL;
        } else if (unverified) {
            status = QualificationMatchStatus.QUALIFICATION_UNVERIFIED;
        } else {
            status = QualificationMatchStatus.QUALIFICATION_MET;
        }

        String candDegreeStr = matchedEdu != null ? matchedEdu.getDegree() + " in " + (matchedEdu.getFieldOfStudy() != null ? matchedEdu.getFieldOfStudy() : "General") : highestLevel.getDisplayName();

        EligibilityEvidenceItemDto ev = EligibilityEvidenceItemDto.builder()
                .dimension(EligibilityDimension.EDUCATION)
                .criterionName("Highest Educational Qualification")
                .mandatory(requiredLevel != QualificationLevel.NONE)
                .requiredValue(requiredLevel.getDisplayName() + (fieldRequirementPresent ? " in " + requiredField : ""))
                .candidateValue(candDegreeStr)
                .evaluationStatus(status.name())
                .passed(status == QualificationMatchStatus.QUALIFICATION_MET || status == QualificationMatchStatus.QUALIFICATION_UNVERIFIED)
                .explanation(String.format("Candidate qualification '%s' evaluated against required '%s' (Status: %s).",
                        candDegreeStr, requiredLevel.getDisplayName(), status))
                .build();
        allEvidence.add(ev);

        return EducationEvaluationResultDto.builder()
                .highestCompletedLevel(highestLevel)
                .qualificationMatchStatus(status)
                .degreeMatched(matchedEdu != null ? matchedEdu.getDegree() : null)
                .fieldOfStudyMatched(matchedEdu != null ? matchedEdu.getFieldOfStudy() : null)
                .equivalentDegreeAccepted(allowEquivalencies && fieldMatched)
                .evidence(List.of(ev))
                .build();
    }

    private CertificationEvaluationResultDto evaluateCertifications(
            List<CandidateCertificationInputDto> candCerts,
            JobEligibilityRequirementDto reqs,
            LocalDate refDate,
            List<EligibilityEvidenceItemDto> allEvidence,
            List<String> missingInfo
    ) {
        List<CertificationRequirementInputDto> requiredCerts = (reqs != null && reqs.getRequiredCertifications() != null)
                ? reqs.getRequiredCertifications() : Collections.emptyList();

        if (requiredCerts.isEmpty()) {
            return CertificationEvaluationResultDto.builder()
                    .totalRequired(0)
                    .matchedRequired(0)
                    .totalPreferred(0)
                    .matchedPreferred(0)
                    .build();
        }

        int totalReq = 0;
        int matchedReq = 0;
        int totalPref = 0;
        int matchedPref = 0;
        int expiredCount = 0;
        int unverifiedCount = 0;
        List<EligibilityEvidenceItemDto> certEvidence = new ArrayList<>();

        for (CertificationRequirementInputDto req : requiredCerts) {
            boolean isMandatory = (req.getRequirementType() == CertificationRequirementType.REQUIRED);
            if (isMandatory) totalReq++;
            else totalPref++;

            CandidateCertificationInputDto matched = findMatchingCertification(candCerts, req.getName());
            CertificationMatchStatus status;

            if (matched == null) {
                status = isMandatory ? CertificationMatchStatus.MISSING : CertificationMatchStatus.NOT_REQUIRED;
            } else if (isCertificationExpired(matched, refDate)) {
                status = CertificationMatchStatus.EXPIRED;
                expiredCount++;
            } else if (Boolean.TRUE.equals(req.getRequireVerification()) && !Boolean.TRUE.equals(matched.getVerified())) {
                status = CertificationMatchStatus.MATCH_UNVERIFIED;
                unverifiedCount++;
                if (isMandatory) matchedReq++;
                else matchedPref++;
            } else {
                status = CertificationMatchStatus.VERIFIED_MATCH;
                if (isMandatory) matchedReq++;
                else matchedPref++;
            }

            EligibilityEvidenceItemDto ev = EligibilityEvidenceItemDto.builder()
                    .dimension(EligibilityDimension.CERTIFICATION)
                    .criterionName(req.getName())
                    .mandatory(isMandatory)
                    .requiredValue(req.getName() + " (" + req.getRequirementType() + ")")
                    .candidateValue(matched != null ? matched.getName() : "None")
                    .evaluationStatus(status.name())
                    .passed(status == CertificationMatchStatus.VERIFIED_MATCH || status == CertificationMatchStatus.MATCH_UNVERIFIED)
                    .explanation(String.format("Certification '%s' evaluated: %s (Status: %s).",
                            req.getName(), (matched != null ? "Held by candidate" : "Missing"), status))
                    .build();

            certEvidence.add(ev);
            allEvidence.add(ev);
        }

        return CertificationEvaluationResultDto.builder()
                .totalRequired(totalReq)
                .matchedRequired(matchedReq)
                .totalPreferred(totalPref)
                .matchedPreferred(matchedPref)
                .expiredCount(expiredCount)
                .unverifiedCount(unverifiedCount)
                .evidence(certEvidence)
                .build();
    }

    private void evaluateEmploymentTypeAndWorkMode(
            List<String> candEmpTypes,
            List<String> candWorkModes,
            String candLocation,
            JobEligibilityRequirementDto reqs,
            List<EligibilityEvidenceItemDto> allEvidence,
            List<String> missingInfo
    ) {
        if (reqs == null) return;

        // Employment Type Check
        if (reqs.getPermittedEmploymentTypes() != null && !reqs.getPermittedEmploymentTypes().isEmpty()) {
            boolean matched = false;
            if (candEmpTypes != null && !candEmpTypes.isEmpty()) {
                for (String t : candEmpTypes) {
                    if (reqs.getPermittedEmploymentTypes().stream().anyMatch(p -> p.equalsIgnoreCase(t))) {
                        matched = true;
                        break;
                    }
                }
            } else {
                matched = true; // Not specified by candidate; treated as flexible
            }

            allEvidence.add(EligibilityEvidenceItemDto.builder()
                    .dimension(EligibilityDimension.EMPLOYMENT_TYPE)
                    .criterionName("Employment Type Alignment")
                    .mandatory(false)
                    .requiredValue(String.join(", ", reqs.getPermittedEmploymentTypes()))
                    .candidateValue(candEmpTypes != null && !candEmpTypes.isEmpty() ? String.join(", ", candEmpTypes) : "Flexible")
                    .evaluationStatus(matched ? "MET" : "MISMATCH")
                    .passed(matched)
                    .explanation("Candidate employment type preference evaluated against permitted types.")
                    .build());
        }

        // Work Mode / Location Check
        if (reqs.getPermittedWorkModes() != null && !reqs.getPermittedWorkModes().isEmpty()) {
            boolean matched = false;
            if (candWorkModes != null && !candWorkModes.isEmpty()) {
                for (String m : candWorkModes) {
                    if (reqs.getPermittedWorkModes().stream().anyMatch(p -> p.equalsIgnoreCase(m))) {
                        matched = true;
                        break;
                    }
                }
            } else {
                matched = true;
            }

            allEvidence.add(EligibilityEvidenceItemDto.builder()
                    .dimension(EligibilityDimension.WORK_MODE_LOCATION)
                    .criterionName("Work Mode Eligibility")
                    .mandatory(false)
                    .requiredValue(String.join(", ", reqs.getPermittedWorkModes()))
                    .candidateValue(candWorkModes != null && !candWorkModes.isEmpty() ? String.join(", ", candWorkModes) : "Flexible")
                    .evaluationStatus(matched ? "MET" : "MISMATCH")
                    .passed(matched)
                    .explanation("Candidate work mode preference evaluated against permitted job arrangements.")
                    .build());
        }
    }

    private CandidateCertificationInputDto findMatchingCertification(
            List<CandidateCertificationInputDto> certs,
            String requiredName
    ) {
        if (certs == null || requiredName == null) return null;
        String normReq = requiredName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");

        for (CandidateCertificationInputDto cert : certs) {
            if (cert.getName() != null) {
                String normCand = cert.getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
                if (normCand.equals(normReq) || normCand.contains(normReq) || normReq.contains(normCand)) {
                    return cert;
                }
            }
        }
        return null;
    }

    private boolean isCertificationExpired(CandidateCertificationInputDto cert, LocalDate refDate) {
        if (cert.getExpirationDate() != null) {
            return cert.getExpirationDate().isBefore(refDate);
        }
        if (cert.getExpirationYear() != null && cert.getExpirationYear() > 0) {
            int currentYear = refDate.getYear();
            int currentMonth = refDate.getMonthValue();
            if (cert.getExpirationYear() < currentYear) return true;
            if (cert.getExpirationYear() == currentYear) {
                int expMonth = (cert.getExpirationMonth() != null && cert.getExpirationMonth() >= 1)
                        ? cert.getExpirationMonth() : 12;
                return expMonth < currentMonth;
            }
        }
        return false;
    }

    private boolean hasConfiguredRequirements(JobEligibilityRequirementDto reqs) {
        if (reqs == null) return false;
        return (reqs.getMinTotalExperienceYears() != null && reqs.getMinTotalExperienceYears() > 0) ||
                (reqs.getRequiredQualificationLevel() != null && reqs.getRequiredQualificationLevel() != QualificationLevel.NONE) ||
                (reqs.getRequiredCertifications() != null && !reqs.getRequiredCertifications().isEmpty()) ||
                (reqs.getMinRelevantExperienceYears() != null && reqs.getMinRelevantExperienceYears() > 0);
    }
}

