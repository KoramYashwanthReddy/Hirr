package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillCreateRequest;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillUpdateRequest;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillMatchResultDto;
import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import com.hyrrapp.modules.recommendation.enums.CareerLevel;
import com.hyrrapp.modules.recommendation.enums.ProficiencyLevel;
import com.hyrrapp.modules.recommendation.enums.SkillMatchStatus;
import com.hyrrapp.modules.recommendation.enums.SkillVerificationStatus;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import com.hyrrapp.modules.recommendation.service.RecommendationInterestSignalProvider;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Production-ready implementation of CareerIntelligenceService.
 * Derives structured career signals from canonical profile, experience, education,
 * certification, and skill models with Redis caching and deterministic matching.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CareerIntelligenceServiceImpl implements CareerIntelligenceService {

    private final UserProfileRepository userProfileRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;
    private final UserCertificationRepository userCertificationRepository;
    private final UserCareerGoalRepository userCareerGoalRepository;
    private final UserJobPreferenceRepository userJobPreferenceRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;

    private final ObjectProvider<RecommendationInterestSignalProvider> interestSignalProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;

    private static final String CACHE_KEY_PREFIX = "hirr:rec:career-intel:user:";
    private static final long CACHE_TTL_SECONDS = 3600; // 1 hour

    @Override
    @Transactional(readOnly = true)
    public CareerIntelligenceSummaryDto getCareerIntelligenceSummary(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }

        // 1. Try cache
        String cacheKey = CACHE_KEY_PREFIX + userId;
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null) {
            Optional<CareerIntelligenceSummaryDto> cached = cacheService.get(cacheKey, CareerIntelligenceSummaryDto.class);
            if (cached.isPresent()) {
                log.debug("Career intelligence cache hit for user #{}", userId);
                return cached.get();
            }
        }

        // 2. Fetch canonical user and profile
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(userId);

        // 3. Experiences & Experience Years
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId);
        double totalYears = calculateTotalExperienceYears(experiences);
        CareerLevel careerLevel = determineCareerLevel(totalYears);

        // Current position fallback
        String currentPos = profileOpt.map(UserProfile::getCurrentPosition).orElse(null);
        if ((currentPos == null || currentPos.isBlank()) && !experiences.isEmpty()) {
            currentPos = experiences.get(0).getTitle();
        }

        // 4. Skills & Verification
        List<UserSkillDto> allSkills = getUserSkills(userId, experiences);
        List<UserSkillDto> primarySkills = allSkills.stream()
                .filter(UserSkillDto::isPrimary)
                .collect(Collectors.toList());

        // 5. Education & Credentials
        List<UserEducation> educations = userEducationRepository.findByUserIdOrderByStartYearDesc(userId);
        String highestEdu = educations.isEmpty() ? null : educations.get(0).getDegree();

        List<UserCertification> certifications = userCertificationRepository.findByUserIdOrderByIdDesc(userId);

        // 6. Goals & Preferences
        List<UserCareerGoal> goals = userCareerGoalRepository.findByUserId(userId);
        List<String> activeGoalStrings = goals.stream()
                .map(UserCareerGoal::getGoal)
                .collect(Collectors.toList());

        Optional<UserJobPreference> preferenceOpt = userJobPreferenceRepository.findByUserId(userId);
        Set<String> preferredLocations = new HashSet<>();
        Set<String> preferredWorkModes = new HashSet<>();
        Set<String> desiredJobTitles = new HashSet<>();

        if (preferenceOpt.isPresent()) {
            UserJobPreference pref = preferenceOpt.get();
            if (pref.getPreferredLocations() != null) preferredLocations.addAll(pref.getPreferredLocations());
            if (pref.getWorkModes() != null) preferredWorkModes.addAll(pref.getWorkModes());
            if (pref.getDesiredJobTitles() != null) desiredJobTitles.addAll(pref.getDesiredJobTitles());
        }

        // 7. Behavioral Intent from Module 08
        BehavioralIntent primaryIntent = null;
        RecommendationInterestSignalProvider signalProvider = interestSignalProvider.getIfAvailable();
        if (signalProvider != null) {
            try {
                primaryIntent = signalProvider.getPrimaryIntent(userId);
            } catch (Exception ex) {
                log.warn("Failed to retrieve behavioral intent for user #{}: {}", userId, ex.getMessage());
            }
        }

        // 8. Construct summary DTO
        CareerIntelligenceSummaryDto summary = CareerIntelligenceSummaryDto.builder()
                .userId(userId)
                .headline(profileOpt.map(UserProfile::getHeadline).orElse(null))
                .currentPosition(currentPos)
                .industry(profileOpt.map(UserProfile::getIndustry).orElse(null))
                .totalExperienceYears(Math.round(totalYears * 10.0) / 10.0)
                .careerLevel(careerLevel)
                .skillsCount(allSkills.size())
                .primarySkills(primarySkills)
                .allSkills(allSkills)
                .highestEducation(highestEdu)
                .certificationsCount(certifications.size())
                .activeGoals(activeGoalStrings)
                .preferredLocations(preferredLocations)
                .preferredWorkModes(preferredWorkModes)
                .desiredJobTitles(desiredJobTitles)
                .primaryBehavioralIntent(primaryIntent)
                .calculatedAt(LocalDateTime.now())
                .build();

        // 9. Cache in Redis
        if (cacheService != null) {
            cacheService.set(cacheKey, summary, CACHE_TTL_SECONDS);
        }

        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserSkillDto> getUserSkills(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId);
        return getUserSkills(userId, experiences);
    }

    private List<UserSkillDto> getUserSkills(Long userId, List<UserExperience> experiences) {
        List<UserSkill> userSkills = userSkillRepository.findByUserIdWithSkill(userId);
        if (userSkills.isEmpty()) {
            userSkills = userSkillRepository.findByUserId(userId);
        }

        // Collect text evidence from user experiences for verification determination
        Set<String> experienceEvidenceTokens = new HashSet<>();
        for (UserExperience exp : experiences) {
            if (exp.getSkills() != null) {
                Arrays.stream(exp.getSkills().split("[,;\\n]+"))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .map(String::toLowerCase)
                        .forEach(experienceEvidenceTokens::add);
            }
            if (exp.getDescription() != null) {
                experienceEvidenceTokens.add(exp.getDescription().toLowerCase());
            }
        }

        return userSkills.stream()
                .map(us -> mapToUserSkillDto(us, experienceEvidenceTokens))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserSkillDto addSkill(Long userId, UserSkillCreateRequest request) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("Skill request cannot be null");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        // Resolve or create canonical Skill
        Skill skill = resolveSkill(request);

        // Check if user already has this skill
        if (userSkillRepository.existsByUserIdAndSkillId(userId, skill.getId())) {
            throw new IllegalArgumentException("Skill '" + skill.getName() + "' is already in your profile");
        }

        // Determine verification status based on experience evidence
        List<UserExperience> experiences = userExperienceRepository.findByUserIdOrderByStartYearDesc(userId);
        boolean hasEvidence = hasSkillEvidence(skill.getName(), experiences);

        SkillVerificationStatus verificationStatus = hasEvidence
                ? SkillVerificationStatus.EVIDENCE_SUPPORTED
                : SkillVerificationStatus.DECLARED;

        ProficiencyLevel proficiency = request.getProficiencyLevel() != null
                ? request.getProficiencyLevel()
                : ProficiencyLevel.INTERMEDIATE;

        Double yearsExp = request.getYearsOfExperience() != null
                ? request.getYearsOfExperience()
                : 1.0;

        UserSkill userSkill = UserSkill.builder()
                .user(user)
                .skill(skill)
                .primary(request.isPrimary())
                .proficiencyLevel(proficiency.name())
                .yearsOfExperience(yearsExp)
                .verifiedStatus(verificationStatus.name())
                .build();

        UserSkill saved = userSkillRepository.save(userSkill);
        invalidateCareerIntelligenceCache(userId);

        log.info("Added skill '{}' for user #{} with status {}", skill.getName(), userId, verificationStatus);
        return mapToUserSkillDto(saved, Set.of());
    }

    @Override
    @Transactional
    public UserSkillDto updateSkill(Long userId, Long userSkillId, UserSkillUpdateRequest request) {
        if (userId == null || userSkillId == null) {
            throw new IllegalArgumentException("User ID and UserSkill ID cannot be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("Update request cannot be null");
        }

        UserSkill userSkill = userSkillRepository.findByIdAndUserId(userSkillId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("UserSkill", "id", userSkillId));

        if (request.getProficiencyLevel() != null) {
            userSkill.setProficiencyLevel(request.getProficiencyLevel().name());
        }
        if (request.getYearsOfExperience() != null) {
            userSkill.setYearsOfExperience(request.getYearsOfExperience());
        }
        if (request.getIsPrimary() != null) {
            userSkill.setPrimary(request.getIsPrimary());
        }

        UserSkill updated = userSkillRepository.save(userSkill);
        invalidateCareerIntelligenceCache(userId);

        log.info("Updated user skill #{} for user #{}", userSkillId, userId);
        return mapToUserSkillDto(updated, Set.of());
    }

    @Override
    @Transactional
    public void removeSkill(Long userId, Long userSkillId) {
        if (userId == null || userSkillId == null) {
            throw new IllegalArgumentException("User ID and UserSkill ID cannot be null");
        }

        UserSkill userSkill = userSkillRepository.findByIdAndUserId(userSkillId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("UserSkill", "id", userSkillId));

        userSkillRepository.delete(userSkill);
        invalidateCareerIntelligenceCache(userId);

        log.info("Removed user skill #{} for user #{}", userSkillId, userId);
    }

    @Override
    @Transactional(readOnly = true)
    public SkillMatchResultDto matchSkillsToJob(Long userId, Long jobId) {
        if (userId == null || jobId == null) {
            throw new IllegalArgumentException("User ID and Job ID cannot be null");
        }

        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));

        List<UserSkillDto> userSkills = getUserSkills(userId);
        List<String> jobSkills = parseSkillsList(job.getSkills());

        SkillMatchResultDto result = matchSkills(userSkills, jobSkills, Collections.emptyList());
        result.setJobId(job.getId());
        result.setJobTitle(job.getTitle());
        result.setCompanyName(job.getCompany());

        // Assess experience alignment
        CareerIntelligenceSummaryDto summary = getCareerIntelligenceSummary(userId);
        result.setExperienceAlignment(evaluateExperienceAlignment(summary, job.getExperienceLevel()));

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public SkillMatchResultDto matchSkillsToRequirements(Long userId, Collection<String> requiredSkills, Collection<String> preferredSkills) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null");
        }
        List<UserSkillDto> userSkills = getUserSkills(userId);
        return matchSkills(userSkills, requiredSkills, preferredSkills);
    }

    private SkillMatchResultDto matchSkills(List<UserSkillDto> userSkills, Collection<String> requiredSkills, Collection<String> preferredSkills) {
        List<String> reqList = requiredSkills != null
                ? requiredSkills.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().collect(Collectors.toList())
                : Collections.emptyList();

        List<String> prefList = preferredSkills != null
                ? preferredSkills.stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().collect(Collectors.toList())
                : Collections.emptyList();

        Set<String> allJobSkillsNormalized = new LinkedHashSet<>();
        reqList.forEach(s -> allJobSkillsNormalized.add(s.toLowerCase()));
        prefList.forEach(s -> allJobSkillsNormalized.add(s.toLowerCase()));

        int totalApplicableSkills = reqList.size() + prefList.size();

        if (totalApplicableSkills == 0) {
            return SkillMatchResultDto.builder()
                    .totalJobSkills(0)
                    .matchedSkillsCount(0)
                    .missingSkillsCount(0)
                    .skillCoveragePercentage(0.0)
                    .matchStatus(SkillMatchStatus.INSUFFICIENT_DATA)
                    .explanation("Job posting has no structured skill requirements specified.")
                    .additionalUserSkills(userSkills.stream().map(UserSkillDto::getSkillName).collect(Collectors.toList()))
                    .build();
        }

        List<UserSkillDto> matchedSkills = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();
        List<String> additionalSkills = new ArrayList<>();

        Map<String, UserSkillDto> userSkillMap = new HashMap<>();
        for (UserSkillDto us : userSkills) {
            if (us.getSkillName() != null) {
                userSkillMap.put(us.getSkillName().trim().toLowerCase(), us);
            }
        }

        // Match required skills
        for (String req : reqList) {
            String norm = req.toLowerCase();
            if (userSkillMap.containsKey(norm)) {
                matchedSkills.add(userSkillMap.get(norm));
            } else {
                missingSkills.add(req);
            }
        }

        // Match preferred skills
        for (String pref : prefList) {
            String norm = pref.toLowerCase();
            if (userSkillMap.containsKey(norm)) {
                if (!matchedSkills.contains(userSkillMap.get(norm))) {
                    matchedSkills.add(userSkillMap.get(norm));
                }
            } else {
                if (!missingSkills.contains(pref)) {
                    missingSkills.add(pref + " (Preferred)");
                }
            }
        }

        // Identify additional user skills not required by job
        for (UserSkillDto us : userSkills) {
            if (us.getSkillName() != null && !allJobSkillsNormalized.contains(us.getSkillName().trim().toLowerCase())) {
                additionalSkills.add(us.getSkillName());
            }
        }

        int matchedCount = matchedSkills.size();
        double coverage = Math.round(((double) matchedCount / totalApplicableSkills) * 1000.0) / 10.0;

        SkillMatchStatus status;
        if (coverage >= 75.0) {
            status = SkillMatchStatus.HIGH_MATCH;
        } else if (coverage >= 50.0) {
            status = SkillMatchStatus.MODERATE_MATCH;
        } else {
            status = SkillMatchStatus.LOW_MATCH;
        }

        String explanation = String.format("Matched %d of %d required skills (%.1f%% coverage). %s",
                matchedCount,
                totalApplicableSkills,
                coverage,
                missingSkills.isEmpty() ? "All required skills matched!" : "Missing: " + String.join(", ", missingSkills)
        );

        return SkillMatchResultDto.builder()
                .totalJobSkills(totalApplicableSkills)
                .matchedSkillsCount(matchedCount)
                .missingSkillsCount(missingSkills.size())
                .skillCoveragePercentage(coverage)
                .matchStatus(status)
                .matchedSkills(matchedSkills)
                .missingSkills(missingSkills)
                .additionalUserSkills(additionalSkills)
                .explanation(explanation)
                .build();
    }

    @Override
    public void invalidateCareerIntelligenceCache(Long userId) {
        if (userId == null) return;
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null) {
            String cacheKey = CACHE_KEY_PREFIX + userId;
            cacheService.delete(cacheKey);
            log.debug("Invalidated career intelligence cache for user #{}", userId);
        }
    }

    private Skill resolveSkill(UserSkillCreateRequest request) {
        if (request.getSkillId() != null) {
            return skillRepository.findById(request.getSkillId())
                    .orElseThrow(() -> new ResourceNotFoundException("Skill", "id", request.getSkillId()));
        }

        if (request.getSkillName() == null || request.getSkillName().trim().isEmpty()) {
            throw new IllegalArgumentException("Skill name or ID must be provided");
        }

        String rawName = request.getSkillName().trim();
        String canonicalName = normalizeSkillName(rawName);

        return skillRepository.findByNameIgnoreCase(canonicalName)
                .orElseGet(() -> skillRepository.save(Skill.builder()
                        .name(canonicalName)
                        .category("General")
                        .build()));
    }

    private String normalizeSkillName(String name) {
        if (name == null) return "";
        String trimmed = name.trim();
        if (trimmed.length() <= 1) return trimmed.toUpperCase();
        // Capitalize first letter of each word if not an acronym like AWS, SQL
        if (trimmed.equals(trimmed.toUpperCase()) && trimmed.length() <= 4) {
            return trimmed;
        }
        return Arrays.stream(trimmed.split("\\s+"))
                .map(word -> word.isEmpty() ? "" : Character.toUpperCase(word.charAt(0)) + word.substring(1).toLowerCase())
                .collect(Collectors.joining(" "));
    }

    private boolean hasSkillEvidence(String skillName, List<UserExperience> experiences) {
        if (skillName == null || experiences == null || experiences.isEmpty()) {
            return false;
        }
        String lowerSkill = skillName.trim().toLowerCase();
        for (UserExperience exp : experiences) {
            if (exp.getSkills() != null && exp.getSkills().toLowerCase().contains(lowerSkill)) {
                return true;
            }
            if (exp.getDescription() != null && exp.getDescription().toLowerCase().contains(lowerSkill)) {
                return true;
            }
        }
        return false;
    }

    private UserSkillDto mapToUserSkillDto(UserSkill us, Set<String> evidenceTokens) {
        Skill skill = us.getSkill();
        String skillName = skill != null ? skill.getName() : "Unknown";
        String category = skill != null ? skill.getCategory() : "General";

        // Determine verification status
        SkillVerificationStatus status;
        if ("VERIFIED".equalsIgnoreCase(us.getVerifiedStatus())) {
            status = SkillVerificationStatus.VERIFIED;
        } else if ("EVIDENCE_SUPPORTED".equalsIgnoreCase(us.getVerifiedStatus()) ||
                evidenceTokens.contains(skillName.toLowerCase()) ||
                evidenceTokens.stream().anyMatch(e -> e.contains(skillName.toLowerCase()))) {
            status = SkillVerificationStatus.EVIDENCE_SUPPORTED;
        } else {
            status = SkillVerificationStatus.DECLARED;
        }

        ProficiencyLevel profLevel = ProficiencyLevel.INTERMEDIATE;
        if (us.getProficiencyLevel() != null) {
            try {
                profLevel = ProficiencyLevel.valueOf(us.getProficiencyLevel().toUpperCase());
            } catch (IllegalArgumentException ignored) {
            }
        }

        return UserSkillDto.builder()
                .id(us.getId())
                .skillId(skill != null ? skill.getId() : null)
                .skillName(skillName)
                .category(category)
                .isPrimary(us.isPrimary())
                .proficiencyLevel(profLevel)
                .yearsOfExperience(us.getYearsOfExperience() != null ? us.getYearsOfExperience() : 1.0)
                .verificationStatus(status)
                .createdAt(us.getCreatedAt())
                .build();
    }

    private double calculateTotalExperienceYears(List<UserExperience> experiences) {
        if (experiences == null || experiences.isEmpty()) {
            return 0.0;
        }
        int currentYear = LocalDate.now().getYear();
        double total = 0.0;

        for (UserExperience exp : experiences) {
            if (exp.getStartYear() == null) continue;
            int start = exp.getStartYear();
            int end = (exp.getCurrentlyWorking() != null && exp.getCurrentlyWorking()) || exp.getEndYear() == null
                    ? currentYear
                    : exp.getEndYear();

            double duration = Math.max(0.5, end - start);
            total += duration;
        }

        return total;
    }

    private CareerLevel determineCareerLevel(double years) {
        if (years >= 15.0) {
            return CareerLevel.EXECUTIVE;
        } else if (years >= 10.0) {
            return CareerLevel.LEAD_PRINCIPAL;
        } else if (years >= 6.0) {
            return CareerLevel.SENIOR;
        } else if (years >= 3.0) {
            return CareerLevel.MID_LEVEL;
        } else {
            return CareerLevel.ENTRY_LEVEL;
        }
    }

    private List<String> parseSkillsList(String rawSkills) {
        if (rawSkills == null || rawSkills.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(rawSkills.split("[,;\\n]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    private String evaluateExperienceAlignment(CareerIntelligenceSummaryDto summary, String jobExpLevel) {
        if (jobExpLevel == null || jobExpLevel.isBlank()) {
            return "No specific experience level required by job posting.";
        }
        double userYears = summary.getTotalExperienceYears() != null ? summary.getTotalExperienceYears() : 0.0;
        return String.format("Candidate has %.1f years of experience (%s), evaluated against job level: %s.",
                userYears,
                summary.getCareerLevel() != null ? summary.getCareerLevel().name() : "Unspecified",
                jobExpLevel
        );
    }
}
