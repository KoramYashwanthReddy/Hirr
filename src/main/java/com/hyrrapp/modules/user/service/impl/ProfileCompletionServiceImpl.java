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
    private final UserExperienceRepository experienceRepository;
    private final UserEducationRepository educationRepository;
    private final UserProjectRepository projectRepository;
    private final UserCertificationRepository certificationRepository;
    private final UserDocumentRepository userDocumentRepository;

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
            String fName = p.getFirstName() != null && !p.getFirstName().isBlank() ? p.getFirstName() : (p.getUser() != null ? p.getUser().getFirstName() : null);
            String lName = p.getLastName() != null && !p.getLastName().isBlank() ? p.getLastName() : (p.getUser() != null ? p.getUser().getLastName() : null);
            boolean hasName = fName != null && !fName.isBlank() && lName != null && !lName.isBlank();
            boolean hasLocation = (p.getCountry() != null && !p.getCountry().isBlank()) || (p.getCity() != null && !p.getCity().isBlank());
            boolean hasStatusOrHeadline = p.getCurrentStatus() != null || (p.getHeadline() != null && !p.getHeadline().isBlank());
            if (hasName && hasLocation && hasStatusOrHeadline) {
                basicScore = config.getBasicProfile();
                basicCompleted = true;
            } else if (hasName || hasLocation) {
                basicScore = Math.max(1, config.getBasicProfile() / 2);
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
                    .code("ADD_BASIC_PROFILE")
                    .title("Complete Basic Profile")
                    .description("Add your full name, location, and professional headline.")
                    .priority("HIGH")
                    .action("EDIT_BASIC_PROFILE")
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
                    .code("SET_EXPERIENCE_LEVEL")
                    .title("Set Experience Level")
                    .description("Specify your career stage and current experience level.")
                    .priority("MEDIUM")
                    .action("EDIT_EXPERIENCE_LEVEL")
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
                    .code("ADD_PRIMARY_SKILLS")
                    .title("Add More Skills (3–8 recommended)")
                    .description("Highlight at least 3 primary technical skills.")
                    .priority("HIGH")
                    .action("EDIT_SKILLS")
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
                    .code("CONFIGURE_JOB_PREFERENCES")
                    .title("Configure Job Preferences")
                    .description("Set target job titles, work modes (remote/hybrid), and preferences.")
                    .priority("MEDIUM")
                    .action("EDIT_PREFERENCES")
                    .actionUrl("#settings")
                    .tab("preferences")
                    .potentialPoints(config.getJobPreferences() - jobPrefScore)
                    .build());
        }

        // 5. Detailed Experience (e.g. 15%)
        int detailedExpScore = 0;
        boolean detailedExpCompleted = false;
        int expCount = experienceRepository != null ? experienceRepository.findByUserIdOrderByStartYearDesc(userId).size() : 0;
        if (expCount > 0) {
            detailedExpScore = config.getExperience();
            detailedExpCompleted = true;
        } else if (expOpt.isPresent() && expOpt.get().getCurrentCompany() != null && !expOpt.get().getCurrentCompany().isBlank()) {
            detailedExpScore = 5; // initial foundation credit
        }
        totalEarned += detailedExpScore;
        sections.add(SectionScore.builder()
                .key("EXPERIENCE")
                .name("Experience History")
                .weight(config.getExperience())
                .earnedScore(detailedExpScore)
                .completed(detailedExpCompleted)
                .description(expCount > 0 ? expCount + " positions recorded" : "Detailed roles, responsibilities, and achievements")
                .build());
        if (!detailedExpCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("EXPERIENCE")
                    .code("ADD_EXPERIENCE")
                    .title("Add Full Experience History")
                    .description("Add your past employment history and project achievements.")
                    .priority("HIGH")
                    .action("EDIT_EXPERIENCE")
                    .actionUrl("#profile")
                    .tab("experience")
                    .potentialPoints(config.getExperience() - detailedExpScore)
                    .build());
        }

        // 6. Education (e.g. 10%)
        int eduCount = educationRepository != null ? educationRepository.findByUserIdOrderByStartYearDesc(userId).size() : 0;
        int eduScore = eduCount > 0 ? config.getEducation() : 0;
        boolean eduCompleted = eduCount > 0;
        totalEarned += eduScore;
        sections.add(SectionScore.builder()
                .key("EDUCATION")
                .name("Education History")
                .weight(config.getEducation())
                .earnedScore(eduScore)
                .completed(eduCompleted)
                .description(eduCount > 0 ? eduCount + " education records added" : "Degree, institution, and graduation timeline")
                .build());
        if (!eduCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("EDUCATION")
                    .code("ADD_EDUCATION")
                    .title("Add Education History")
                    .description("Add degrees, academic institutions, and graduation timeline.")
                    .priority("MEDIUM")
                    .action("EDIT_EDUCATION")
                    .actionUrl("#profile")
                    .tab("education")
                    .potentialPoints(config.getEducation())
                    .build());
        }

        // 7. Projects (e.g. 10%)
        int projCount = projectRepository != null ? projectRepository.findByUserIdOrderByIdDesc(userId).size() : 0;
        int projScore = projCount > 0 ? config.getProjects() : 0;
        boolean projCompleted = projCount > 0;
        totalEarned += projScore;
        sections.add(SectionScore.builder()
                .key("PROJECTS")
                .name("Featured Projects")
                .weight(config.getProjects())
                .earnedScore(projScore)
                .completed(projCompleted)
                .description(projCount > 0 ? projCount + " projects highlighted" : "Key personal, open-source, or academic projects")
                .build());
        if (!projCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("PROJECTS")
                    .code("ADD_PROJECTS")
                    .title("Add Projects")
                    .description("Showcase technical projects demonstrating your capabilities.")
                    .priority("LOW")
                    .action("EDIT_PROJECTS")
                    .actionUrl("#profile")
                    .tab("projects")
                    .potentialPoints(config.getProjects())
                    .build());
        }

        // 8. Resume (e.g. 15%)
        boolean hasResume = false;
        if (userDocumentRepository != null) {
            List<com.hyrrapp.modules.user.entity.UserDocument> docs = userDocumentRepository.findByUserIdOrderByCreatedAtDesc(userId);
            hasResume = docs.stream().anyMatch(d -> "RESUME".equalsIgnoreCase(d.getCategory()) || Boolean.TRUE.equals(d.getPrimary()));
        }
        int resumeScore = hasResume ? config.getResume() : 0;
        boolean resumeCompleted = hasResume;
        totalEarned += resumeScore;
        sections.add(SectionScore.builder()
                .key("RESUME")
                .name("Resume / CV Document")
                .weight(config.getResume())
                .earnedScore(resumeScore)
                .completed(resumeCompleted)
                .description(hasResume ? "Active resume uploaded" : "Uploaded PDF or generated CV")
                .build());
        if (!resumeCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("RESUME")
                    .code("UPLOAD_RESUME")
                    .title("Upload Resume / CV")
                    .description("Upload an up-to-date resume document to share with recruiters.")
                    .priority("HIGH")
                    .action("UPLOAD_RESUME")
                    .actionUrl("#profile")
                    .tab("documents")
                    .potentialPoints(config.getResume())
                    .build());
        }

        // 9. Certifications (e.g. 5%)
        int certCount = certificationRepository != null ? certificationRepository.findByUserIdOrderByIdDesc(userId).size() : 0;
        int certScore = certCount > 0 ? config.getCertifications() : 0;
        boolean certCompleted = certCount > 0;
        totalEarned += certScore;
        sections.add(SectionScore.builder()
                .key("CERTIFICATIONS")
                .name("Certifications & Credentials")
                .weight(config.getCertifications())
                .earnedScore(certScore)
                .completed(certCompleted)
                .description(certCount > 0 ? certCount + " certifications verified" : "Industry certifications and licenses")
                .build());
        if (!certCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("CERTIFICATIONS")
                    .code("ADD_CERTIFICATIONS")
                    .title("Add Certifications")
                    .description("Add verified industry certifications and licenses.")
                    .priority("LOW")
                    .action("EDIT_CERTIFICATIONS")
                    .actionUrl("#profile")
                    .tab("certifications")
                    .potentialPoints(config.getCertifications())
                    .build());
        }

        // 10. Professional Links (e.g. 5%)
        boolean hasLinks = profileOpt.map(p -> (p.getWebsiteUrl() != null && !p.getWebsiteUrl().isBlank())
                || (p.getCustomUrl() != null && !p.getCustomUrl().isBlank())).orElse(false);
        int linksScore = hasLinks ? config.getProfessionalLinks() : 0;
        boolean linksCompleted = hasLinks;
        totalEarned += linksScore;
        sections.add(SectionScore.builder()
                .key("PROFESSIONAL_LINKS")
                .name("Professional Links")
                .weight(config.getProfessionalLinks())
                .earnedScore(linksScore)
                .completed(linksCompleted)
                .description(hasLinks ? "Portfolio / profile links configured" : "LinkedIn, GitHub, or Portfolio website")
                .build());
        if (!linksCompleted) {
            missingSections.add(MissingSection.builder()
                    .key("PROFESSIONAL_LINKS")
                    .code("ADD_PROFESSIONAL_LINKS")
                    .title("Add Portfolio / GitHub Links")
                    .description("Link your GitHub profile, LinkedIn, or personal website.")
                    .priority("LOW")
                    .action("EDIT_LINKS")
                    .actionUrl("#profile")
                    .tab("overview")
                    .potentialPoints(config.getProfessionalLinks())
                    .build());
        }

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
