package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.modules.user.config.ProfileCompletionConfig;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse.MissingSection;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse.SectionScore;
import com.hyrrapp.modules.user.entity.UserExperienceProfile;
import com.hyrrapp.modules.user.entity.UserJobPreference;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ProfileCompletionServiceImpl implements com.hyrrapp.modules.user.service.ProfileCompletionService {

    private final ProfileCompletionConfig config;
    private final UserProfileRepository userProfileRepository;
    private final UserExperienceProfileRepository experienceProfileRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final UserOnboardingProgressRepository onboardingProgressRepository;

    @Override
    @Transactional(readOnly = true)
    public ProfileCompletionResponse calculateProfileCompletion(Long userId) {
        List<SectionScore> sections = new ArrayList<>();
        List<MissingSection> missingSections = new ArrayList<>();
        int totalEarned = 0;

        // 1. Basic Profile (e.g. 15%)
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(userId);
        int basicScore = 0;
        boolean basicCompleted = false;
        if (profileOpt.isPresent()) {
            UserProfile p = profileOpt.get();
            if (p.getFirstName() != null && !p.getFirstName().isBlank()
                    && p.getLastName() != null && !p.getLastName().isBlank()
                    && p.getCountry() != null && !p.getCountry().isBlank()
                    && p.getCity() != null && !p.getCity().isBlank()
                    && p.getCurrentStatus() != null) {
                basicScore = config.getBasicProfile();
                basicCompleted = true;
            }
        }
        totalEarned += basicScore;
        sections.add(SectionScore.builder()
                .key("BASIC_PROFILE")
                .name("Basic Profile")
                .weight(config.getBasicProfile())
                .earnedScore(basicScore)
                .completed(basicCompleted)
                .description("Name, location, and professional status")
                .build());
        if (!basicCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("BASIC_PROFILE")
                    .title("Complete Basic Profile")
                    .actionUrl("#profile")
                    .tab("overview")
                    .potentialPoints(config.getBasicProfile() - basicScore)
                    .build());
        }

        // 2. Career Information (e.g. 10%)
        Optional<UserExperienceProfile> expOpt = experienceProfileRepository.findByUserId(userId);
        int careerScore = 0;
        boolean careerCompleted = false;
        if (expOpt.isPresent() && expOpt.get().getExperienceLevel() != null) {
            careerScore = config.getCareerInformation();
            careerCompleted = true;
        }
        totalEarned += careerScore;
        sections.add(SectionScore.builder()
                .key("CAREER_INFO")
                .name("Career Information")
                .weight(config.getCareerInformation())
                .earnedScore(careerScore)
                .completed(careerCompleted)
                .description("Career stage and experience level")
                .build());
        if (!careerCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("CAREER_INFO")
                    .title("Set Experience Level")
                    .actionUrl("#profile")
                    .tab("experience")
                    .potentialPoints(config.getCareerInformation() - careerScore)
                    .build());
        }

        // 3. Primary Skills (e.g. 10%)
        int skillCount = userSkillRepository.findByUserIdAndPrimaryTrue(userId).size();
        int skillsScore = 0;
        boolean skillsCompleted = false;
        if (skillCount >= 3) {
            skillsScore = config.getPrimarySkills();
            skillsCompleted = true;
        } else if (skillCount >= 1) {
            skillsScore = Math.max(1, config.getPrimarySkills() / 2);
        }
        totalEarned += skillsScore;
        sections.add(SectionScore.builder()
                .key("PRIMARY_SKILLS")
                .name("Primary Skills")
                .weight(config.getPrimarySkills())
                .earnedScore(skillsScore)
                .completed(skillsCompleted)
                .description(skillCount + " primary skills selected (3–8 recommended)")
                .build());
        if (!skillsCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("PRIMARY_SKILLS")
                    .title("Add More Skills (3–8 recommended)")
                    .actionUrl("#profile")
                    .tab("skills")
                    .potentialPoints(config.getPrimarySkills() - skillsScore)
                    .build());
        }

        // 4. Job Preferences (e.g. 10%)
        Optional<UserJobPreference> prefOpt = jobPreferenceRepository.findByUserId(userId);
        int jobPrefScore = 0;
        boolean jobPrefCompleted = false;
        if (prefOpt.isPresent()) {
            UserJobPreference jp = prefOpt.get();
            if (jp.getJobCategory() != null && !jp.getJobCategory().isBlank()
                    && jp.getDesiredJobTitles() != null && !jp.getDesiredJobTitles().isEmpty()
                    && jp.getWorkModes() != null && !jp.getWorkModes().isEmpty()) {
                jobPrefScore = config.getJobPreferences();
                jobPrefCompleted = true;
            }
        }
        totalEarned += jobPrefScore;
        sections.add(SectionScore.builder()
                .key("JOB_PREFERENCES")
                .name("Job Preferences")
                .weight(config.getJobPreferences())
                .earnedScore(jobPrefScore)
                .completed(jobPrefCompleted)
                .description("Desired titles, categories, and work mode preferences")
                .build());
        if (!jobPrefCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("JOB_PREFERENCES")
                    .title("Configure Job Preferences")
                    .actionUrl("#settings")
                    .tab("preferences")
                    .potentialPoints(config.getJobPreferences() - jobPrefScore)
                    .build());
        }

        // 5. Detailed Experience (e.g. 15%)
        // From onboarding, current company & title grants initial partial score if provided
        int detailedExpScore = 0;
        boolean detailedExpCompleted = false;
        if (expOpt.isPresent() && expOpt.get().getCurrentCompany() != null && !expOpt.get().getCurrentCompany().isBlank()) {
            detailedExpScore = 5; // initial foundation credit
        }
        totalEarned += detailedExpScore;
        sections.add(SectionScore.builder()
                .key("EXPERIENCE")
                .name("Experience History")
                .weight(config.getExperience())
                .earnedScore(detailedExpScore)
                .completed(detailedExpCompleted)
                .description("Detailed roles, responsibilities, and achievements")
                .build());
        missingSections.add(MissingSection.builder()
                .key("EXPERIENCE")
                .title("Add Full Experience History")
                .actionUrl("#profile")
                .tab("experience")
                .potentialPoints(config.getExperience() - detailedExpScore)
                .build());

        // 6. Education (e.g. 10%)
        sections.add(SectionScore.builder()
                .key("EDUCATION")
                .name("Education History")
                .weight(config.getEducation())
                .earnedScore(0)
                .completed(false)
                .description("Degree, institution, and graduation timeline")
                .build());
        missingSections.add(MissingSection.builder()
                .key("EDUCATION")
                .title("Add Education History")
                .actionUrl("#profile")
                .tab("education")
                .potentialPoints(config.getEducation())
                .build());

        // 7. Projects (e.g. 10%)
        sections.add(SectionScore.builder()
                .key("PROJECTS")
                .name("Featured Projects")
                .weight(config.getProjects())
                .earnedScore(0)
                .completed(false)
                .description("Key personal, open-source, or academic projects")
                .build());
        missingSections.add(MissingSection.builder()
                .key("PROJECTS")
                .title("Add Projects")
                .actionUrl("#profile")
                .tab("projects")
                .potentialPoints(config.getProjects())
                .build());

        // 8. Resume (e.g. 15%)
        sections.add(SectionScore.builder()
                .key("RESUME")
                .name("Resume / CV Document")
                .weight(config.getResume())
                .earnedScore(0)
                .completed(false)
                .description("Uploaded PDF or generated CV")
                .build());
        missingSections.add(MissingSection.builder()
                .key("RESUME")
                .title("Upload Resume / CV")
                .actionUrl("#profile")
                .tab("documents")
                .potentialPoints(config.getResume())
                .build());

        // 9. Certifications (e.g. 5%)
        sections.add(SectionScore.builder()
                .key("CERTIFICATIONS")
                .name("Certifications & Credentials")
                .weight(config.getCertifications())
                .earnedScore(0)
                .completed(false)
                .description("Industry certifications and licenses")
                .build());
        missingSections.add(MissingSection.builder()
                .key("CERTIFICATIONS")
                .title("Add Certifications")
                .actionUrl("#profile")
                .tab("certifications")
                .potentialPoints(config.getCertifications())
                .build());

        // 10. Professional Links (e.g. 5%)
        sections.add(SectionScore.builder()
                .key("PROFESSIONAL_LINKS")
                .name("Professional Links")
                .weight(config.getProfessionalLinks())
                .earnedScore(0)
                .completed(false)
                .description("LinkedIn, GitHub, or Portfolio website")
                .build());
        missingSections.add(MissingSection.builder()
                .key("PROFESSIONAL_LINKS")
                .title("Add Portfolio / GitHub Links")
                .actionUrl("#profile")
                .tab("overview")
                .potentialPoints(config.getProfessionalLinks())
                .build());

        // Check if foundation is complete
        boolean foundationDone = onboardingProgressRepository.findByUserId(userId)
                .map(p -> p.getStatus() == com.hyrrapp.modules.user.entity.OnboardingStatus.COMPLETED)
                .orElse(false);

        // Cap score at 100
        int finalPercentage = Math.min(100, Math.max(0, totalEarned));

        return ProfileCompletionResponse.builder()
                .totalPercentage(finalPercentage)
                .foundationCompleted(foundationDone)
                .sections(sections)
                .missingSections(missingSections)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public int getCompletionPercentage(Long userId) {
        return calculateProfileCompletion(userId).getTotalPercentage();
    }
}
