package com.hyrrapp.profile.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.profile.dto.*;
import com.hyrrapp.profile.entity.*;
import com.hyrrapp.profile.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileService {

    private final CandidateProfileRepository profileRepository;
    private final ProfileExperienceRepository experienceRepository;
    private final ProfileEducationRepository educationRepository;
    private final ProfileSkillRepository skillRepository;
    private final ProfileCertificationRepository certificationRepository;
    private final ProfileProjectRepository projectRepository;
    private final ProfileJobPreferenceRepository jobPreferenceRepository;
    private final ProfileAuditEventRepository auditEventRepository;

    @Transactional(readOnly = true)
    public FullProfileDto getFullProfile(Long userId) {
        CandidateProfile profile = profileRepository.findByUserId(userId)
                .orElseGet(() -> createDefaultProfile(userId, "Candidate", "User"));

        return buildFullProfileDto(profile);
    }

    @Transactional(readOnly = true)
    public FullProfileDto getPublicProfile(Long targetUserId, Long requestingUserId) {
        CandidateProfile profile = profileRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user ID: " + targetUserId));

        if (!Boolean.TRUE.equals(profile.getPublicVisibility()) && !targetUserId.equals(requestingUserId)) {
            throw new UnauthorizedException("This profile is private and cannot be viewed by other users");
        }

        return buildFullProfileDto(profile);
    }

    @Transactional
    public FullProfileDto updateHeaderIntro(Long userId, ProfileRequests.HeaderIntroRequest req) {
        CandidateProfile profile = profileRepository.findByUserId(userId)
                .orElseGet(() -> CandidateProfile.builder().userId(userId).build());

        profile.setFirstName(req.getFirstName().trim());
        profile.setLastName(req.getLastName().trim());
        profile.setAdditionalName(req.getAdditionalName());
        profile.setPronouns(req.getPronouns());
        profile.setHeadline(req.getHeadline());
        profile.setCurrentPosition(req.getCurrentPosition());
        profile.setIndustry(req.getIndustry());
        profile.setCountry(req.getCountry().trim());
        profile.setState(req.getState().trim());
        profile.setCity(req.getCity().trim());

        CandidateProfile saved = profileRepository.save(profile);
        recordAudit(userId, "HEADER_INTRO_UPDATE", "Updated header introductory details", "USER");

        return buildFullProfileDto(saved);
    }

    @Transactional
    public FullProfileDto updateAbout(Long userId, ProfileRequests.AboutRequest req) {
        CandidateProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user ID: " + userId));

        profile.setAboutSummary(req.getAboutSummary());
        CandidateProfile saved = profileRepository.save(profile);
        recordAudit(userId, "ABOUT_UPDATE", "Updated about summary", "USER");

        return buildFullProfileDto(saved);
    }

    @Transactional
    public FullProfileDto updateContactInfo(Long userId, ProfileRequests.ContactInfoRequest req) {
        CandidateProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user ID: " + userId));

        profile.setPhone(req.getPhone());
        profile.setPhoneType(req.getPhoneType());
        profile.setAddress(req.getAddress());
        profile.setBirthdayMonth(req.getBirthdayMonth());
        profile.setBirthdayDay(req.getBirthdayDay());
        profile.setWebsiteUrl(req.getWebsiteUrl());
        profile.setWebsiteType(req.getWebsiteType());
        profile.setInstantMessaging(req.getInstantMessaging());

        CandidateProfile saved = profileRepository.save(profile);
        recordAudit(userId, "CONTACT_INFO_UPDATE", "Updated contact information", "USER");

        return buildFullProfileDto(saved);
    }

    @Transactional
    public FullProfileDto updateVisibility(Long userId, Boolean publicVisibility) {
        CandidateProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile not found for user ID: " + userId));

        profile.setPublicVisibility(publicVisibility);
        CandidateProfile saved = profileRepository.save(profile);
        recordAudit(userId, "VISIBILITY_CHANGE", "Updated profile visibility to: " + publicVisibility, "USER");

        return buildFullProfileDto(saved);
    }

    // --- Experience Management ---

    @Transactional(readOnly = true)
    public List<ExperienceDto> getExperiences(Long userId) {
        return experienceRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(this::mapExperience)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ExperienceDto getExperienceById(Long userId, Long expId) {
        ProfileExperience exp = experienceRepository.findByIdAndUserId(expId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience not found with ID: " + expId));
        return mapExperience(exp);
    }

    @Transactional
    public ExperienceDto saveExperience(Long userId, ExperienceDto dto) {
        ProfileExperience entity;
        if (dto.getId() != null) {
            entity = experienceRepository.findByIdAndUserId(dto.getId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Experience record not found: " + dto.getId()));
        } else {
            entity = ProfileExperience.builder().userId(userId).build();
        }

        entity.setTitle(dto.getTitle().trim());
        entity.setCompanyName(dto.getCompanyName().trim());
        entity.setEmploymentType(dto.getEmploymentType());
        entity.setLocation(dto.getLocation());
        entity.setLocationType(dto.getLocationType());
        entity.setCurrentlyWorking(Boolean.TRUE.equals(dto.getCurrentlyWorking()));
        entity.setStartMonth(dto.getStartMonth());
        entity.setStartYear(dto.getStartYear());
        entity.setEndMonth(dto.getEndMonth());
        entity.setEndYear(dto.getEndYear());
        entity.setDescription(dto.getDescription());
        entity.setSkills(dto.getSkills());

        ProfileExperience saved = experienceRepository.save(entity);
        recordAudit(userId, "EXPERIENCE_SAVED", "Saved experience at " + saved.getCompanyName(), "USER");
        return mapExperience(saved);
    }

    @Transactional
    public void deleteExperience(Long userId, Long expId) {
        ProfileExperience exp = experienceRepository.findByIdAndUserId(expId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Experience record not found: " + expId));
        experienceRepository.delete(exp);
        recordAudit(userId, "EXPERIENCE_DELETED", "Deleted experience ID: " + expId, "USER");
    }

    // --- Education Management ---

    @Transactional(readOnly = true)
    public List<EducationDto> getEducations(Long userId) {
        return educationRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(this::mapEducation)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public EducationDto getEducationById(Long userId, Long eduId) {
        ProfileEducation edu = educationRepository.findByIdAndUserId(eduId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Education not found with ID: " + eduId));
        return mapEducation(edu);
    }

    @Transactional
    public EducationDto saveEducation(Long userId, EducationDto dto) {
        ProfileEducation entity;
        if (dto.getId() != null) {
            entity = educationRepository.findByIdAndUserId(dto.getId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Education record not found: " + dto.getId()));
        } else {
            entity = ProfileEducation.builder().userId(userId).build();
        }

        entity.setSchool(dto.getSchool().trim());
        entity.setDegree(dto.getDegree());
        entity.setFieldOfStudy(dto.getFieldOfStudy());
        entity.setStartYear(dto.getStartYear());
        entity.setEndYear(dto.getEndYear());
        entity.setGrade(dto.getGrade());
        entity.setActivities(dto.getActivities());
        entity.setDescription(dto.getDescription());

        ProfileEducation saved = educationRepository.save(entity);
        recordAudit(userId, "EDUCATION_SAVED", "Saved education at " + saved.getSchool(), "USER");
        return mapEducation(saved);
    }

    @Transactional
    public void deleteEducation(Long userId, Long eduId) {
        ProfileEducation edu = educationRepository.findByIdAndUserId(eduId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Education record not found: " + eduId));
        educationRepository.delete(edu);
        recordAudit(userId, "EDUCATION_DELETED", "Deleted education ID: " + eduId, "USER");
    }

    // --- Skills Management ---

    @Transactional(readOnly = true)
    public List<SkillDto> getSkills(Long userId) {
        return skillRepository.findByUserIdOrderByPrimaryDescSkillNameAsc(userId).stream()
                .map(this::mapSkill)
                .collect(Collectors.toList());
    }

    @Transactional
    public SkillDto saveSkill(Long userId, SkillDto dto) {
        String skillName = dto.getSkillName().trim();
        Optional<ProfileSkill> existing = skillRepository.findByUserIdAndSkillNameIgnoreCase(userId, skillName);

        ProfileSkill entity;
        if (existing.isPresent()) {
            entity = existing.get();
        } else {
            entity = ProfileSkill.builder()
                    .userId(userId)
                    .skillName(skillName)
                    .build();
        }

        if (dto.getPrimary() != null) entity.setPrimary(dto.getPrimary());
        if (dto.getProficiencyLevel() != null) entity.setProficiencyLevel(dto.getProficiencyLevel());
        if (dto.getYearsOfExperience() != null) entity.setYearsOfExperience(dto.getYearsOfExperience());
        if (dto.getVerifiedStatus() != null) entity.setVerifiedStatus(dto.getVerifiedStatus());

        ProfileSkill saved = skillRepository.save(entity);
        recordAudit(userId, "SKILL_SAVED", "Saved skill: " + skillName, "USER");
        return mapSkill(saved);
    }

    @Transactional
    public void deleteSkill(Long userId, Long skillId) {
        ProfileSkill skill = skillRepository.findByIdAndUserId(skillId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill record not found: " + skillId));
        skillRepository.delete(skill);
        recordAudit(userId, "SKILL_DELETED", "Deleted skill ID: " + skillId, "USER");
    }

    // --- Preferences Management ---

    @Transactional(readOnly = true)
    public JobPreferenceDto getJobPreferences(Long userId) {
        ProfileJobPreference pref = jobPreferenceRepository.findByUserId(userId)
                .orElseGet(() -> ProfileJobPreference.builder().userId(userId).build());
        return mapJobPreference(pref);
    }

    @Transactional
    public JobPreferenceDto updatePreferences(Long userId, ProfileRequests.PreferencesRequest req) {
        ProfileJobPreference pref = jobPreferenceRepository.findByUserId(userId)
                .orElseGet(() -> ProfileJobPreference.builder().userId(userId).build());

        if (req.getJobCategory() != null) pref.setJobCategory(req.getJobCategory());
        if (req.getDesiredJobTitles() != null) pref.setDesiredJobTitles(String.join(",", req.getDesiredJobTitles()));
        if (req.getWorkModes() != null) pref.setWorkModes(String.join(",", req.getWorkModes()));
        if (req.getPreferredLocations() != null) pref.setPreferredLocations(String.join(",", req.getPreferredLocations()));
        if (req.getEmploymentTypes() != null) pref.setEmploymentTypes(String.join(",", req.getEmploymentTypes()));
        if (req.getSalaryMin() != null) pref.setSalaryMin(req.getSalaryMin());
        if (req.getSalaryMax() != null) pref.setSalaryMax(req.getSalaryMax());
        if (req.getSalaryCurrency() != null) pref.setSalaryCurrency(req.getSalaryCurrency());
        if (req.getPreferNotToSpecifySalary() != null) pref.setPreferNotToSpecifySalary(req.getPreferNotToSpecifySalary());
        if (req.getNoticePeriod() != null) pref.setNoticePeriod(req.getNoticePeriod());
        if (req.getExpectedSalary() != null) pref.setExpectedSalary(req.getExpectedSalary());
        if (req.getStartDate() != null) pref.setStartDate(req.getStartDate());
        if (req.getVisibility() != null) pref.setVisibility(req.getVisibility());
        if (req.getCareerObjective() != null) pref.setCareerObjective(req.getCareerObjective());
        if (req.getTargetIndustry() != null) pref.setTargetIndustry(req.getTargetIndustry());
        if (req.getPreferredSeniority() != null) pref.setPreferredSeniority(req.getPreferredSeniority());
        if (req.getWillingToRelocate() != null) pref.setWillingToRelocate(req.getWillingToRelocate());
        if (req.getWorkAuthorization() != null) pref.setWorkAuthorization(req.getWorkAuthorization());
        if (req.getCompensationPeriod() != null) pref.setCompensationPeriod(req.getCompensationPeriod());
        if (req.getRecruiterAvailability() != null) pref.setRecruiterAvailability(req.getRecruiterAvailability());
        if (req.getPreferredContactMethod() != null) pref.setPreferredContactMethod(req.getPreferredContactMethod());
        if (req.getAvailableTimeWindow() != null) pref.setAvailableTimeWindow(req.getAvailableTimeWindow());
        if (req.getTimeZone() != null) pref.setTimeZone(req.getTimeZone());
        if (req.getContactPhone() != null) pref.setContactPhone(req.getContactPhone());
        if (req.getAvailabilityNotes() != null) pref.setAvailabilityNotes(req.getAvailabilityNotes());

        ProfileJobPreference saved = jobPreferenceRepository.save(pref);
        recordAudit(userId, "PREFERENCES_UPDATE", "Updated candidate job preferences", "USER");
        return mapJobPreference(saved);
    }

    // --- Profile Completeness Guidance ---

    @Transactional(readOnly = true)
    public ProfileCompletionDto calculateCompletion(Long userId) {
        CandidateProfile profile = profileRepository.findByUserId(userId).orElse(null);
        List<ProfileExperience> experiences = experienceRepository.findByUserIdOrderByStartYearDesc(userId);
        List<ProfileEducation> educations = educationRepository.findByUserIdOrderByStartYearDesc(userId);
        List<ProfileSkill> skills = skillRepository.findByUserIdOrderByPrimaryDescSkillNameAsc(userId);
        ProfileJobPreference pref = jobPreferenceRepository.findByUserId(userId).orElse(null);

        int score = 0;
        List<String> completed = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        if (profile != null && profile.getFirstName() != null && profile.getLastName() != null && profile.getCity() != null) {
            score += 20;
            completed.add("Introductory Details");
        } else {
            missing.add("Introductory Details");
        }

        if (profile != null && profile.getAboutSummary() != null && !profile.getAboutSummary().isBlank()) {
            score += 15;
            completed.add("About Summary");
        } else {
            missing.add("About Summary");
        }

        if (!experiences.isEmpty()) {
            score += 20;
            completed.add("Work Experience");
        } else {
            missing.add("Work Experience");
        }

        if (!educations.isEmpty()) {
            score += 15;
            completed.add("Education");
        } else {
            missing.add("Education");
        }

        if (!skills.isEmpty()) {
            score += 15;
            completed.add("Skills");
        } else {
            missing.add("Skills");
        }

        if (pref != null && pref.getJobCategory() != null) {
            score += 15;
            completed.add("Career & Job Preferences");
        } else {
            missing.add("Career & Job Preferences");
        }

        String nextAction = missing.isEmpty() ? "Profile complete! Apply to top job opportunities." :
                "Add your " + missing.get(0) + " to boost your profile score.";

        return ProfileCompletionDto.builder()
                .userId(userId)
                .completionPercentage(score)
                .completedSections(completed)
                .missingSections(missing)
                .nextRecommendedAction(nextAction)
                .build();
    }

    // --- S2S Initialization ---

    @Transactional
    public CandidateProfile initProfileForUser(Long userId, String firstName, String lastName, String country, String state, String city) {
        return profileRepository.findByUserId(userId).orElseGet(() -> {
            CandidateProfile profile = CandidateProfile.builder()
                    .userId(userId)
                    .firstName(firstName != null ? firstName : "Candidate")
                    .lastName(lastName != null ? lastName : "User")
                    .country(country != null ? country : "India")
                    .state(state != null ? state : "State")
                    .city(city != null ? city : "City")
                    .currentStatus("ACTIVELY_LOOKING")
                    .publicVisibility(true)
                    .build();
            CandidateProfile saved = profileRepository.save(profile);
            recordAudit(userId, "PROFILE_INIT", "Initialized new candidate profile", "IDENTITY_SERVICE");
            return saved;
        });
    }

    // --- Helper Mappers ---

    private CandidateProfile createDefaultProfile(Long userId, String firstName, String lastName) {
        return CandidateProfile.builder()
                .userId(userId)
                .firstName(firstName)
                .lastName(lastName)
                .country("India")
                .state("Telangana")
                .city("Hyderabad")
                .currentStatus("ACTIVELY_LOOKING")
                .publicVisibility(true)
                .build();
    }

    private FullProfileDto buildFullProfileDto(CandidateProfile profile) {
        Long userId = profile.getUserId();
        List<ExperienceDto> experiences = experienceRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(this::mapExperience).collect(Collectors.toList());
        List<EducationDto> educations = educationRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(this::mapEducation).collect(Collectors.toList());
        List<SkillDto> skills = skillRepository.findByUserIdOrderByPrimaryDescSkillNameAsc(userId).stream()
                .map(this::mapSkill).collect(Collectors.toList());
        List<CertificationDto> certs = certificationRepository.findByUserIdOrderByIssueYearDesc(userId).stream()
                .map(this::mapCertification).collect(Collectors.toList());
        List<ProjectDto> projects = projectRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .map(this::mapProject).collect(Collectors.toList());
        JobPreferenceDto prefDto = jobPreferenceRepository.findByUserId(userId)
                .map(this::mapJobPreference).orElse(null);

        ProfileCompletionDto comp = calculateCompletion(userId);

        return FullProfileDto.builder()
                .userId(userId)
                .fullName(profile.getFirstName() + " " + profile.getLastName())
                .firstName(profile.getFirstName())
                .lastName(profile.getLastName())
                .additionalName(profile.getAdditionalName())
                .pronouns(profile.getPronouns())
                .headline(profile.getHeadline())
                .industry(profile.getIndustry())
                .currentPosition(profile.getCurrentPosition())
                .country(profile.getCountry())
                .state(profile.getState())
                .city(profile.getCity())
                .phone(profile.getPhone())
                .phoneType(profile.getPhoneType())
                .profilePhotoUrl(profile.getProfilePhotoUrl())
                .coverPhotoUrl(profile.getCoverPhotoUrl())
                .aboutSummary(profile.getAboutSummary())
                .customUrl(profile.getCustomUrl())
                .publicVisibility(profile.getPublicVisibility())
                .shareUpdates(profile.getShareUpdates())
                .recruiterSignal(profile.getRecruiterSignal())
                .websiteUrl(profile.getWebsiteUrl())
                .websiteType(profile.getWebsiteType())
                .instantMessaging(profile.getInstantMessaging())
                .birthdayMonth(profile.getBirthdayMonth())
                .birthdayDay(profile.getBirthdayDay())
                .address(profile.getAddress())
                .experiences(experiences)
                .educations(educations)
                .skills(skills)
                .certifications(certs)
                .projects(projects)
                .jobPreferences(prefDto)
                .profileCompletionPercentage(comp.getCompletionPercentage())
                .incompleteSections(comp.getMissingSections())
                .build();
    }

    private ExperienceDto mapExperience(ProfileExperience e) {
        return ExperienceDto.builder()
                .id(e.getId())
                .title(e.getTitle())
                .companyName(e.getCompanyName())
                .employmentType(e.getEmploymentType())
                .location(e.getLocation())
                .locationType(e.getLocationType())
                .currentlyWorking(e.getCurrentlyWorking())
                .startMonth(e.getStartMonth())
                .startYear(e.getStartYear())
                .endMonth(e.getEndMonth())
                .endYear(e.getEndYear())
                .description(e.getDescription())
                .skills(e.getSkills())
                .build();
    }

    private EducationDto mapEducation(ProfileEducation e) {
        return EducationDto.builder()
                .id(e.getId())
                .school(e.getSchool())
                .degree(e.getDegree())
                .fieldOfStudy(e.getFieldOfStudy())
                .startYear(e.getStartYear())
                .endYear(e.getEndYear())
                .grade(e.getGrade())
                .activities(e.getActivities())
                .description(e.getDescription())
                .build();
    }

    private SkillDto mapSkill(ProfileSkill s) {
        return SkillDto.builder()
                .id(s.getId())
                .skillName(s.getSkillName())
                .primary(s.getPrimary())
                .proficiencyLevel(s.getProficiencyLevel())
                .yearsOfExperience(s.getYearsOfExperience())
                .verifiedStatus(s.getVerifiedStatus())
                .build();
    }

    private CertificationDto mapCertification(ProfileCertification c) {
        return CertificationDto.builder()
                .id(c.getId())
                .name(c.getName())
                .issuingOrganization(c.getIssuingOrganization())
                .issueMonth(c.getIssueMonth())
                .issueYear(c.getIssueYear())
                .expirationMonth(c.getExpirationMonth())
                .expirationYear(c.getExpirationYear())
                .credentialId(c.getCredentialId())
                .credentialUrl(c.getCredentialUrl())
                .build();
    }

    private ProjectDto mapProject(ProfileProject p) {
        return ProjectDto.builder()
                .id(p.getId())
                .title(p.getTitle())
                .description(p.getDescription())
                .projectUrl(p.getProjectUrl())
                .startMonth(p.getStartMonth())
                .startYear(p.getStartYear())
                .endMonth(p.getEndMonth())
                .endYear(p.getEndYear())
                .currentlyWorking(p.getCurrentlyWorking())
                .skills(p.getSkills())
                .build();
    }

    private JobPreferenceDto mapJobPreference(ProfileJobPreference p) {
        Set<String> titles = p.getDesiredJobTitles() != null && !p.getDesiredJobTitles().isBlank() ?
                Set.of(p.getDesiredJobTitles().split(",")) : Collections.emptySet();
        Set<String> modes = p.getWorkModes() != null && !p.getWorkModes().isBlank() ?
                Set.of(p.getWorkModes().split(",")) : Collections.emptySet();
        Set<String> locations = p.getPreferredLocations() != null && !p.getPreferredLocations().isBlank() ?
                Set.of(p.getPreferredLocations().split(",")) : Collections.emptySet();
        Set<String> empTypes = p.getEmploymentTypes() != null && !p.getEmploymentTypes().isBlank() ?
                Set.of(p.getEmploymentTypes().split(",")) : Collections.emptySet();

        return JobPreferenceDto.builder()
                .id(p.getId())
                .userId(p.getUserId())
                .jobCategory(p.getJobCategory())
                .desiredJobTitles(titles)
                .workModes(modes)
                .preferredLocations(locations)
                .employmentTypes(empTypes)
                .salaryMin(p.getSalaryMin())
                .salaryMax(p.getSalaryMax())
                .salaryCurrency(p.getSalaryCurrency())
                .preferNotToSpecifySalary(p.getPreferNotToSpecifySalary())
                .noticePeriod(p.getNoticePeriod())
                .expectedSalary(p.getExpectedSalary())
                .startDate(p.getStartDate())
                .visibility(p.getVisibility())
                .careerObjective(p.getCareerObjective())
                .targetIndustry(p.getTargetIndustry())
                .preferredSeniority(p.getPreferredSeniority())
                .willingToRelocate(p.getWillingToRelocate())
                .workAuthorization(p.getWorkAuthorization())
                .compensationPeriod(p.getCompensationPeriod())
                .recruiterAvailability(p.getRecruiterAvailability())
                .preferredContactMethod(p.getPreferredContactMethod())
                .availableTimeWindow(p.getAvailableTimeWindow())
                .timeZone(p.getTimeZone())
                .contactPhone(p.getContactPhone())
                .availabilityNotes(p.getAvailabilityNotes())
                .build();
    }

    private void recordAudit(Long userId, String eventType, String action, String initiatedBy) {
        try {
            ProfileAuditEvent event = ProfileAuditEvent.builder()
                    .userId(userId)
                    .eventType(eventType)
                    .actionDescription(action)
                    .initiatedBy(initiatedBy)
                    .timestamp(LocalDateTime.now())
                    .build();
            auditEventRepository.save(event);
        } catch (Exception ex) {
            log.warn("Failed to record profile audit event: {}", ex.getMessage());
        }
    }
}
