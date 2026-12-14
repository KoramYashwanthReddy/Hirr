package com.hyrrapp.modules.recommendation.mapper;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.recommendation.dto.*;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.user.entity.UserProfile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Pure, isolated DTO mapping component for recommendation entities.
 * Avoids direct database queries, lazy-loading pitfalls, or entity leakage.
 */
@Component
public class RecommendationMapper {

    /**
     * Maps a JobPosting entity to a rich JobRecommendationDto.
     */
    public JobRecommendationDto toJobRecommendationDto(
            JobPosting job,
            int matchScore,
            String explanation,
            List<String> matchHighlights,
            List<String> matchedSkills,
            boolean isSaved,
            boolean hasApplied) {

        if (job == null) return null;

        List<String> requiredSkills = parseSkillsList(job.getSkills());
        int clampedScore = clampScore(matchScore);

        // Module 20 — Consolidated Transparency across Recommendation Feeds & Search
        com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensationDto =
                new com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl().resolveCompensation(job, false);
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceDto =
                new com.hyrrapp.modules.jobs.workplace.JobWorkplaceServiceImpl().resolveWorkplaceArrangement(job);
        com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsDto =
                new com.hyrrapp.modules.jobs.requirements.JobRequirementsServiceImpl().resolveRequirements(job);
        com.hyrrapp.modules.jobs.information.JobInformationHandlingDto infoDto =
                new com.hyrrapp.modules.jobs.information.JobInformationHandlingServiceImpl().evaluateInformationHandling(job, false);

        String displaySalary = (compensationDto != null && compensationDto.getDisplayLabel() != null)
                ? compensationDto.getDisplayLabel()
                : (Boolean.FALSE.equals(job.getIsSalaryDisclosed()) ? "Salary not disclosed" : "Competitive");
        if (!Boolean.FALSE.equals(job.getIsSalaryDisclosed())
                && "Salary information unavailable".equals(displaySalary)
                && job.getSalaryRange() != null && !job.getSalaryRange().isBlank()) {
            displaySalary = job.getSalaryRange();
        }

        List<String> reasonCodes = new ArrayList<>();
        List<String> reasonDescriptions = new ArrayList<>();
        if (matchedSkills != null && !matchedSkills.isEmpty()) {
            reasonCodes.add("SKILL_OVERLAP");
            reasonDescriptions.add(String.format("You have %d matching skill(s) listed in your profile.", matchedSkills.size()));
        }
        if (matchHighlights != null) {
            for (String hl : matchHighlights) {
                if (hl.toLowerCase().contains("title")) {
                    reasonCodes.add("CATEGORY_MATCH");
                    reasonDescriptions.add("Matches your target job title preference.");
                } else if (hl.toLowerCase().contains("location") || hl.toLowerCase().contains("remote")) {
                    reasonCodes.add("LOCATION_PREFERENCE_MATCH");
                    reasonDescriptions.add("Matches your preferred location or work mode.");
                } else if (hl.toLowerCase().contains("level") || hl.toLowerCase().contains("seniority")) {
                    reasonCodes.add("EXPERIENCE_COMPATIBLE");
                    reasonDescriptions.add("Aligned with your stated experience level.");
                }
            }
        }

        // Module 23 — Candidate Job Matching API Integration & Match Score Standardization
        com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto canonicalMatchResult =
                com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.builder()
                        .jobId(job.getId())
                        .matchScore((double) clampedScore)
                        .compatibilityTier(clampedScore >= 85 ? "EXCELLENT_MATCH" : (clampedScore >= 70 ? "STRONG_MATCH" : (clampedScore >= 55 ? "MODERATE_MATCH" : "DEVELOPING_FIT")))
                        .scoreAvailable(true)
                        .ruleVersion(com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.SCORING_RULE_VERSION)
                        .scoreInterpretation(com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.DEFAULT_INTERPRETATION)
                        .matchedRequiredSkills(matchedSkills != null ? matchedSkills : Collections.emptyList())
                        .missingRequiredSkills(Collections.emptyList())
                        .summaryExplanation(explanation != null ? explanation : "Matches your profile and career preferences")
                        .calculatedAt(LocalDateTime.now())
                        .build();

        return JobRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.JOBS)
                .targetId(job.getId())
                .jobId(job.getId())
                .title(job.getTitle())
                .companyId(job.getCompanyId())
                .companyName(job.getCompany())
                .companyLogoUrl(null)
                .location(job.getLocation())
                .workMode(workplaceDto != null && workplaceDto.getWorkModeDisplay() != null ? workplaceDto.getWorkModeDisplay() : deriveWorkMode(job.getLocation()))
                .employmentType(workplaceDto != null && workplaceDto.getEmploymentTypeDisplay() != null ? workplaceDto.getEmploymentTypeDisplay() : job.getEmploymentType())
                .department(job.getDepartment())
                .experienceLevel(job.getExperienceLevel())
                .salaryRange(displaySalary)
                .compensation(compensationDto)
                .workplaceArrangement(workplaceDto)
                .requirementsSummary(requirementsDto)
                .informationHandling(infoDto)
                .canonicalMatchResult(canonicalMatchResult)
                .requiredSkills(requiredSkills)
                .matchedSkills(matchedSkills != null ? matchedSkills : Collections.emptyList())
                .matchScore(clampedScore)
                .explanation(explanation != null ? explanation : "Matches your profile and career preferences")
                .matchHighlights(matchHighlights != null ? matchHighlights : Collections.emptyList())
                .reasonCodes(reasonCodes)
                .reasonDescriptions(reasonDescriptions)
                .scoreInterpretation("This compatibility score is a rule-based heuristic calculated from your structured profile and the job's stated requirements. It is an exploration guide and not an automated hiring decision or guarantee of qualification.")
                .isSaved(isSaved)
                .isStarred(isSaved)
                .hasApplied(hasApplied)
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 1)
                .applicationDeadline(job.getApplicationDeadline())
                .recommendedAt(LocalDateTime.now())
                .trackingId(UUID.randomUUID().toString())
                .build();
    }

    /**
     * Maps a JobPosting entity to a lightweight SimilarJobDto for job-to-job similarity discovery.
     */
    public SimilarJobDto toSimilarJobDto(
            JobPosting job,
            int similarityScore,
            String similarityReason,
            List<String> commonSkills) {

        if (job == null) return null;

        int clampedScore = clampScore(similarityScore);

        com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensationDto =
                new com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl().resolveCompensation(job, false);
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceDto =
                new com.hyrrapp.modules.jobs.workplace.JobWorkplaceServiceImpl().resolveWorkplaceArrangement(job);
        com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsDto =
                new com.hyrrapp.modules.jobs.requirements.JobRequirementsServiceImpl().resolveRequirements(job);
        com.hyrrapp.modules.jobs.information.JobInformationHandlingDto infoDto =
                new com.hyrrapp.modules.jobs.information.JobInformationHandlingServiceImpl().evaluateInformationHandling(job, false);

        String displaySalary = (compensationDto != null && compensationDto.getDisplayLabel() != null)
                ? compensationDto.getDisplayLabel()
                : (Boolean.FALSE.equals(job.getIsSalaryDisclosed()) ? "Salary not disclosed" : "Competitive");

        return SimilarJobDto.builder()
                .jobId(job.getId())
                .title(job.getTitle())
                .companyId(job.getCompanyId())
                .companyName(job.getCompany())
                .companyLogoUrl(null)
                .location(job.getLocation())
                .workMode(workplaceDto != null && workplaceDto.getWorkModeDisplay() != null ? workplaceDto.getWorkModeDisplay() : deriveWorkMode(job.getLocation()))
                .employmentType(workplaceDto != null && workplaceDto.getEmploymentTypeDisplay() != null ? workplaceDto.getEmploymentTypeDisplay() : job.getEmploymentType())
                .salaryRange(displaySalary)
                .compensation(compensationDto)
                .workplaceArrangement(workplaceDto)
                .requirementsSummary(requirementsDto)
                .informationHandling(infoDto)
                .similarityScore(clampedScore)
                .commonSkills(commonSkills != null ? commonSkills : Collections.emptyList())
                .similarityReason(similarityReason != null ? similarityReason : "Similar technical requirements and role responsibilities")
                .recommendedAt(LocalDateTime.now())
                .build();
    }

    /**
     * Maps a JobPosting entity to a personalized alternative opportunity JobRecommendationDto.
     */
    public JobRecommendationDto toAlternativeJobRecommendationDto(
            JobPosting job,
            int matchScore,
            String explanation,
            List<String> matchHighlights,
            List<String> matchedSkills,
            boolean isSaved,
            boolean hasApplied) {

        if (job == null) return null;

        List<String> requiredSkills = parseSkillsList(job.getSkills());
        int clampedScore = clampScore(matchScore);

        com.hyrrapp.modules.jobs.compensation.JobCompensationDto compensationDto =
                new com.hyrrapp.modules.jobs.compensation.JobCompensationServiceImpl().resolveCompensation(job, false);
        com.hyrrapp.modules.jobs.workplace.JobWorkplaceArrangementDto workplaceDto =
                new com.hyrrapp.modules.jobs.workplace.JobWorkplaceServiceImpl().resolveWorkplaceArrangement(job);
        com.hyrrapp.modules.jobs.requirements.JobRequirementsDto requirementsDto =
                new com.hyrrapp.modules.jobs.requirements.JobRequirementsServiceImpl().resolveRequirements(job);
        com.hyrrapp.modules.jobs.information.JobInformationHandlingDto infoDto =
                new com.hyrrapp.modules.jobs.information.JobInformationHandlingServiceImpl().evaluateInformationHandling(job, false);

        String displaySalary = (compensationDto != null && compensationDto.getDisplayLabel() != null)
                ? compensationDto.getDisplayLabel()
                : (Boolean.FALSE.equals(job.getIsSalaryDisclosed()) ? "Salary not disclosed" : "Competitive");

        // Module 23 — Candidate Job Matching API Integration & Match Score Standardization
        com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto canonicalMatchResult =
                com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.builder()
                        .jobId(job.getId())
                        .matchScore((double) clampedScore)
                        .compatibilityTier(clampedScore >= 85 ? "EXCELLENT_MATCH" : (clampedScore >= 70 ? "STRONG_MATCH" : (clampedScore >= 55 ? "MODERATE_MATCH" : "DEVELOPING_FIT")))
                        .scoreAvailable(true)
                        .ruleVersion(com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.SCORING_RULE_VERSION)
                        .scoreInterpretation(com.hyrrapp.modules.candidate.matching.CanonicalMatchResultDto.DEFAULT_INTERPRETATION)
                        .matchedRequiredSkills(matchedSkills != null ? matchedSkills : Collections.emptyList())
                        .missingRequiredSkills(Collections.emptyList())
                        .summaryExplanation(explanation != null ? explanation : "Matches your profile and career preferences")
                        .calculatedAt(LocalDateTime.now())
                        .build();

        return JobRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.SIMILAR_JOBS)
                .targetId(job.getId())
                .jobId(job.getId())
                .title(job.getTitle())
                .companyId(job.getCompanyId())
                .companyName(job.getCompany())
                .companyLogoUrl(null)
                .location(job.getLocation())
                .workMode(workplaceDto != null && workplaceDto.getWorkModeDisplay() != null ? workplaceDto.getWorkModeDisplay() : deriveWorkMode(job.getLocation()))
                .employmentType(workplaceDto != null && workplaceDto.getEmploymentTypeDisplay() != null ? workplaceDto.getEmploymentTypeDisplay() : job.getEmploymentType())
                .department(job.getDepartment())
                .experienceLevel(job.getExperienceLevel())
                .salaryRange(displaySalary)
                .compensation(compensationDto)
                .workplaceArrangement(workplaceDto)
                .requirementsSummary(requirementsDto)
                .informationHandling(infoDto)
                .canonicalMatchResult(canonicalMatchResult)
                .requiredSkills(requiredSkills)
                .matchedSkills(matchedSkills != null ? matchedSkills : Collections.emptyList())
                .matchScore(clampedScore)
                .explanation(explanation != null ? explanation : "Alternative opportunity matching your skills and career intent")
                .matchHighlights(matchHighlights != null ? matchHighlights : Collections.emptyList())
                .isSaved(isSaved)
                .hasApplied(hasApplied)
                .openingsCount(job.getOpeningsCount() != null ? job.getOpeningsCount() : 1)
                .applicationDeadline(job.getApplicationDeadline())
                .recommendedAt(LocalDateTime.now())
                .trackingId(UUID.randomUUID().toString())
                .build();
    }

    /**
     * Maps candidate data to CandidateRecommendationDto.
     */
    public CandidateRecommendationDto toCandidateRecommendationDto(
            User user,
            UserProfile profile,
            List<String> verifiedSkills,
            List<String> matchedSkills,
            int skillScore,
            int overallScore,
            String explanation,
            List<String> matchHighlights,
            Long requisitionId,
            String requisitionTitle) {

        if (user == null) return null;

        String name = user.getName() != null && !user.getName().isBlank() 
                ? user.getName() 
                : (user.getFirstName() + " " + user.getLastName()).trim();
        String headline = profile != null && profile.getHeadline() != null ? profile.getHeadline() : "Industry Professional";
        String location = formatUserProfileLocation(profile);
        String avatarUrl = profile != null ? profile.getProfilePhotoUrl() : null;

        return CandidateRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.CANDIDATES)
                .targetId(user.getId())
                .candidateId(user.getId())
                .fullName(name)
                .headline(headline)
                .location(location)
                .avatarUrl(avatarUrl)
                .yearsOfExperience(null)
                .experienceSummary(profile != null ? profile.getAboutSummary() : null)
                .verifiedSkills(verifiedSkills != null ? verifiedSkills : Collections.emptyList())
                .matchedSkills(matchedSkills != null ? matchedSkills : Collections.emptyList())
                .skillMatchScore(clampScore(skillScore))
                .matchScore(clampScore(overallScore))
                .explanation(explanation != null ? explanation : "Strong candidate match for requisition")
                .matchHighlights(matchHighlights != null ? matchHighlights : Collections.emptyList())
                .availabilityStatus("Active in job market")
                .preferredWorkModes(Collections.emptyList())
                .targetRequisitionId(requisitionId)
                .targetRequisitionTitle(requisitionTitle)
                .recommendedAt(LocalDateTime.now())
                .trackingId(UUID.randomUUID().toString())
                .build();
    }

    /**
     * Maps company entity to CompanyRecommendationDto.
     */
    public CompanyRecommendationDto toCompanyRecommendationDto(
            Company company,
            long openRolesCount,
            int matchScore,
            String reason,
            List<String> matchHighlights,
            boolean isFollowing,
            long followerCount) {

        if (company == null) return null;

        return CompanyRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.COMPANIES)
                .targetId(company.getId())
                .companyId(company.getId())
                .name(company.getName())
                .logoUrl(company.getLogoUrl())
                .industry(company.getIndustry())
                .location(formatCompanyLocation(company))
                .description(company.getDescription())
                .openRolesCount(openRolesCount)
                .matchScore(clampScore(matchScore))
                .explanation(reason != null ? reason : "Actively hiring enterprise in your sector")
                .matchHighlights(matchHighlights != null ? matchHighlights : Collections.emptyList())
                .isFollowing(isFollowing)
                .followerCount(followerCount)
                .recommendedAt(LocalDateTime.now())
                .trackingId(UUID.randomUUID().toString())
                .build();
    }

    /**
     * Maps user profile to PeopleRecommendationDto.
     */
    public PeopleRecommendationDto toPeopleRecommendationDto(
            User user,
            UserProfile profile,
            List<String> sharedSkills,
            int matchScore,
            String reason,
            List<String> matchHighlights,
            boolean isFollowing,
            long followerCount) {

        if (user == null) return null;

        String name = user.getName() != null && !user.getName().isBlank()
                ? user.getName()
                : (user.getFirstName() + " " + user.getLastName()).trim();
        String headline = profile != null && profile.getHeadline() != null ? profile.getHeadline() : "Professional Member";
        String location = formatUserProfileLocation(profile);
        String industry = profile != null ? profile.getIndustry() : null;
        String avatarUrl = profile != null ? profile.getProfilePhotoUrl() : null;

        return PeopleRecommendationDto.builder()
                .id(UUID.randomUUID().toString())
                .category(RecommendationCategory.PEOPLE)
                .targetId(user.getId())
                .userId(user.getId())
                .name(name)
                .headline(headline)
                .avatarUrl(avatarUrl)
                .location(location)
                .industry(industry)
                .role(user.getRole() != null ? user.getRole().name() : "USER")
                .companyName(user.getCompanyName())
                .sharedSkills(sharedSkills != null ? sharedSkills : Collections.emptyList())
                .matchScore(clampScore(matchScore))
                .explanation(reason != null ? reason : "Recommended for your professional network")
                .matchHighlights(matchHighlights != null ? matchHighlights : Collections.emptyList())
                .isFollowing(isFollowing)
                .followerCount(followerCount)
                .recommendedAt(LocalDateTime.now())
                .trackingId(UUID.randomUUID().toString())
                .build();
    }

    private static String formatUserProfileLocation(UserProfile profile) {
        if (profile == null) return "Global";
        List<String> parts = new ArrayList<>();
        if (profile.getCity() != null && !profile.getCity().isBlank()) parts.add(profile.getCity().trim());
        if (profile.getState() != null && !profile.getState().isBlank()) parts.add(profile.getState().trim());
        if (profile.getCountry() != null && !profile.getCountry().isBlank()) parts.add(profile.getCountry().trim());
        return parts.isEmpty() ? "Global" : String.join(", ", parts);
    }

    private static String formatCompanyLocation(Company company) {
        if (company == null) return "Global";
        List<String> parts = new ArrayList<>();
        if (company.getCity() != null && !company.getCity().isBlank()) parts.add(company.getCity().trim());
        if (company.getState() != null && !company.getState().isBlank()) parts.add(company.getState().trim());
        if (company.getCountry() != null && !company.getCountry().isBlank()) parts.add(company.getCountry().trim());
        if (parts.isEmpty() && company.getAddress() != null && !company.getAddress().isBlank()) {
            return company.getAddress().trim();
        }
        return parts.isEmpty() ? "Global" : String.join(", ", parts);
    }

    private static int clampScore(int score) {
        return Math.min(Math.max(0, score), 100);
    }

    private static List<String> parseSkillsList(String rawSkills) {
        if (rawSkills == null || rawSkills.isBlank()) return Collections.emptyList();
        return Arrays.stream(rawSkills.split("[,;\\|]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String deriveWorkMode(String location) {
        if (location == null) return "ON_SITE";
        String lower = location.toLowerCase();
        if (lower.contains("remote")) return "REMOTE";
        if (lower.contains("hybrid")) return "HYBRID";
        return "ON_SITE";
    }

    /**
     * Maps RecommendationActivity entity to RecommendationActivityDto.
     */
    public com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto toRecommendationActivityDto(
            com.hyrrapp.modules.recommendation.entity.RecommendationActivity activity) {
        if (activity == null) return null;
        return com.hyrrapp.modules.recommendation.dto.response.RecommendationActivityDto.builder()
                .id(activity.getId())
                .userId(activity.getUserId())
                .activityType(activity.getActivityType())
                .category(activity.getCategory())
                .targetId(activity.getTargetId())
                .trackingId(activity.getTrackingId())
                .position(activity.getPosition())
                .dwellTimeMs(activity.getDwellTimeMs())
                .sourcePlacement(activity.getSourcePlacement())
                .metadata(activity.getMetadata())
                .idempotencyKey(activity.getIdempotencyKey())
                .createdAt(activity.getCreatedAt())
                .build();
    }

    /**
     * Converts ImpressionRecordRequest to a RecommendationImpression entity.
     */
    public com.hyrrapp.modules.recommendation.entity.RecommendationImpression toImpressionEntity(
            Long userId,
            com.hyrrapp.modules.recommendation.dto.request.ImpressionRecordRequest request) {
        if (request == null) return null;
        return com.hyrrapp.modules.recommendation.entity.RecommendationImpression.builder()
                .userId(userId)
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .trackingId(request.getTrackingId())
                .position(request.getPosition())
                .dwellTimeMs(request.getDwellTimeMs())
                .sourcePlacement(request.getSourcePlacement())
                .idempotencyKey(request.getIdempotencyKey())
                .build();
    }

    /**
     * Converts ActivityRecordRequest to a RecommendationActivity entity.
     */
    public com.hyrrapp.modules.recommendation.entity.RecommendationActivity toActivityEntity(
            Long userId,
            com.hyrrapp.modules.recommendation.dto.request.ActivityRecordRequest request) {
        if (request == null) return null;
        return com.hyrrapp.modules.recommendation.entity.RecommendationActivity.builder()
                .userId(userId)
                .activityType(request.getActivityType())
                .category(request.getCategory())
                .targetId(request.getTargetId())
                .trackingId(request.getTrackingId())
                .position(request.getPosition())
                .dwellTimeMs(request.getDwellTimeMs())
                .sourcePlacement(request.getSourcePlacement())
                .metadata(request.getMetadata())
                .idempotencyKey(request.getIdempotencyKey())
                .build();
    }
}
