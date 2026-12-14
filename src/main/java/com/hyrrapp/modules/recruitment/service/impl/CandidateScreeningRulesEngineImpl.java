package com.hyrrapp.modules.recruitment.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.recruitment.dto.CandidateScreeningEvaluationResultDto;
import com.hyrrapp.modules.recruitment.dto.ScreeningItemEvaluationOutcomeDto;
import com.hyrrapp.modules.recruitment.document.ScreeningCriteriaSnapshot;
import com.hyrrapp.modules.recruitment.document.ScreeningCriterionSnapshot;
import com.hyrrapp.modules.recruitment.enums.CriterionRuleType;
import com.hyrrapp.modules.recruitment.enums.EvaluationOutcome;
import com.hyrrapp.modules.recruitment.enums.ScreeningCriterionCategory;
import com.hyrrapp.modules.recruitment.store.ScreeningCriteriaJsonStore;
import com.hyrrapp.modules.recruitment.service.CandidateScreeningRulesEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateScreeningRulesEngineImpl implements CandidateScreeningRulesEngine {

    private final JobApplicationRepository jobApplicationRepository;
    private final ScreeningCriteriaJsonStore criteriaRepository;
    private final ObjectProvider<CandidateProfileService> candidateProfileServiceProvider;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public CandidateScreeningEvaluationResultDto evaluateApplication(Long applicationId) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application", "id", applicationId));

        Long jobId = application.getJobId();
        ScreeningCriteriaSnapshot criteria = criteriaRepository.findByJobIdAndIsActiveTrue(jobId)
                .orElse(null);

        CandidateProfileDto candidateProfile = null;
        CandidateProfileService profileService = candidateProfileServiceProvider.getIfAvailable();
        if (profileService != null && application.getUser() != null) {
            try {
                candidateProfile = profileService.getProfileByUserId(application.getUser().getId());
            } catch (Exception ex) {
                log.debug("Candidate profile not found or unavailable for user ID: {}", application.getUser().getId());
            }
        }

        return evaluateCandidateAgainstCriteria(application, criteria, candidateProfile);
    }

    @Override
    public CandidateScreeningEvaluationResultDto evaluateCandidateAgainstCriteria(
            JobApplication application,
            ScreeningCriteriaSnapshot criteria,
            CandidateProfileDto candidateProfile) {

        Long applicationId = application != null ? application.getId() : null;
        Long jobId = application != null ? application.getJobId() : null;
        Long companyId = application != null ? application.getCompanyId() : null;

        if (criteria == null || criteria.getItems() == null || criteria.getItems().isEmpty()) {
            return CandidateScreeningEvaluationResultDto.builder()
                    .applicationId(applicationId)
                    .jobId(jobId)
                    .companyId(companyId)
                    .criteriaVersion(criteria != null ? criteria.getVersion() : 1)
                    .evaluatedAt(LocalDateTime.now())
                    .overallResult(EvaluationOutcome.PASS)
                    .totalScore(BigDecimal.valueOf(100.00))
                    .passingScore(criteria != null && criteria.getMinimumPassingScore() != null ? criteria.getMinimumPassingScore() : BigDecimal.valueOf(70.0))
                    .isQualified(true)
                    .passedCriteriaCount(0)
                    .failedCriteriaCount(0)
                    .needsReviewCount(0)
                    .incompleteCount(0)
                    .summary("No screening criteria configured for job. Candidate is automatically qualified.")
                    .itemOutcomes(Collections.emptyList())
                    .build();
        }

        Map<String, Object> formAnswers = extractFormAnswers(application);

        List<ScreeningItemEvaluationOutcomeDto> outcomes = new ArrayList<>();
        int passedCount = 0;
        int failedCount = 0;
        int needsReviewCount = 0;
        int incompleteCount = 0;
        boolean allRequiredPassed = true;
        boolean hasIncompleteRequired = false;
        boolean hasNeedsReviewRequired = false;

        double weightedScoreSum = 0.0;
        int totalWeights = 0;

        for (ScreeningCriterionSnapshot item : criteria.getItems()) {
            ScreeningItemEvaluationOutcomeDto outcome = evaluateItem(item, candidateProfile, formAnswers, application);
            outcomes.add(outcome);

            int weight = item.getWeight() != null ? item.getWeight() : 20;
            weightedScoreSum += (outcome.getPercentageScore() * weight);
            totalWeights += weight;

            boolean isRequired = Boolean.TRUE.equals(item.getIsRequired());

            switch (outcome.getStatus()) {
                case PASS -> passedCount++;
                case FAIL -> {
                    failedCount++;
                    if (isRequired) {
                        allRequiredPassed = false;
                    }
                }
                case NEEDS_REVIEW -> {
                    needsReviewCount++;
                    if (isRequired) {
                        hasNeedsReviewRequired = true;
                    }
                }
                case INCOMPLETE -> {
                    incompleteCount++;
                    if (isRequired) {
                        hasIncompleteRequired = true;
                    }
                }
            }
        }

        BigDecimal calculatedTotalScore = BigDecimal.ZERO;
        if (totalWeights > 0) {
            double finalScore = weightedScoreSum / totalWeights;
            calculatedTotalScore = BigDecimal.valueOf(finalScore).setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal passingScore = criteria.getMinimumPassingScore() != null
                ? criteria.getMinimumPassingScore()
                : BigDecimal.valueOf(70.0);

        boolean scoreMeetsThreshold = calculatedTotalScore.compareTo(passingScore) >= 0;
        boolean isQualified = allRequiredPassed && !hasIncompleteRequired && scoreMeetsThreshold;

        EvaluationOutcome overallResult;
        String summary;

        if (!allRequiredPassed) {
            overallResult = EvaluationOutcome.FAIL;
            summary = "Candidate did not satisfy one or more mandatory screening requirements.";
        } else if (hasIncompleteRequired) {
            overallResult = EvaluationOutcome.INCOMPLETE;
            summary = "Candidate profile lacks mandatory information required for screening evaluation.";
        } else if (hasNeedsReviewRequired) {
            overallResult = EvaluationOutcome.NEEDS_REVIEW;
            summary = "Candidate profile contains qualifications requiring manual recruiter review.";
        } else if (!scoreMeetsThreshold) {
            overallResult = EvaluationOutcome.FAIL;
            summary = String.format("Overall screening score (%s%%) is below the minimum passing threshold (%s%%).",
                    calculatedTotalScore, passingScore);
        } else {
            overallResult = EvaluationOutcome.PASS;
            summary = String.format("Candidate passed all screening criteria with score %s%% (passing threshold: %s%%).",
                    calculatedTotalScore, passingScore);
        }

        return CandidateScreeningEvaluationResultDto.builder()
                .applicationId(applicationId)
                .jobId(jobId)
                .companyId(companyId)
                .criteriaVersion(criteria.getVersion())
                .evaluatedAt(LocalDateTime.now())
                .overallResult(overallResult)
                .totalScore(calculatedTotalScore)
                .passingScore(passingScore)
                .isQualified(isQualified)
                .passedCriteriaCount(passedCount)
                .failedCriteriaCount(failedCount)
                .needsReviewCount(needsReviewCount)
                .incompleteCount(incompleteCount)
                .summary(summary)
                .itemOutcomes(outcomes)
                .build();
    }

    private ScreeningItemEvaluationOutcomeDto evaluateItem(
            ScreeningCriterionSnapshot item,
            CandidateProfileDto profile,
            Map<String, Object> formAnswers,
            JobApplication application) {

        ScreeningCriterionCategory category = item.getCategory() != null
                ? item.getCategory()
                : ScreeningCriterionCategory.QUESTION;

        return switch (category) {
            case EXPERIENCE -> evaluateExperience(item, profile);
            case SKILL -> evaluateSkill(item, profile);
            case QUALIFICATION -> evaluateQualification(item, profile);
            case CERTIFICATION -> evaluateCertification(item, profile);
            case WORK_AUTHORIZATION -> evaluateWorkAuthorization(item, formAnswers, profile);
            case LOCATION -> evaluateLocation(item, profile, application);
            case QUESTION -> evaluateQuestion(item, formAnswers);
            default -> evaluateGenericRating(item);
        };
    }

    private ScreeningItemEvaluationOutcomeDto evaluateExperience(
            ScreeningCriterionSnapshot item,
            CandidateProfileDto profile) {

        int threshold = item.getMinScore() != null ? item.getMinScore() : 1;
        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;

        if (profile == null || profile.getTotalYearsOfExperience() == null) {
            return buildOutcome(item, EvaluationOutcome.INCOMPLETE, 0, 0.0,
                    "EXPERIENCE_DATA_MISSING",
                    "Candidate profile does not specify total years of experience.",
                    "Not specified", threshold + "+ years required", true);
        }

        int candidateExp = profile.getTotalYearsOfExperience();
        boolean pass = candidateExp >= threshold;
        int score = pass ? maxScore : Math.max(1, (int) Math.round(((double) candidateExp / threshold) * maxScore));
        double percent = pass ? 100.0 : Math.max(0.0, ((double) candidateExp / threshold) * 100.0);

        return buildOutcome(item,
                pass ? EvaluationOutcome.PASS : EvaluationOutcome.FAIL,
                score, percent,
                pass ? "EXPERIENCE_THRESHOLD_MET" : "EXPERIENCE_BELOW_THRESHOLD",
                pass ? String.format("Candidate has %d years of experience, meeting the required threshold of %d years.", candidateExp, threshold)
                        : String.format("Candidate has %d years of experience, which is below the required %d years.", candidateExp, threshold),
                candidateExp + " years", threshold + "+ years", false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateSkill(
            ScreeningCriterionSnapshot item,
            CandidateProfileDto profile) {

        String requiredSkillName = item.getName() != null ? item.getName().trim() : "";
        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;

        if (profile == null || profile.getSkills() == null) {
            return buildOutcome(item, EvaluationOutcome.INCOMPLETE, 0, 0.0,
                    "SKILLS_DATA_MISSING",
                    "Candidate profile does not contain a list of verified skills.",
                    "None listed", requiredSkillName, true);
        }

        boolean found = profile.getSkills().stream()
                .anyMatch(s -> s.getSkillName() != null && s.getSkillName().trim().equalsIgnoreCase(requiredSkillName));

        int score = found ? maxScore : 1;
        double percent = found ? 100.0 : 0.0;

        return buildOutcome(item,
                found ? EvaluationOutcome.PASS : EvaluationOutcome.FAIL,
                score, percent,
                found ? "SKILL_REQUIREMENT_MATCHED" : "SKILL_NOT_FOUND",
                found ? String.format("Candidate has verified skill '%s'.", requiredSkillName)
                        : String.format("Candidate profile lacks the required skill '%s'.", requiredSkillName),
                found ? requiredSkillName : "Missing", requiredSkillName, false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateQualification(
            ScreeningCriterionSnapshot item,
            CandidateProfileDto profile) {

        String requiredQual = item.getName() != null ? item.getName().trim().toLowerCase() : "";
        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;

        if (profile == null || profile.getEducations() == null || profile.getEducations().isEmpty()) {
            return buildOutcome(item, EvaluationOutcome.INCOMPLETE, 0, 0.0,
                    "EDUCATION_DATA_MISSING",
                    "Candidate profile contains no recorded education credentials.",
                    "None recorded", item.getName(), true);
        }

        boolean matched = profile.getEducations().stream().anyMatch(edu -> {
            String degree = edu.getDegree() != null ? edu.getDegree().toLowerCase() : "";
            String field = edu.getFieldOfStudy() != null ? edu.getFieldOfStudy().toLowerCase() : "";
            return degree.contains(requiredQual) || field.contains(requiredQual) || requiredQual.contains(degree);
        });

        int score = matched ? maxScore : 2;
        double percent = matched ? 100.0 : (Boolean.TRUE.equals(item.getIsRequired()) ? 0.0 : 40.0);

        return buildOutcome(item,
                matched ? EvaluationOutcome.PASS : (Boolean.TRUE.equals(item.getIsRequired()) ? EvaluationOutcome.FAIL : EvaluationOutcome.NEEDS_REVIEW),
                score, percent,
                matched ? "QUALIFICATION_MATCHED" : "QUALIFICATION_REQUIRES_REVIEW",
                matched ? String.format("Candidate possesses relevant qualification matching '%s'.", item.getName())
                        : String.format("Candidate education credentials require manual review to confirm equivalence with '%s'.", item.getName()),
                matched ? "Matched" : "Unverified equivalence", item.getName(), false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateCertification(
            ScreeningCriterionSnapshot item,
            CandidateProfileDto profile) {

        String requiredCert = item.getName() != null ? item.getName().trim().toLowerCase() : "";
        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;

        if (profile == null || profile.getCertifications() == null) {
            return buildOutcome(item, EvaluationOutcome.INCOMPLETE, 0, 0.0,
                    "CERTIFICATION_DATA_MISSING",
                    "Candidate profile lists no professional certifications.",
                    "None listed", item.getName(), true);
        }

        boolean matched = profile.getCertifications().stream()
                .anyMatch(c -> c.getName() != null && c.getName().toLowerCase().contains(requiredCert));

        int score = matched ? maxScore : 1;
        double percent = matched ? 100.0 : 0.0;

        return buildOutcome(item,
                matched ? EvaluationOutcome.PASS : EvaluationOutcome.FAIL,
                score, percent,
                matched ? "CERTIFICATION_VERIFIED" : "CERTIFICATION_MISSING",
                matched ? String.format("Candidate holds verified certification '%s'.", item.getName())
                        : String.format("Candidate lacks the specified certification '%s'.", item.getName()),
                matched ? "Verified" : "Missing", item.getName(), false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateWorkAuthorization(
            ScreeningCriterionSnapshot item,
            Map<String, Object> formAnswers,
            CandidateProfileDto profile) {

        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;
        Object val = findAnswer(formAnswers, "work_auth", "work_authorization", "authorized_to_work", "visa_status");

        if (val == null) {
            return buildOutcome(item, EvaluationOutcome.NEEDS_REVIEW, 3, 50.0,
                    "WORK_AUTH_UNSPECIFIED",
                    "Work authorization was not explicitly confirmed in application form answers.",
                    "Unspecified", "Authorized to work", true);
        }

        String strVal = String.valueOf(val).trim().toLowerCase();
        boolean pass = strVal.contains("yes") || strVal.contains("citizen") || strVal.contains("authorized") || strVal.contains("permanent");

        return buildOutcome(item,
                pass ? EvaluationOutcome.PASS : EvaluationOutcome.FAIL,
                pass ? maxScore : 1, pass ? 100.0 : 0.0,
                pass ? "WORK_AUTH_CONFIRMED" : "WORK_AUTH_INELIGIBLE",
                pass ? "Candidate confirmed legal authorization to work." : "Candidate indicated lack of requisite work authorization.",
                strVal, "Authorized", false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateLocation(
            ScreeningCriterionSnapshot item,
            CandidateProfileDto profile,
            JobApplication application) {

        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;
        String jobLoc = application != null && application.getLocation() != null ? application.getLocation().trim().toLowerCase() : "";

        if (profile == null || (profile.getCity() == null && profile.getCountry() == null && profile.getPreferredLocations() == null)) {
            return buildOutcome(item, EvaluationOutcome.NEEDS_REVIEW, 3, 50.0,
                    "LOCATION_DATA_MISSING",
                    "Candidate location preferences not specified.",
                    "Not specified", jobLoc, true);
        }

        String candCity = profile.getCity() != null ? profile.getCity().toLowerCase() : "";
        String candCountry = profile.getCountry() != null ? profile.getCountry().toLowerCase() : "";

        boolean match = jobLoc.isEmpty() || jobLoc.contains("remote")
                || (!candCity.isEmpty() && jobLoc.contains(candCity))
                || (!candCountry.isEmpty() && jobLoc.contains(candCountry))
                || (profile.getPreferredLocations() != null && profile.getPreferredLocations().stream().anyMatch(l -> jobLoc.contains(l.toLowerCase())));

        return buildOutcome(item,
                match ? EvaluationOutcome.PASS : EvaluationOutcome.NEEDS_REVIEW,
                match ? maxScore : 2, match ? 100.0 : 40.0,
                match ? "LOCATION_COMPATIBLE" : "LOCATION_REQUIRES_REVIEW",
                match ? "Candidate location or work preference aligns with job location." : "Candidate location requires review against on-site requirements.",
                candCity + ", " + candCountry, jobLoc, false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateQuestion(
            ScreeningCriterionSnapshot item,
            Map<String, Object> formAnswers) {

        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;
        int minScore = item.getMinScore() != null ? item.getMinScore() : 1;

        String key = item.getName() != null ? item.getName().trim().toLowerCase().replace(" ", "_") : "";
        Object val = findAnswer(formAnswers, key, item.getName());

        if (val == null) {
            return buildOutcome(item,
                    Boolean.TRUE.equals(item.getIsRequired()) ? EvaluationOutcome.INCOMPLETE : EvaluationOutcome.NEEDS_REVIEW,
                    minScore, 0.0,
                    "QUESTION_ANSWER_MISSING",
                    String.format("Screening question '%s' was not answered.", item.getName()),
                    "No answer provided", "Response required", true);
        }

        String strVal = String.valueOf(val).trim();
        boolean pass = !strVal.isEmpty() && !strVal.equalsIgnoreCase("no") && !strVal.equalsIgnoreCase("false");

        if (item.getRuleType() == CriterionRuleType.NUMERIC_THRESHOLD) {
            try {
                double num = Double.parseDouble(strVal);
                pass = num >= item.getMinScore();
            } catch (NumberFormatException ignored) {}
        }

        return buildOutcome(item,
                pass ? EvaluationOutcome.PASS : EvaluationOutcome.FAIL,
                pass ? maxScore : minScore, pass ? 100.0 : 0.0,
                pass ? "SCREENING_QUESTION_PASSED" : "SCREENING_QUESTION_FAILED",
                pass ? String.format("Candidate provided satisfactory response to '%s'.", item.getName())
                        : String.format("Candidate response to '%s' does not satisfy criterion requirements.", item.getName()),
                strVal, "Satisfactory answer", false);
    }

    private ScreeningItemEvaluationOutcomeDto evaluateGenericRating(ScreeningCriterionSnapshot item) {
        int maxScore = item.getMaxScore() != null ? item.getMaxScore() : 5;
        return buildOutcome(item, EvaluationOutcome.NEEDS_REVIEW, 3, 60.0,
                "MANUAL_RATING_REQUIRED",
                String.format("Criterion '%s' requires manual recruiter evaluation.", item.getName()),
                "Pending review", "Manual evaluation", false);
    }

    private ScreeningItemEvaluationOutcomeDto buildOutcome(
            ScreeningCriterionSnapshot item,
            EvaluationOutcome status,
            int score,
            double percentageScore,
            String reasonCode,
            String explanation,
            String candidateValue,
            String expectedValue,
            boolean missingData) {

        return ScreeningItemEvaluationOutcomeDto.builder()
                .criterionItemId(item.getId())
                .criterionName(item.getName())
                .category(item.getCategory())
                .ruleType(item.getRuleType())
                .isRequired(Boolean.TRUE.equals(item.getIsRequired()))
                .weight(item.getWeight() != null ? item.getWeight() : 20)
                .status(status)
                .score(score)
                .percentageScore(percentageScore)
                .reasonCode(reasonCode)
                .explanation(explanation)
                .candidateValue(candidateValue)
                .expectedValue(expectedValue)
                .missingData(missingData)
                .build();
    }

    private Map<String, Object> extractFormAnswers(JobApplication application) {
        if (application == null || application.getFormAnswersJson() == null || application.getFormAnswersJson().isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(application.getFormAnswersJson(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse formAnswersJson for application ID {}: {}", application.getId(), e.getMessage());
            return Collections.emptyMap();
        }
    }

    private Object findAnswer(Map<String, Object> formAnswers, String... candidateKeys) {
        if (formAnswers == null || formAnswers.isEmpty()) return null;
        for (String k : candidateKeys) {
            if (k == null) continue;
            for (Map.Entry<String, Object> entry : formAnswers.entrySet()) {
                if (entry.getKey().equalsIgnoreCase(k) || entry.getKey().toLowerCase().contains(k.toLowerCase())) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }
}

