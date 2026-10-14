package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.dto.profile.ProfileRequests;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.user.service.ProfileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileServiceImpl implements ProfileService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserEducationRepository educationRepository;
    private final UserExperienceRepository experienceRepository;
    private final UserCertificationRepository certificationRepository;
    private final UserProjectRepository projectRepository;
    private final UserSkillRepository skillRepository;
    private final SkillRepository globalSkillRepository;
    private final UserVolunteerRepository volunteerRepository;
    private final UserHonorRepository honorRepository;
    private final UserPublicationRepository publicationRepository;
    private final UserPatentRepository patentRepository;
    private final UserTestScoreRepository testScoreRepository;
    private final UserCourseRepository courseRepository;
    private final UserOrganizationRepository organizationRepository;
    private final UserCauseRepository causeRepository;
    private final UserCareerBreakRepository careerBreakRepository;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;
    private final com.hyrrapp.modules.follow.service.ProfileIdentityService profileIdentityService;

    private void notifyProfileUpdate(User user, String sectionName) {
        if (user == null || notificationService == null) return;
        try {
            notificationService.createNotification(
                    com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                            .userId(user.getId())
                            .type(com.hyrrapp.modules.notification.entity.NotificationType.GENERAL)
                            .title("Profile " + sectionName + " Updated")
                            .message("Your candidate profile section (" + sectionName + ") was updated successfully. Top recruiters actively view updated profiles.")
                            .relatedResourceType(com.hyrrapp.modules.notification.entity.RelatedResourceType.GENERAL)
                            .relatedResourceId(user.getId())
                            .build()
            );
        } catch (Exception ex) {
            log.warn("Failed to create profile update notification: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional
    public FullProfileResponse getFullProfile(String email) {
        User user = findUserByEmail(email);
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> createDefaultProfile(user));

        return buildFullProfileResponse(user, profile);
    }

    @Override
    @Transactional
    public FullProfileResponse getFullProfileByUserId(Long userId) {
        return getFullProfileByUserId(userId, null);
    }

    @Override
    @Transactional
    public FullProfileResponse getFullProfileByUserId(Long userId, com.hyrrapp.modules.auth.security.UserPrincipal viewerPrincipal) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> createDefaultProfile(user));

        FullProfileResponse response = buildFullProfileResponse(user, profile);

        // Enrich with Follow & Network context (Module 04)
        boolean isEligible = profileIdentityService.isProfileEligible(com.hyrrapp.modules.follow.domain.ProfileType.USER, userId);
        boolean isSelf = viewerPrincipal != null && viewerPrincipal.getId() != null && viewerPrincipal.getId().equals(userId);
        var followStatus = profileIdentityService.resolveViewerStatus(viewerPrincipal, com.hyrrapp.modules.follow.domain.ProfileType.USER, userId);

        response.setProfileType("USER");
        response.setFollowEligible(isEligible && !isSelf);
        response.setIsFollowing(followStatus.isFollowing());
        response.setFollowerCount(followStatus.getFollowerCount());
        response.setFollowingCount(followStatus.getFollowingCount());

        return response;
    }

    @Override
    @Transactional
    public FullProfileResponse updateHeaderIntro(String email, ProfileRequests.HeaderIntroRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getFirstName() != null) {
            profile.setFirstName(request.getFirstName());
            user.setFirstName(request.getFirstName());
        }
        if (request.getLastName() != null) {
            profile.setLastName(request.getLastName());
            user.setLastName(request.getLastName());
        }
        if (request.getAdditionalName() != null) profile.setAdditionalName(request.getAdditionalName());
        if (request.getPronouns() != null) profile.setPronouns(request.getPronouns());
        if (request.getHeadline() != null) {
            profile.setHeadline(request.getHeadline());
            user.setTitle(request.getHeadline());
        }
        if (request.getCurrentPosition() != null) profile.setCurrentPosition(request.getCurrentPosition());
        if (request.getIndustry() != null) profile.setIndustry(request.getIndustry());
        if (request.getCountry() != null) profile.setCountry(request.getCountry());
        if (request.getState() != null) profile.setState(request.getState());
        if (request.getCity() != null) {
            profile.setCity(request.getCity());
            user.setWorkLocation(request.getCity());
        }

        userRepository.save(user);
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Header & Intro");

        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateAbout(String email, ProfileRequests.AboutRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getAboutSummary() != null) {
            profile.setAboutSummary(request.getAboutSummary());
            user.setBio(request.getAboutSummary());
        }

        userRepository.save(user);
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "About Summary");

        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateContactInfo(String email, ProfileRequests.ContactInfoRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getPhone() != null) {
            profile.setPhone(request.getPhone());
            user.setPhone(request.getPhone());
        }
        if (request.getPhoneType() != null) profile.setPhoneType(request.getPhoneType());
        if (request.getWebsiteUrl() != null) profile.setWebsiteUrl(request.getWebsiteUrl());
        if (request.getWebsiteType() != null) profile.setWebsiteType(request.getWebsiteType());
        if (request.getInstantMessaging() != null) profile.setInstantMessaging(request.getInstantMessaging());
        if (request.getBirthdayMonth() != null) profile.setBirthdayMonth(request.getBirthdayMonth());
        if (request.getBirthdayDay() != null) profile.setBirthdayDay(request.getBirthdayDay());

        userRepository.save(user);
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Contact Info");

        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updatePreferences(String email, ProfileRequests.PreferencesRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getPublicVisibility() != null) profile.setPublicVisibility(request.getPublicVisibility());
        if (request.getShareUpdates() != null) profile.setShareUpdates(request.getShareUpdates());
        if (request.getRecruiterSignal() != null) profile.setRecruiterSignal(request.getRecruiterSignal());

        userProfileRepository.save(profile);
        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateCustomUrl(String email, ProfileRequests.CustomUrlRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getCustomUrl() != null) profile.setCustomUrl(request.getCustomUrl());

        userProfileRepository.save(profile);
        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateCauses(String email, List<String> causes) {
        User user = findUserByEmail(email);
        causeRepository.deleteByUserId(user.getId());

        if (causes != null && !causes.isEmpty()) {
            List<UserCause> causeEntities = causes.stream()
                    .map(c -> UserCause.builder().user(user).causeName(c).build())
                    .collect(Collectors.toList());
            causeRepository.saveAll(causeEntities);
        }

        notifyProfileUpdate(user, "Causes & Interests");
        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateProfilePhoto(String email, String photoUrl) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);
        profile.setProfilePhotoUrl(photoUrl);
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Profile Photo");
        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateCoverPhoto(String email, String coverPhotoUrl) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);
        profile.setCoverPhotoUrl(coverPhotoUrl);
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Cover Photo");
        return getFullProfile(email);
    }

    // --- SECTION CRUD: EXPERIENCE ---
    @Override
    @Transactional
    public FullProfileResponse.ExperienceDTO saveExperience(String email, FullProfileResponse.ExperienceDTO dto) {
        User user = findUserByEmail(email);
        UserExperience entity;

        if (dto.getId() != null) {
            entity = experienceRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserExperience", "id", dto.getId()));
        } else {
            entity = new UserExperience();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle());
        entity.setEmploymentType(dto.getEmploymentType());
        entity.setCompanyName(dto.getCompanyName());
        entity.setLocation(dto.getLocation());
        entity.setLocationType(dto.getLocationType());
        entity.setCurrentlyWorking(Boolean.TRUE.equals(dto.getCurrentlyWorking()));
        entity.setStartMonth(dto.getStartMonth());
        entity.setStartYear(dto.getStartYear());
        entity.setEndMonth(dto.getEndMonth());
        entity.setEndYear(dto.getEndYear());
        entity.setDescription(dto.getDescription());
        entity.setSkills(dto.getSkills());

        UserExperience saved = experienceRepository.save(entity);
        notifyProfileUpdate(user, "Work Experience");
        return mapToExperienceDTO(saved);
    }

    @Override
    @Transactional
    public void deleteExperience(String email, Long id) {
        experienceRepository.deleteById(id);
    }

    // --- SECTION CRUD: EDUCATION ---
    @Override
    @Transactional
    public FullProfileResponse.EducationDTO saveEducation(String email, FullProfileResponse.EducationDTO dto) {
        User user = findUserByEmail(email);
        UserEducation entity;

        if (dto.getId() != null) {
            entity = educationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserEducation", "id", dto.getId()));
        } else {
            entity = new UserEducation();
            entity.setUser(user);
        }

        entity.setSchool(dto.getSchool());
        entity.setDegree(dto.getDegree());
        entity.setFieldOfStudy(dto.getFieldOfStudy());
        entity.setStartYear(dto.getStartYear());
        entity.setEndYear(dto.getEndYear());
        entity.setGrade(dto.getGrade());
        entity.setActivities(dto.getActivities());
        entity.setDescription(dto.getDescription());

        UserEducation saved = educationRepository.save(entity);
        notifyProfileUpdate(user, "Education");
        return mapToEducationDTO(saved);
    }

    @Override
    @Transactional
    public void deleteEducation(String email, Long id) {
        educationRepository.deleteById(id);
    }

    // --- SECTION CRUD: CERTIFICATION ---
    @Override
    @Transactional
    public FullProfileResponse.CertificationDTO saveCertification(String email, FullProfileResponse.CertificationDTO dto) {
        User user = findUserByEmail(email);
        UserCertification entity;

        if (dto.getId() != null) {
            entity = certificationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserCertification", "id", dto.getId()));
        } else {
            entity = new UserCertification();
            entity.setUser(user);
        }

        entity.setName(dto.getName());
        entity.setIssuingOrganization(dto.getIssuingOrganization());
        entity.setIssueMonth(dto.getIssueMonth());
        entity.setIssueYear(dto.getIssueYear());
        entity.setExpirationMonth(dto.getExpirationMonth());
        entity.setExpirationYear(dto.getExpirationYear());
        entity.setCredentialId(dto.getCredentialId());
        entity.setCredentialUrl(dto.getCredentialUrl());

        UserCertification saved = certificationRepository.save(entity);
        notifyProfileUpdate(user, "License & Certification");
        return mapToCertificationDTO(saved);
    }

    @Override
    @Transactional
    public void deleteCertification(String email, Long id) {
        certificationRepository.deleteById(id);
    }

    // --- SECTION CRUD: PROJECT ---
    @Override
    @Transactional
    public FullProfileResponse.ProjectDTO saveProject(String email, FullProfileResponse.ProjectDTO dto) {
        User user = findUserByEmail(email);
        UserProject entity;

        if (dto.getId() != null) {
            entity = projectRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserProject", "id", dto.getId()));
        } else {
            entity = new UserProject();
            entity.setUser(user);
        }

        entity.setName(dto.getName());
        entity.setCurrentlyWorking(Boolean.TRUE.equals(dto.getCurrentlyWorking()));
        entity.setStartMonth(dto.getStartMonth());
        entity.setStartYear(dto.getStartYear());
        entity.setEndMonth(dto.getEndMonth());
        entity.setEndYear(dto.getEndYear());
        entity.setAssociatedWith(dto.getAssociatedWith());
        entity.setProjectUrl(dto.getProjectUrl());
        entity.setDescription(dto.getDescription());
        entity.setSkills(dto.getSkills());

        UserProject saved = projectRepository.save(entity);
        notifyProfileUpdate(user, "Project");
        return mapToProjectDTO(saved);
    }

    @Override
    @Transactional
    public void deleteProject(String email, Long id) {
        projectRepository.deleteById(id);
    }

    // --- SECTION CRUD: SKILL ---
    @Override
    @Transactional
    public FullProfileResponse.SkillDTO saveSkill(String email, FullProfileResponse.SkillDTO dto) {
        User user = findUserByEmail(email);

        if (dto.getSkillName() == null || dto.getSkillName().isBlank()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Skill name cannot be empty");
        }

        String sName = dto.getSkillName().trim();
        Skill globalSkill = globalSkillRepository.findByNameIgnoreCase(sName)
                .orElseGet(() -> globalSkillRepository.save(Skill.builder().name(sName).category(dto.getCategory() != null ? dto.getCategory() : "Technical").build()));

        UserSkill entity = null;
        if (dto.getId() != null) {
            entity = skillRepository.findById(dto.getId()).orElse(null);
        }

        if (entity == null) {
            // Check if user already has this skill to avoid uk_user_skills_user_skill constraint violation
            entity = skillRepository.findByUserIdAndSkillId(user.getId(), globalSkill.getId())
                    .orElseGet(() -> {
                        UserSkill newSkill = new UserSkill();
                        newSkill.setUser(user);
                        return newSkill;
                    });
        }

        entity.setSkill(globalSkill);
        entity.setPrimary(true);

        UserSkill saved = skillRepository.save(entity);
        notifyProfileUpdate(user, "Skill");
        return FullProfileResponse.SkillDTO.builder()
                .id(saved.getId())
                .skillName(saved.getSkill() != null ? saved.getSkill().getName() : sName)
                .category(saved.getSkill() != null ? saved.getSkill().getCategory() : "Technical")
                .proficiency(5)
                .build();
    }

    @Override
    @Transactional
    public void deleteSkill(String email, Long id) {
        skillRepository.deleteById(id);
    }

    // --- SECTION CRUD: VOLUNTEER ---
    @Override
    @Transactional
    public FullProfileResponse.VolunteerDTO saveVolunteer(String email, FullProfileResponse.VolunteerDTO dto) {
        User user = findUserByEmail(email);
        UserVolunteer entity;

        if (dto.getId() != null) {
            entity = volunteerRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserVolunteer", "id", dto.getId()));
        } else {
            entity = new UserVolunteer();
            entity.setUser(user);
        }

        entity.setOrganization(dto.getOrganization());
        entity.setRole(dto.getRole());
        entity.setCause(dto.getCause());
        entity.setCurrentlyVolunteering(Boolean.TRUE.equals(dto.getCurrentlyVolunteering()));
        entity.setStartMonth(dto.getStartMonth());
        entity.setStartYear(dto.getStartYear());
        entity.setEndMonth(dto.getEndMonth());
        entity.setEndYear(dto.getEndYear());
        entity.setDescription(dto.getDescription());

        UserVolunteer saved = volunteerRepository.save(entity);
        notifyProfileUpdate(user, "Volunteer Experience");
        return mapToVolunteerDTO(saved);
    }

    @Override
    @Transactional
    public void deleteVolunteer(String email, Long id) {
        volunteerRepository.deleteById(id);
    }

    // --- SECTION CRUD: HONOR ---
    @Override
    @Transactional
    public FullProfileResponse.HonorDTO saveHonor(String email, FullProfileResponse.HonorDTO dto) {
        User user = findUserByEmail(email);
        UserHonor entity;

        if (dto.getId() != null) {
            entity = honorRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserHonor", "id", dto.getId()));
        } else {
            entity = new UserHonor();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle());
        entity.setIssuer(dto.getIssuer());
        entity.setIssueDate(dto.getIssueDate());
        entity.setAssociatedWith(dto.getAssociatedWith());
        entity.setDescription(dto.getDescription());

        UserHonor saved = honorRepository.save(entity);
        notifyProfileUpdate(user, "Honor & Award");
        return mapToHonorDTO(saved);
    }

    @Override
    @Transactional
    public void deleteHonor(String email, Long id) {
        honorRepository.deleteById(id);
    }

    // --- SECTION CRUD: PUBLICATION ---
    @Override
    @Transactional
    public FullProfileResponse.PublicationDTO savePublication(String email, FullProfileResponse.PublicationDTO dto) {
        User user = findUserByEmail(email);
        UserPublication entity;

        if (dto.getId() != null) {
            entity = publicationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserPublication", "id", dto.getId()));
        } else {
            entity = new UserPublication();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle());
        entity.setPublisher(dto.getPublisher());
        entity.setPublicationDate(dto.getPublicationDate());
        entity.setAuthors(dto.getAuthors());
        entity.setPublicationUrl(dto.getPublicationUrl());
        entity.setDescription(dto.getDescription());

        UserPublication saved = publicationRepository.save(entity);
        notifyProfileUpdate(user, "Publication");
        return mapToPublicationDTO(saved);
    }

    @Override
    @Transactional
    public void deletePublication(String email, Long id) {
        publicationRepository.deleteById(id);
    }

    // --- SECTION CRUD: PATENT ---
    @Override
    @Transactional
    public FullProfileResponse.PatentDTO savePatent(String email, FullProfileResponse.PatentDTO dto) {
        User user = findUserByEmail(email);
        UserPatent entity;

        if (dto.getId() != null) {
            entity = patentRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserPatent", "id", dto.getId()));
        } else {
            entity = new UserPatent();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle());
        entity.setPatentOffice(dto.getPatentOffice());
        entity.setPatentNumber(dto.getPatentNumber());
        entity.setIssueDate(dto.getIssueDate());
        entity.setPatentUrl(dto.getPatentUrl());
        entity.setDescription(dto.getDescription());

        UserPatent saved = patentRepository.save(entity);
        notifyProfileUpdate(user, "Patent");
        return mapToPatentDTO(saved);
    }

    @Override
    @Transactional
    public void deletePatent(String email, Long id) {
        patentRepository.deleteById(id);
    }

    // --- SECTION CRUD: TEST SCORE ---
    @Override
    @Transactional
    public FullProfileResponse.TestScoreDTO saveTestScore(String email, FullProfileResponse.TestScoreDTO dto) {
        User user = findUserByEmail(email);
        UserTestScore entity;

        if (dto.getId() != null) {
            entity = testScoreRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserTestScore", "id", dto.getId()));
        } else {
            entity = new UserTestScore();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle());
        entity.setScore(dto.getScore());
        entity.setTestDate(dto.getTestDate());
        entity.setAssociatedWith(dto.getAssociatedWith());
        entity.setDescription(dto.getDescription());

        UserTestScore saved = testScoreRepository.save(entity);
        notifyProfileUpdate(user, "Test Score");
        return mapToTestScoreDTO(saved);
    }

    @Override
    @Transactional
    public void deleteTestScore(String email, Long id) {
        testScoreRepository.deleteById(id);
    }

    // --- SECTION CRUD: COURSE ---
    @Override
    @Transactional
    public FullProfileResponse.CourseDTO saveCourse(String email, FullProfileResponse.CourseDTO dto) {
        User user = findUserByEmail(email);
        UserCourse entity;

        if (dto.getId() != null) {
            entity = courseRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserCourse", "id", dto.getId()));
        } else {
            entity = new UserCourse();
            entity.setUser(user);
        }

        entity.setCourseName(dto.getCourseName());
        entity.setCourseNumber(dto.getCourseNumber());
        entity.setAssociatedWith(dto.getAssociatedWith());

        UserCourse saved = courseRepository.save(entity);
        notifyProfileUpdate(user, "Course");
        return mapToCourseDTO(saved);
    }

    @Override
    @Transactional
    public void deleteCourse(String email, Long id) {
        courseRepository.deleteById(id);
    }

    // --- SECTION CRUD: ORGANIZATION ---
    @Override
    @Transactional
    public FullProfileResponse.OrganizationDTO saveOrganization(String email, FullProfileResponse.OrganizationDTO dto) {
        User user = findUserByEmail(email);
        UserOrganization entity;

        if (dto.getId() != null) {
            entity = organizationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserOrganization", "id", dto.getId()));
        } else {
            entity = new UserOrganization();
            entity.setUser(user);
        }

        entity.setOrganizationName(dto.getOrganizationName());
        entity.setPositionHeld(dto.getPositionHeld());
        entity.setCurrentlyMember(Boolean.TRUE.equals(dto.getCurrentlyMember()));
        entity.setStartDate(dto.getStartDate());
        entity.setEndDate(dto.getEndDate());
        entity.setDescription(dto.getDescription());

        UserOrganization saved = organizationRepository.save(entity);
        notifyProfileUpdate(user, "Organization");
        return mapToOrganizationDTO(saved);
    }

    @Override
    @Transactional
    public void deleteOrganization(String email, Long id) {
        organizationRepository.deleteById(id);
    }

    // --- SECTION CRUD: CAREER BREAK ---
    @Override
    @Transactional
    public FullProfileResponse.CareerBreakDTO saveCareerBreak(String email, FullProfileResponse.CareerBreakDTO dto) {
        User user = findUserByEmail(email);
        UserCareerBreak entity;

        if (dto.getId() != null) {
            entity = careerBreakRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserCareerBreak", "id", dto.getId()));
        } else {
            entity = new UserCareerBreak();
            entity.setUser(user);
        }

        entity.setBreakType(dto.getBreakType());
        entity.setLocation(dto.getLocation());
        entity.setStartDate(dto.getStartDate());
        entity.setEndDate(dto.getEndDate());
        entity.setDescription(dto.getDescription());

        UserCareerBreak saved = careerBreakRepository.save(entity);
        notifyProfileUpdate(user, "Career Break");
        return mapToCareerBreakDTO(saved);
    }

    @Override
    @Transactional
    public void deleteCareerBreak(String email, Long id) {
        careerBreakRepository.deleteById(id);
    }

    // --- HELPER MAPPERS ---
    private User findUserByEmail(String email) {
        String normalized = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private UserProfile getOrCreateProfile(User user) {
        return userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> createDefaultProfile(user));
    }

    private UserProfile createDefaultProfile(User user) {
        String fName = user.getFirstName();
        String lName = user.getLastName();

        if ((fName == null || fName.isBlank() || fName.equalsIgnoreCase("Candidate")) && user.getName() != null && !user.getName().isBlank()) {
            String[] parts = user.getName().trim().split("\\s+", 2);
            fName = parts[0];
            if (parts.length > 1) {
                lName = parts[1];
            }
        }

        if (fName == null || fName.isBlank()) {
            fName = user.getEmail() != null ? user.getEmail().split("@")[0] : "Candidate";
        }
        if (lName == null) {
            lName = "";
        }

        UserProfile profile = UserProfile.builder()
                .user(user)
                .firstName(fName)
                .lastName(lName)
                .country("India")
                .state("Karnataka")
                .city("Bengaluru")
                .currentStatus(UserStatus.LOOKING_FOR_JOB)
                .headline(user.getTitle() != null && !user.getTitle().isBlank() ? user.getTitle() : "")
                .build();
        return userProfileRepository.save(profile);
    }

    private FullProfileResponse buildFullProfileResponse(User user, UserProfile profile) {
        Long userId = user.getId();

        String fName = profile.getFirstName();
        String lName = profile.getLastName();
        if ((fName == null || fName.isBlank() || fName.equalsIgnoreCase("Candidate")) && user.getName() != null && !user.getName().isBlank()) {
            String[] parts = user.getName().trim().split("\\s+", 2);
            fName = parts[0];
            if (parts.length > 1 && (lName == null || lName.isBlank())) {
                lName = parts[1];
            }
            profile.setFirstName(fName);
            profile.setLastName(lName != null ? lName : "");
            userProfileRepository.save(profile);
        }

        String computedFullName = ((fName != null ? fName : "") + " " + (lName != null ? lName : "")).trim();
        if (computedFullName.isBlank() || computedFullName.equalsIgnoreCase("Candidate")) {
            computedFullName = user.getName() != null && !user.getName().isBlank() ? user.getName() : user.getEmail();
        }

        return FullProfileResponse.builder()
                .userId(userId)
                .email(user.getEmail())
                .fullName(computedFullName)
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
                .experiences(experienceRepository.findByUserIdOrderByStartYearDesc(userId).stream().map(this::mapToExperienceDTO).collect(Collectors.toList()))
                .educations(educationRepository.findByUserIdOrderByStartYearDesc(userId).stream().map(this::mapToEducationDTO).collect(Collectors.toList()))
                .certifications(certificationRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToCertificationDTO).collect(Collectors.toList()))
                .projects(projectRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToProjectDTO).collect(Collectors.toList()))
                .skills(skillRepository.findByUserId(userId).stream().map(s -> FullProfileResponse.SkillDTO.builder().id(s.getId()).skillName(s.getSkill() != null ? s.getSkill().getName() : "Skill").category(s.getSkill() != null ? s.getSkill().getCategory() : "Technical").proficiency(5).build()).collect(Collectors.toList()))
                .volunteers(volunteerRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToVolunteerDTO).collect(Collectors.toList()))
                .honors(honorRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToHonorDTO).collect(Collectors.toList()))
                .publications(publicationRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToPublicationDTO).collect(Collectors.toList()))
                .patents(patentRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToPatentDTO).collect(Collectors.toList()))
                .testScores(testScoreRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToTestScoreDTO).collect(Collectors.toList()))
                .courses(courseRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToCourseDTO).collect(Collectors.toList()))
                .organizations(organizationRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToOrganizationDTO).collect(Collectors.toList()))
                .causes(causeRepository.findByUserId(userId).stream().map(UserCause::getCauseName).collect(Collectors.toList()))
                .careerBreaks(careerBreakRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToCareerBreakDTO).collect(Collectors.toList()))
                .build();
    }

    private FullProfileResponse.ExperienceDTO mapToExperienceDTO(UserExperience e) {
        return FullProfileResponse.ExperienceDTO.builder()
                .id(e.getId())
                .title(e.getTitle())
                .employmentType(e.getEmploymentType())
                .companyName(e.getCompanyName())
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

    private FullProfileResponse.EducationDTO mapToEducationDTO(UserEducation e) {
        return FullProfileResponse.EducationDTO.builder()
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

    private FullProfileResponse.CertificationDTO mapToCertificationDTO(UserCertification c) {
        return FullProfileResponse.CertificationDTO.builder()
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

    private FullProfileResponse.ProjectDTO mapToProjectDTO(UserProject p) {
        return FullProfileResponse.ProjectDTO.builder()
                .id(p.getId())
                .name(p.getName())
                .currentlyWorking(p.getCurrentlyWorking())
                .startMonth(p.getStartMonth())
                .startYear(p.getStartYear())
                .endMonth(p.getEndMonth())
                .endYear(p.getEndYear())
                .associatedWith(p.getAssociatedWith())
                .projectUrl(p.getProjectUrl())
                .description(p.getDescription())
                .skills(p.getSkills())
                .build();
    }

    private FullProfileResponse.VolunteerDTO mapToVolunteerDTO(UserVolunteer v) {
        return FullProfileResponse.VolunteerDTO.builder()
                .id(v.getId())
                .organization(v.getOrganization())
                .role(v.getRole())
                .cause(v.getCause())
                .currentlyVolunteering(v.getCurrentlyVolunteering())
                .startMonth(v.getStartMonth())
                .startYear(v.getStartYear())
                .endMonth(v.getEndMonth())
                .endYear(v.getEndYear())
                .description(v.getDescription())
                .build();
    }

    private FullProfileResponse.HonorDTO mapToHonorDTO(UserHonor h) {
        return FullProfileResponse.HonorDTO.builder()
                .id(h.getId())
                .title(h.getTitle())
                .issuer(h.getIssuer())
                .issueDate(h.getIssueDate())
                .associatedWith(h.getAssociatedWith())
                .description(h.getDescription())
                .build();
    }

    private FullProfileResponse.PublicationDTO mapToPublicationDTO(UserPublication p) {
        return FullProfileResponse.PublicationDTO.builder()
                .id(p.getId())
                .title(p.getTitle())
                .publisher(p.getPublisher())
                .publicationDate(p.getPublicationDate())
                .authors(p.getAuthors())
                .publicationUrl(p.getPublicationUrl())
                .description(p.getDescription())
                .build();
    }

    private FullProfileResponse.PatentDTO mapToPatentDTO(UserPatent p) {
        return FullProfileResponse.PatentDTO.builder()
                .id(p.getId())
                .title(p.getTitle())
                .patentOffice(p.getPatentOffice())
                .patentNumber(p.getPatentNumber())
                .issueDate(p.getIssueDate())
                .patentUrl(p.getPatentUrl())
                .description(p.getDescription())
                .build();
    }

    private FullProfileResponse.TestScoreDTO mapToTestScoreDTO(UserTestScore t) {
        return FullProfileResponse.TestScoreDTO.builder()
                .id(t.getId())
                .title(t.getTitle())
                .score(t.getScore())
                .testDate(t.getTestDate())
                .associatedWith(t.getAssociatedWith())
                .description(t.getDescription())
                .build();
    }

    private FullProfileResponse.CourseDTO mapToCourseDTO(UserCourse c) {
        return FullProfileResponse.CourseDTO.builder()
                .id(c.getId())
                .courseName(c.getCourseName())
                .courseNumber(c.getCourseNumber())
                .associatedWith(c.getAssociatedWith())
                .build();
    }

    private FullProfileResponse.OrganizationDTO mapToOrganizationDTO(UserOrganization o) {
        return FullProfileResponse.OrganizationDTO.builder()
                .id(o.getId())
                .organizationName(o.getOrganizationName())
                .positionHeld(o.getPositionHeld())
                .currentlyMember(o.getCurrentlyMember())
                .startDate(o.getStartDate())
                .endDate(o.getEndDate())
                .description(o.getDescription())
                .build();
    }

    private FullProfileResponse.CareerBreakDTO mapToCareerBreakDTO(UserCareerBreak cb) {
        return FullProfileResponse.CareerBreakDTO.builder()
                .id(cb.getId())
                .breakType(cb.getBreakType())
                .location(cb.getLocation())
                .startDate(cb.getStartDate())
                .endDate(cb.getEndDate())
                .description(cb.getDescription())
                .build();
    }
}
