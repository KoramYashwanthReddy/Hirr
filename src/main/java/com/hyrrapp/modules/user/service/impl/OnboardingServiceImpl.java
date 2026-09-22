package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.dto.onboarding.*;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.OnboardingService;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OnboardingServiceImpl implements OnboardingService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserExperienceProfileRepository experienceProfileRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final UserOnboardingProgressRepository onboardingProgressRepository;
    private final ProfileCompletionService profileCompletionService;

    @Override
    @Transactional(readOnly = true)
    public OnboardingStatusResponse getOnboardingStatus(Long userId) {
        User user = findUserById(userId);
        UserOnboardingProgress progress = getOrCreateProgress(user);
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse saveAboutYou(Long userId, SaveAboutYouRequest request) {
        User user = findUserById(userId);

        if (request.getFirstName() == null || request.getFirstName().trim().isBlank()) {
            throw new BadRequestException("First name is required");
        }
        if (request.getLastName() == null || request.getLastName().trim().isBlank()) {
            throw new BadRequestException("Last name is required");
        }
        if (request.getCountry() == null || request.getCountry().trim().isBlank()) {
            throw new BadRequestException("Country is required");
        }
        if (request.getState() == null || request.getState().trim().isBlank()) {
            throw new BadRequestException("State is required");
        }
        if (request.getCity() == null || request.getCity().trim().isBlank()) {
            throw new BadRequestException("City is required");
        }
        if (request.getCurrentStatus() == null || request.getCurrentStatus().trim().isBlank()) {
            throw new BadRequestException("Current status is required");
        }

        UserStatus userStatus = UserStatus.fromString(request.getCurrentStatus());

        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseGet(() -> UserProfile.builder().user(user).build());

        profile.setFirstName(request.getFirstName().trim());
        profile.setLastName(request.getLastName().trim());
        profile.setCountry(request.getCountry().trim());
        profile.setState(request.getState().trim());
        profile.setCity(request.getCity().trim());
        profile.setCurrentStatus(userStatus);
        profile.setHeadline(request.getHeadline() != null ? request.getHeadline().trim() : null);
        profile.setProfilePhotoUrl(request.getProfilePhotoUrl() != null ? request.getProfilePhotoUrl().trim() : null);

        userProfileRepository.save(profile);

        // Keep User entity name in sync
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setName((request.getFirstName().trim() + " " + request.getLastName().trim()).trim());
        userRepository.save(user);

        UserOnboardingProgress progress = getOrCreateProgress(user);
        progress.addCompletedStep("ABOUT_YOU");
        if (progress.getCurrentStep() <= 1) {
            progress.setCurrentStep(2);
        }
        if (progress.getStatus() == OnboardingStatus.NOT_STARTED) {
            progress.setStatus(OnboardingStatus.IN_PROGRESS);
        }
        onboardingProgressRepository.save(progress);

        log.info("Saved Step 1 (About You) for user: {}", userId);
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse saveExperience(Long userId, SaveExperienceRequest request) {
        User user = findUserById(userId);

        if (request.getExperienceLevel() == null || request.getExperienceLevel().trim().isBlank()) {
            throw new BadRequestException("Experience level is required");
        }

        ExperienceLevel experienceLevel = ExperienceLevel.fromString(request.getExperienceLevel());

        UserExperienceProfile exp = experienceProfileRepository.findByUserId(userId)
                .orElseGet(() -> UserExperienceProfile.builder().user(user).build());

        exp.setExperienceLevel(experienceLevel);

        // Conditional experience logic
        if (experienceLevel == ExperienceLevel.STUDENT || experienceLevel == ExperienceLevel.FRESHER) {
            exp.setCurrentJobTitle(null);
            exp.setCurrentCompany(null);
            exp.setYearsOfExperience(BigDecimal.ZERO);
        } else {
            exp.setCurrentJobTitle(request.getCurrentJobTitle() != null ? request.getCurrentJobTitle().trim() : null);
            exp.setCurrentCompany(request.getCurrentCompany() != null ? request.getCurrentCompany().trim() : null);
            exp.setYearsOfExperience(request.getYearsOfExperience() != null ? request.getYearsOfExperience() : deriveYears(experienceLevel));
        }

        experienceProfileRepository.save(exp);

        UserOnboardingProgress progress = getOrCreateProgress(user);
        progress.addCompletedStep("EXPERIENCE");
        if (progress.getCurrentStep() <= 2) {
            progress.setCurrentStep(3);
        }
        if (progress.getStatus() == OnboardingStatus.NOT_STARTED) {
            progress.setStatus(OnboardingStatus.IN_PROGRESS);
        }
        onboardingProgressRepository.save(progress);

        log.info("Saved Step 2 (Experience) for user: {}", userId);
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse saveSkills(Long userId, SaveSkillsRequest request) {
        User user = findUserById(userId);

        if (request.getSkills() == null || request.getSkills().isEmpty()) {
            throw new BadRequestException("At least one primary skill must be selected");
        }

        // Deduplicate skills case-insensitively while preserving display format
        Set<String> seen = new HashSet<>();
        List<String> distinctSkills = new ArrayList<>();
        for (String s : request.getSkills()) {
            if (s != null && !s.trim().isBlank()) {
                String clean = s.trim();
                if (seen.add(clean.toLowerCase())) {
                    distinctSkills.add(clean);
                }
            }
        }

        if (distinctSkills.isEmpty()) {
            throw new BadRequestException("At least one valid skill is required");
        }

        // Remove previous primary skills and re-populate
        List<UserSkill> existing = userSkillRepository.findByUserId(userId);
        userSkillRepository.deleteAll(existing);

        for (String skillName : distinctSkills) {
            Skill skill = skillRepository.findByNameIgnoreCase(skillName)
                    .orElseGet(() -> skillRepository.save(Skill.builder().name(skillName).category("General").build()));

            UserSkill userSkill = UserSkill.builder()
                    .user(user)
                    .skill(skill)
                    .primary(true)
                    .build();
            userSkillRepository.save(userSkill);
        }

        UserOnboardingProgress progress = getOrCreateProgress(user);
        progress.addCompletedStep("PRIMARY_SKILLS");
        if (progress.getCurrentStep() <= 3) {
            progress.setCurrentStep(4);
        }
        if (progress.getStatus() == OnboardingStatus.NOT_STARTED) {
            progress.setStatus(OnboardingStatus.IN_PROGRESS);
        }
        onboardingProgressRepository.save(progress);

        log.info("Saved Step 3 (Skills: {} items) for user: {}", distinctSkills.size(), userId);
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse saveJobPreferences(Long userId, SaveJobPreferencesRequest request) {
        User user = findUserById(userId);

        if (request.getDesiredJobTitles() == null || request.getDesiredJobTitles().isEmpty()) {
            throw new BadRequestException("At least one desired job title is required");
        }
        if (request.getJobCategory() == null || request.getJobCategory().trim().isBlank()) {
            throw new BadRequestException("Job category is required");
        }
        if (request.getWorkModes() == null || request.getWorkModes().isEmpty()) {
            throw new BadRequestException("At least one work mode must be selected");
        }
        if (request.getPreferredLocations() == null || request.getPreferredLocations().isEmpty()) {
            throw new BadRequestException("At least one preferred location must be selected");
        }
        if (request.getEmploymentTypes() == null || request.getEmploymentTypes().isEmpty()) {
            throw new BadRequestException("At least one employment type must be selected");
        }

        boolean notSpecified = Boolean.TRUE.equals(request.getPreferNotToSpecifySalary());
        if (!notSpecified) {
            BigDecimal min = request.getSalaryMin();
            BigDecimal max = request.getSalaryMax();

            if (min != null && min.compareTo(BigDecimal.ZERO) < 0) {
                throw new BadRequestException("Minimum salary cannot be negative");
            }
            if (max != null && max.compareTo(BigDecimal.ZERO) < 0) {
                throw new BadRequestException("Maximum salary cannot be negative");
            }
            if (min != null && max != null && min.compareTo(max) > 0) {
                throw new BadRequestException("Minimum salary cannot exceed maximum salary");
            }
            if ((min != null || max != null) && (request.getSalaryCurrency() == null || request.getSalaryCurrency().trim().isBlank())) {
                throw new BadRequestException("Salary currency is required when salary bounds are provided");
            }
        }

        UserJobPreference pref = jobPreferenceRepository.findByUserId(userId)
                .orElseGet(() -> UserJobPreference.builder().user(user).build());

        pref.setJobCategory(request.getJobCategory().trim());

        Set<String> titles = request.getDesiredJobTitles().stream()
                .map(String::trim)
                .filter(t -> !t.isEmpty())
                .collect(Collectors.toSet());
        pref.setDesiredJobTitles(titles);

        Set<String> modes = request.getWorkModes().stream()
                .map(String::trim)
                .filter(m -> !m.isEmpty())
                .collect(Collectors.toSet());
        pref.setWorkModes(modes);

        Set<String> locations = request.getPreferredLocations().stream()
                .map(String::trim)
                .filter(l -> !l.isEmpty())
                .collect(Collectors.toSet());
        pref.setPreferredLocations(locations);

        Set<String> types = request.getEmploymentTypes().stream()
                .map(String::trim)
                .filter(et -> !et.isEmpty())
                .collect(Collectors.toSet());
        pref.setEmploymentTypes(types);

        pref.setPreferNotToSpecifySalary(notSpecified);
        if (notSpecified) {
            pref.setSalaryMin(null);
            pref.setSalaryMax(null);
            pref.setSalaryCurrency(null);
        } else {
            pref.setSalaryMin(request.getSalaryMin());
            pref.setSalaryMax(request.getSalaryMax());
            pref.setSalaryCurrency(request.getSalaryCurrency() != null ? request.getSalaryCurrency().trim() : null);
        }

        jobPreferenceRepository.save(pref);

        UserOnboardingProgress progress = getOrCreateProgress(user);
        progress.addCompletedStep("JOB_PREFERENCES");
        if (progress.getCurrentStep() <= 4) {
            progress.setCurrentStep(5);
        }
        if (progress.getStatus() == OnboardingStatus.NOT_STARTED) {
            progress.setStatus(OnboardingStatus.IN_PROGRESS);
        }
        onboardingProgressRepository.save(progress);

        log.info("Saved Step 4 (Job Preferences) for user: {}", userId);
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse saveCareerGoals(Long userId, SaveCareerGoalsRequest request) {
        User user = findUserById(userId);

        if (request.getGoals() == null || request.getGoals().isEmpty()) {
            throw new BadRequestException("At least one career goal must be selected");
        }

        // Deduplicate goals
        Set<String> distinctGoals = request.getGoals().stream()
                .map(String::trim)
                .filter(g -> !g.isEmpty())
                .collect(Collectors.toSet());

        if (distinctGoals.isEmpty()) {
            throw new BadRequestException("At least one valid career goal is required");
        }

        List<UserCareerGoal> existing = careerGoalRepository.findByUserId(userId);
        careerGoalRepository.deleteAll(existing);

        for (String goal : distinctGoals) {
            UserCareerGoal cg = UserCareerGoal.builder()
                    .user(user)
                    .goal(goal)
                    .build();
            careerGoalRepository.save(cg);
        }

        UserOnboardingProgress progress = getOrCreateProgress(user);
        progress.addCompletedStep("CAREER_GOALS");
        if (progress.getStatus() == OnboardingStatus.NOT_STARTED) {
            progress.setStatus(OnboardingStatus.IN_PROGRESS);
        }
        onboardingProgressRepository.save(progress);

        log.info("Saved Step 5 (Career Goals: {} items) for user: {}", distinctGoals.size(), userId);
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional
    public OnboardingStatusResponse completeOnboarding(Long userId) {
        User user = findUserById(userId);

        // Strict Server-Side Validation: Verify each required section exists
        UserProfile profile = userProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Cannot complete onboarding: Step 1 (About You) has not been completed"));
        if (profile.getFirstName() == null || profile.getFirstName().isBlank()
                || profile.getLastName() == null || profile.getLastName().isBlank()
                || profile.getCountry() == null || profile.getCountry().isBlank()
                || profile.getCity() == null || profile.getCity().isBlank()
                || profile.getCurrentStatus() == null) {
            throw new BadRequestException("Cannot complete onboarding: Step 1 has missing required fields");
        }

        UserExperienceProfile exp = experienceProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Cannot complete onboarding: Step 2 (Experience) has not been completed"));
        if (exp.getExperienceLevel() == null) {
            throw new BadRequestException("Cannot complete onboarding: Step 2 experience level is missing");
        }

        List<UserSkill> skills = userSkillRepository.findByUserIdAndPrimaryTrue(userId);
        if (skills.isEmpty()) {
            throw new BadRequestException("Cannot complete onboarding: Step 3 (Primary Skills) has not been completed");
        }

        UserJobPreference jobPref = jobPreferenceRepository.findByUserId(userId)
                .orElseThrow(() -> new BadRequestException("Cannot complete onboarding: Step 4 (Job Preferences) has not been completed"));
        if (jobPref.getJobCategory() == null || jobPref.getJobCategory().isBlank()
                || jobPref.getDesiredJobTitles().isEmpty()
                || jobPref.getWorkModes().isEmpty()
                || jobPref.getPreferredLocations().isEmpty()
                || jobPref.getEmploymentTypes().isEmpty()) {
            throw new BadRequestException("Cannot complete onboarding: Step 4 has incomplete job preferences");
        }

        List<UserCareerGoal> goals = careerGoalRepository.findByUserId(userId);
        if (goals.isEmpty()) {
            throw new BadRequestException("Cannot complete onboarding: Step 5 (Career Goals) has not been completed");
        }

        UserOnboardingProgress progress = getOrCreateProgress(user);
        progress.addCompletedStep("ABOUT_YOU");
        progress.addCompletedStep("EXPERIENCE");
        progress.addCompletedStep("PRIMARY_SKILLS");
        progress.addCompletedStep("JOB_PREFERENCES");
        progress.addCompletedStep("CAREER_GOALS");
        progress.setStatus(OnboardingStatus.COMPLETED);
        progress.setCurrentStep(5);
        progress.setCompletedAt(LocalDateTime.now());
        onboardingProgressRepository.save(progress);

        log.info("Onboarding successfully completed for user: {} ({})", user.getId(), user.getEmail());
        return buildStatusResponse(user, progress);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Skill> searchSkills(String query) {
        if (query == null || query.trim().isBlank()) {
            return skillRepository.findTop50ByOrderByNameAsc();
        }
        return skillRepository.searchByName(query.trim());
    }

    private User findUserById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private UserOnboardingProgress getOrCreateProgress(User user) {
        return onboardingProgressRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserOnboardingProgress newProgress = UserOnboardingProgress.builder()
                            .user(user)
                            .status(OnboardingStatus.NOT_STARTED)
                            .currentStep(1)
                            .completedSteps("")
                            .build();
                    return onboardingProgressRepository.save(newProgress);
                });
    }

    private OnboardingStatusResponse buildStatusResponse(User user, UserOnboardingProgress progress) {
        int completion = profileCompletionService.getCompletionPercentage(user.getId());

        // Snapshot Step 1
        OnboardingStatusResponse.AboutYouDto aboutYouDto = userProfileRepository.findByUserId(user.getId())
                .map(p -> OnboardingStatusResponse.AboutYouDto.builder()
                        .firstName(p.getFirstName())
                        .lastName(p.getLastName())
                        .country(p.getCountry())
                        .state(p.getState())
                        .city(p.getCity())
                        .currentStatus(p.getCurrentStatus() != null ? p.getCurrentStatus().name() : null)
                        .headline(p.getHeadline())
                        .profilePhotoUrl(p.getProfilePhotoUrl())
                        .build())
                .orElseGet(() -> OnboardingStatusResponse.AboutYouDto.builder()
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .build());

        // Snapshot Step 2
        OnboardingStatusResponse.ExperienceDto experienceDto = experienceProfileRepository.findByUserId(user.getId())
                .map(e -> OnboardingStatusResponse.ExperienceDto.builder()
                        .experienceLevel(e.getExperienceLevel() != null ? e.getExperienceLevel().name() : null)
                        .currentJobTitle(e.getCurrentJobTitle())
                        .currentCompany(e.getCurrentCompany())
                        .yearsOfExperience(e.getYearsOfExperience())
                        .build())
                .orElse(null);

        // Snapshot Step 3
        List<String> skillsList = userSkillRepository.findByUserIdWithSkill(user.getId()).stream()
                .map(us -> us.getSkill().getName())
                .collect(Collectors.toList());

        // Snapshot Step 4
        OnboardingStatusResponse.JobPreferencesDto jobPreferencesDto = jobPreferenceRepository.findByUserId(user.getId())
                .map(jp -> OnboardingStatusResponse.JobPreferencesDto.builder()
                        .desiredJobTitles(new ArrayList<>(jp.getDesiredJobTitles()))
                        .jobCategory(jp.getJobCategory())
                        .workModes(new ArrayList<>(jp.getWorkModes()))
                        .preferredLocations(new ArrayList<>(jp.getPreferredLocations()))
                        .employmentTypes(new ArrayList<>(jp.getEmploymentTypes()))
                        .salaryMin(jp.getSalaryMin())
                        .salaryMax(jp.getSalaryMax())
                        .salaryCurrency(jp.getSalaryCurrency())
                        .preferNotToSpecifySalary(jp.isPreferNotToSpecifySalary())
                        .build())
                .orElse(null);

        // Snapshot Step 5
        List<String> goalsList = careerGoalRepository.findByUserId(user.getId()).stream()
                .map(UserCareerGoal::getGoal)
                .collect(Collectors.toList());

        return OnboardingStatusResponse.builder()
                .status(progress.getStatus())
                .currentStep(progress.getCurrentStep())
                .completedSteps(progress.getCompletedStepSet())
                .completedAt(progress.getCompletedAt())
                .profileCompletionPercentage(completion)
                .aboutYou(aboutYouDto)
                .experience(experienceDto)
                .skills(skillsList)
                .jobPreferences(jobPreferencesDto)
                .careerGoals(goalsList)
                .build();
    }

    private BigDecimal deriveYears(ExperienceLevel level) {
        return switch (level) {
            case LESS_THAN_1_YEAR -> new BigDecimal("0.5");
            case ONE_TO_THREE_YEARS -> new BigDecimal("2.0");
            case THREE_TO_FIVE_YEARS -> new BigDecimal("4.0");
            case FIVE_TO_TEN_YEARS -> new BigDecimal("7.0");
            case TEN_PLUS_YEARS -> new BigDecimal("10.0");
            default -> BigDecimal.ZERO;
        };
    }
}
