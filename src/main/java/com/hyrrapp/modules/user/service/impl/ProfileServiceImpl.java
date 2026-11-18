package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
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

import java.util.Collections;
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
    private final UserDocumentRepository userDocumentRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserCareerGoalRepository careerGoalRepository;
    private final com.hyrrapp.modules.user.service.ProfileDocumentStorageService documentStorageService;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;
    private final com.hyrrapp.modules.follow.service.ProfileIdentityService profileIdentityService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.service.ProfilePrivacyService profilePrivacyService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.service.ProfileCompletionService profileCompletionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private com.hyrrapp.modules.user.service.ProfileAnalyticsService profileAnalyticsService;

    public void setProfilePrivacyService(com.hyrrapp.modules.user.service.ProfilePrivacyService profilePrivacyService) {
        this.profilePrivacyService = profilePrivacyService;
    }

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
        UserProfile profile = getOrCreateProfile(user);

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
        UserProfile profile = getOrCreateProfile(user);

        FullProfileResponse response = buildFullProfileResponse(user, profile);

        boolean isSelf = viewerPrincipal != null && viewerPrincipal.getId() != null && viewerPrincipal.getId().equals(userId);

        // Privacy & Visibility Enforcement (Module 15 & Module 03)
        if (profilePrivacyService != null) {
            response = profilePrivacyService.filterProfileResponse(response, user, viewerPrincipal);
        } else {
            boolean isPrivileged = viewerPrincipal != null && viewerPrincipal.getAuthorities() != null &&
                    viewerPrincipal.getAuthorities().stream().anyMatch(a ->
                            a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));

            if (!isSelf && !isPrivileged) {
                // 1. Redact Private PII / direct personal contact
                response.setEmail(null);
                response.setPhone(null);
                response.setPhoneType(null);
                response.setBirthdayMonth(null);
                response.setBirthdayDay(null);
                response.setInstantMessaging(null);

                // 2. Enforce profile publicVisibility preference
                boolean isPublic = profile.getPublicVisibility() == null || Boolean.TRUE.equals(profile.getPublicVisibility());
                if (!isPublic) {
                    // Private candidate profile: hide career history and detailed section lists
                    response.setAboutSummary("This user's profile is private.");
                    response.setExperiences(Collections.emptyList());
                    response.setEducations(Collections.emptyList());
                    response.setCertifications(Collections.emptyList());
                    response.setProjects(Collections.emptyList());
                    response.setSkills(Collections.emptyList());
                    response.setVolunteers(Collections.emptyList());
                    response.setHonors(Collections.emptyList());
                    response.setPublications(Collections.emptyList());
                    response.setPatents(Collections.emptyList());
                    response.setTestScores(Collections.emptyList());
                    response.setCourses(Collections.emptyList());
                    response.setOrganizations(Collections.emptyList());
                    response.setCauses(Collections.emptyList());
                    response.setCareerBreaks(Collections.emptyList());
                    response.setDocuments(Collections.emptyList());
                    response.setJobPreferences(null);
                    response.setCareerGoals(Collections.emptyList());
                } else {
                    // By default, public profile visitors do not see private uploaded documents (Module 08)
                    response.setDocuments(Collections.emptyList());
                    // Module 09: Redact sensitive compensation, notice period, contact phone, and availability notes
                    if (response.getJobPreferences() != null) {
                        response.getJobPreferences().setSalaryMin(null);
                        response.getJobPreferences().setSalaryMax(null);
                        response.getJobPreferences().setExpectedSalary(null);
                        response.getJobPreferences().setNoticePeriod(null);
                        response.getJobPreferences().setContactPhone(null);
                        response.getJobPreferences().setAvailabilityNotes(null);
                    }
                }
            }
        }

        if (!isSelf && viewerPrincipal != null && auditLogService != null) {
            boolean isPrivileged = viewerPrincipal.getAuthorities() != null &&
                    viewerPrincipal.getAuthorities().stream().anyMatch(a ->
                            a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
            if (isPrivileged) {
                try {
                    auditLogService.logAction(
                            viewerPrincipal.getId(),
                            viewerPrincipal.getUsername(),
                            userId,
                            user.getEmail(),
                            "ADMIN_PROFILE_ACCESSED",
                            "Administrator accessed profile of user ID " + userId
                    );
                } catch (Exception ex) {
                    log.warn("Failed to log admin profile access audit: {}", ex.getMessage());
                }
            }
        }

        // Record authentic profile view event (Module 33: Deduplicated Profile View Analytics)
        if (!isSelf && viewerPrincipal != null && profileAnalyticsService != null) {
            try {
                profileAnalyticsService.recordProfileView(userId, viewerPrincipal, "DIRECT_PROFILE");
            } catch (Exception ex) {
                log.warn("Failed to record profile view event: {}", ex.getMessage());
            }
        }

        // Enrich with Follow & Network context (Module 04)
        boolean isEligible = profileIdentityService != null && profileIdentityService.isProfileEligible(com.hyrrapp.modules.follow.domain.ProfileType.USER, userId);
        var followStatus = profileIdentityService != null ? profileIdentityService.resolveViewerStatus(viewerPrincipal, com.hyrrapp.modules.follow.domain.ProfileType.USER, userId) : null;

        response.setProfileType("USER");
        response.setFollowEligible(isEligible && !isSelf);
        response.setIsFollowing(followStatus != null && followStatus.isFollowing());
        response.setFollowerCount(followStatus != null ? followStatus.getFollowerCount() : 0L);
        response.setFollowingCount(followStatus != null ? followStatus.getFollowingCount() : 0L);

        return response;
    }

    @Override
    @Transactional
    public FullProfileResponse updateHeaderIntro(String email, ProfileRequests.HeaderIntroRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getFirstName() != null && !request.getFirstName().isBlank()) {
            profile.setFirstName(request.getFirstName().trim());
            user.setFirstName(request.getFirstName().trim());
        }
        if (request.getLastName() != null) {
            profile.setLastName(request.getLastName().trim());
            user.setLastName(request.getLastName().trim());
        }
        String fullName = ((user.getFirstName() != null ? user.getFirstName() : "") + " " +
                (user.getLastName() != null ? user.getLastName() : "")).trim();
        if (!fullName.isEmpty()) {
            user.setName(fullName);
        }
        if (request.getAdditionalName() != null) profile.setAdditionalName(request.getAdditionalName().trim());
        if (request.getPronouns() != null) profile.setPronouns(request.getPronouns().trim());
        if (request.getHeadline() != null) {
            profile.setHeadline(request.getHeadline().trim());
            user.setTitle(request.getHeadline().trim());
        }
        if (request.getCurrentPosition() != null) profile.setCurrentPosition(request.getCurrentPosition().trim());
        if (request.getIndustry() != null) profile.setIndustry(request.getIndustry().trim());
        if (request.getCountry() != null) profile.setCountry(request.getCountry().trim());
        if (request.getState() != null) profile.setState(request.getState().trim());
        if (request.getCity() != null) {
            profile.setCity(request.getCity().trim());
            user.setWorkLocation(request.getCity().trim());
        }

        userRepository.save(user);
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Header & Intro");

        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse saveInitialProfile(String email, ProfileRequests.InitialProfileRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getFirstName() != null && !request.getFirstName().isBlank()) {
            profile.setFirstName(request.getFirstName().trim());
            user.setFirstName(request.getFirstName().trim());
        }
        if (request.getLastName() != null && !request.getLastName().isBlank()) {
            profile.setLastName(request.getLastName().trim());
            user.setLastName(request.getLastName().trim());
        }
        String fullName = ((user.getFirstName() != null ? user.getFirstName() : "") + " " +
                (user.getLastName() != null ? user.getLastName() : "")).trim();
        if (!fullName.isEmpty()) {
            user.setName(fullName);
        }

        if (request.getHeadline() != null && !request.getHeadline().isBlank()) {
            profile.setHeadline(request.getHeadline().trim());
            user.setTitle(request.getHeadline().trim());
        }

        if (request.getBio() != null && !request.getBio().isBlank()) {
            profile.setAboutSummary(request.getBio().trim());
            user.setBio(request.getBio().trim());
        }

        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            profile.setPhone(request.getPhone().trim());
            user.setPhone(request.getPhone().trim());
        }

        if (request.getCountry() != null && !request.getCountry().isBlank()) {
            profile.setCountry(request.getCountry().trim());
        } else if (profile.getCountry() == null || profile.getCountry().isBlank()) {
            profile.setCountry("Global");
        }

        if (request.getCity() != null && !request.getCity().isBlank()) {
            profile.setCity(request.getCity().trim());
            user.setWorkLocation(request.getCity().trim());
        } else if (profile.getCity() == null || profile.getCity().isBlank()) {
            profile.setCity("Remote");
        }

        if (request.getCurrentStatus() != null && !request.getCurrentStatus().isBlank()) {
            profile.setCurrentStatus(com.hyrrapp.modules.user.entity.UserStatus.fromString(request.getCurrentStatus().trim()));
        } else if (profile.getCurrentStatus() == null) {
            profile.setCurrentStatus(com.hyrrapp.modules.user.entity.UserStatus.WORKING_PROFESSIONAL);
        }

        userRepository.save(user);
        userProfileRepository.save(profile);

        notifyProfileUpdate(user, "Initial Profile Setup");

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
        if (request.getAddress() != null) profile.setAddress(request.getAddress());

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
        updateJobPreferencesInternal(user, request);
        notifyProfileUpdate(user, "Job & Recruiter Preferences");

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
        profile.setProfilePhotoUrl(sanitizeImageUrl(photoUrl));
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Profile Photo");
        return getFullProfile(email);
    }

    @Override
    @Transactional
    public FullProfileResponse updateCoverPhoto(String email, String coverPhotoUrl) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);
        profile.setCoverPhotoUrl(sanitizeImageUrl(coverPhotoUrl));
        userProfileRepository.save(profile);
        notifyProfileUpdate(user, "Cover Photo");
        return getFullProfile(email);
    }

    // --- SECTION CRUD: EXPERIENCE ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.ExperienceDTO> getExperiences(String email) {
        User user = findUserByEmail(email);
        return experienceRepository.findByUserIdOrderByStartYearDesc(user.getId())
                .stream().map(this::mapToExperienceDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.ExperienceDTO getExperienceById(String email, Long id) {
        User user = findUserByEmail(email);
        UserExperience entity = experienceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserExperience", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this experience record");
        }
        return mapToExperienceDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.ExperienceDTO saveExperience(String email, FullProfileResponse.ExperienceDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getTitle() == null || dto.getTitle().trim().isBlank()) {
            throw new BadRequestException("Job title is required");
        }
        if (dto.getCompanyName() == null || dto.getCompanyName().trim().isBlank()) {
            throw new BadRequestException("Company name is required");
        }

        boolean isCurrent = Boolean.TRUE.equals(dto.getCurrentlyWorking());
        if (isCurrent) {
            dto.setEndMonth(null);
            dto.setEndYear(null);
        } else if (dto.getStartYear() != null && dto.getEndYear() != null) {
            if (dto.getStartYear() > dto.getEndYear()) {
                throw new BadRequestException("Start year cannot be after end year");
            }
            if (dto.getStartYear().equals(dto.getEndYear()) && dto.getStartMonth() != null && dto.getEndMonth() != null) {
                int startM = parseMonthNumber(dto.getStartMonth());
                int endM = parseMonthNumber(dto.getEndMonth());
                if (startM > 0 && endM > 0 && startM > endM) {
                    throw new BadRequestException("Start month cannot be after end month in the same year");
                }
            }
        }

        UserExperience entity;
        if (dto.getId() != null) {
            entity = experienceRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserExperience", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this experience record");
            }
        } else {
            entity = new UserExperience();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle().trim());
        entity.setEmploymentType(dto.getEmploymentType() != null ? dto.getEmploymentType().trim() : null);
        entity.setCompanyName(dto.getCompanyName().trim());
        entity.setLocation(dto.getLocation() != null ? dto.getLocation().trim() : null);
        entity.setLocationType(dto.getLocationType() != null ? dto.getLocationType().trim() : null);
        entity.setCurrentlyWorking(isCurrent);
        entity.setStartMonth(dto.getStartMonth() != null ? dto.getStartMonth().trim() : null);
        entity.setStartYear(dto.getStartYear());
        entity.setEndMonth(dto.getEndMonth() != null ? dto.getEndMonth().trim() : null);
        entity.setEndYear(dto.getEndYear());
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        entity.setSkills(dto.getSkills() != null ? dto.getSkills().trim() : null);

        UserExperience saved = experienceRepository.save(entity);
        notifyProfileUpdate(user, "Work Experience");
        return mapToExperienceDTO(saved);
    }

    @Override
    @Transactional
    public void deleteExperience(String email, Long id) {
        User user = findUserByEmail(email);
        UserExperience entity = experienceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserExperience", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this experience record");
        }
        experienceRepository.delete(entity);
        notifyProfileUpdate(user, "Work Experience");
    }

    // --- SECTION CRUD: EDUCATION ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.EducationDTO> getEducations(String email) {
        User user = findUserByEmail(email);
        return educationRepository.findByUserIdOrderByStartYearDesc(user.getId())
                .stream().map(this::mapToEducationDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.EducationDTO getEducationById(String email, Long id) {
        User user = findUserByEmail(email);
        UserEducation entity = educationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserEducation", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this education record");
        }
        return mapToEducationDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.EducationDTO saveEducation(String email, FullProfileResponse.EducationDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getSchool() == null || dto.getSchool().trim().isBlank()) {
            throw new BadRequestException("School/Institution name is required");
        }
        if (dto.getStartYear() != null && dto.getEndYear() != null && dto.getStartYear() > dto.getEndYear()) {
            throw new BadRequestException("Start year cannot be after completion year");
        }

        UserEducation entity;
        if (dto.getId() != null) {
            entity = educationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserEducation", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this education record");
            }
        } else {
            entity = new UserEducation();
            entity.setUser(user);
        }

        entity.setSchool(dto.getSchool().trim());
        entity.setDegree(dto.getDegree() != null ? dto.getDegree().trim() : null);
        entity.setFieldOfStudy(dto.getFieldOfStudy() != null ? dto.getFieldOfStudy().trim() : null);
        entity.setStartYear(dto.getStartYear());
        entity.setEndYear(dto.getEndYear());
        entity.setGrade(dto.getGrade() != null ? dto.getGrade().trim() : null);
        entity.setActivities(dto.getActivities() != null ? dto.getActivities().trim() : null);
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);

        UserEducation saved = educationRepository.save(entity);
        notifyProfileUpdate(user, "Education");
        return mapToEducationDTO(saved);
    }

    @Override
    @Transactional
    public void deleteEducation(String email, Long id) {
        User user = findUserByEmail(email);
        UserEducation entity = educationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserEducation", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this education record");
        }
        educationRepository.delete(entity);
        notifyProfileUpdate(user, "Education");
    }

    private String validateSafeUrl(String url, String fieldName) {
        if (url == null || url.isBlank()) return null;
        String trimmed = url.trim();
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") || lower.startsWith("vbscript:")) {
            throw new BadRequestException("Invalid or unsafe URL scheme in " + fieldName + ": must be HTTP or HTTPS");
        }
        if (!lower.startsWith("http://") && !lower.startsWith("https://") && !lower.startsWith("/")) {
            throw new BadRequestException(fieldName + " must start with http:// or https://");
        }
        return trimmed;
    }

    // --- SECTION CRUD: CERTIFICATION ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.CertificationDTO> getCertifications(String email) {
        User user = findUserByEmail(email);
        return certificationRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream().map(this::mapToCertificationDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.CertificationDTO getCertificationById(String email, Long id) {
        User user = findUserByEmail(email);
        UserCertification entity = certificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserCertification", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this certification record");
        }
        return mapToCertificationDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.CertificationDTO saveCertification(String email, FullProfileResponse.CertificationDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getName() == null || dto.getName().trim().isBlank()) {
            throw new BadRequestException("Certification name is required");
        }
        if (dto.getIssuingOrganization() == null || dto.getIssuingOrganization().trim().isBlank()) {
            throw new BadRequestException("Issuing organization is required");
        }
        if (dto.getIssueYear() != null && dto.getExpirationYear() != null && dto.getIssueYear() > dto.getExpirationYear()) {
            throw new BadRequestException("Issue year cannot be after expiration year");
        }

        UserCertification entity;
        if (dto.getId() != null) {
            entity = certificationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserCertification", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this certification record");
            }
        } else {
            entity = new UserCertification();
            entity.setUser(user);
        }

        entity.setName(dto.getName().trim());
        entity.setIssuingOrganization(dto.getIssuingOrganization().trim());
        entity.setIssueMonth(dto.getIssueMonth() != null ? dto.getIssueMonth().trim() : null);
        entity.setIssueYear(dto.getIssueYear());
        entity.setExpirationMonth(dto.getExpirationMonth() != null ? dto.getExpirationMonth().trim() : null);
        entity.setExpirationYear(dto.getExpirationYear());
        entity.setCredentialId(dto.getCredentialId() != null ? dto.getCredentialId().trim() : null);
        entity.setCredentialUrl(validateSafeUrl(dto.getCredentialUrl(), "Credential URL"));

        UserCertification saved = certificationRepository.save(entity);
        notifyProfileUpdate(user, "License & Certification");
        return mapToCertificationDTO(saved);
    }

    @Override
    @Transactional
    public void deleteCertification(String email, Long id) {
        User user = findUserByEmail(email);
        UserCertification entity = certificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserCertification", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this certification record");
        }
        certificationRepository.delete(entity);
        notifyProfileUpdate(user, "License & Certification");
    }

    // --- SECTION CRUD: PROJECT ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.ProjectDTO> getProjects(String email) {
        User user = findUserByEmail(email);
        return projectRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream().map(this::mapToProjectDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.ProjectDTO getProjectById(String email, Long id) {
        User user = findUserByEmail(email);
        UserProject entity = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserProject", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this project record");
        }
        return mapToProjectDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.ProjectDTO saveProject(String email, FullProfileResponse.ProjectDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getName() == null || dto.getName().trim().isBlank()) {
            throw new BadRequestException("Project name is required");
        }
        if (dto.getStartYear() != null && dto.getEndYear() != null && dto.getStartYear() > dto.getEndYear()) {
            throw new BadRequestException("Project start year cannot be after completion year");
        }

        UserProject entity;
        if (dto.getId() != null) {
            entity = projectRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserProject", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this project record");
            }
        } else {
            entity = new UserProject();
            entity.setUser(user);
        }

        entity.setName(dto.getName().trim());
        entity.setCurrentlyWorking(Boolean.TRUE.equals(dto.getCurrentlyWorking()));
        entity.setStartMonth(dto.getStartMonth() != null ? dto.getStartMonth().trim() : null);
        entity.setStartYear(dto.getStartYear());
        entity.setEndMonth(dto.getEndMonth() != null ? dto.getEndMonth().trim() : null);
        entity.setEndYear(dto.getEndYear());
        entity.setAssociatedWith(dto.getAssociatedWith() != null ? dto.getAssociatedWith().trim() : null);
        entity.setProjectUrl(validateSafeUrl(dto.getProjectUrl(), "Project URL"));
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        entity.setSkills(dto.getSkills() != null ? dto.getSkills().trim() : null);

        UserProject saved = projectRepository.save(entity);
        notifyProfileUpdate(user, "Project");
        return mapToProjectDTO(saved);
    }

    @Override
    @Transactional
    public void deleteProject(String email, Long id) {
        User user = findUserByEmail(email);
        UserProject entity = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserProject", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this project record");
        }
        projectRepository.delete(entity);
        notifyProfileUpdate(user, "Project");
    }

    // --- SECTION CRUD: SKILL ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.SkillDTO> getSkills(String email) {
        User user = findUserByEmail(email);
        return skillRepository.findByUserId(user.getId())
                .stream().map(this::mapToSkillDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.SkillDTO getSkillById(String email, Long id) {
        User user = findUserByEmail(email);
        UserSkill entity = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserSkill", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this skill record");
        }
        return mapToSkillDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.SkillDTO saveSkill(String email, FullProfileResponse.SkillDTO dto) {
        User user = findUserByEmail(email);

        if (dto.getSkillName() == null || dto.getSkillName().trim().isBlank()) {
            throw new BadRequestException("Skill name cannot be empty");
        }

        String sName = dto.getSkillName().trim();
        Skill globalSkill = globalSkillRepository.findByNameIgnoreCase(sName)
                .orElseGet(() -> globalSkillRepository.save(Skill.builder().name(sName).category(dto.getCategory() != null ? dto.getCategory().trim() : "Technical").build()));

        UserSkill entity = null;
        if (dto.getId() != null) {
            entity = skillRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserSkill", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this skill record");
            }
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
        if (dto.getPrimary() != null) {
            entity.setPrimary(dto.getPrimary());
        }
        if (dto.getProficiencyLevel() != null && !dto.getProficiencyLevel().trim().isBlank()) {
            entity.setProficiencyLevel(dto.getProficiencyLevel().trim().toUpperCase());
        }
        if (dto.getYearsOfExperience() != null) {
            entity.setYearsOfExperience(dto.getYearsOfExperience());
        }
        if (dto.getVerifiedStatus() != null && !dto.getVerifiedStatus().trim().isBlank()) {
            entity.setVerifiedStatus(dto.getVerifiedStatus().trim().toUpperCase());
        }

        UserSkill saved = skillRepository.save(entity);
        notifyProfileUpdate(user, "Skill");
        return mapToSkillDTO(saved);
    }

    @Override
    @Transactional
    public void deleteSkill(String email, Long id) {
        User user = findUserByEmail(email);
        UserSkill entity = skillRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserSkill", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this skill record");
        }
        skillRepository.delete(entity);
        notifyProfileUpdate(user, "Skill");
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
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this volunteer record");
            }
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
        User user = findUserByEmail(email);
        UserVolunteer entity = volunteerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserVolunteer", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this volunteer record");
        }
        volunteerRepository.delete(entity);
        notifyProfileUpdate(user, "Volunteer Experience");
    }

    // --- SECTION CRUD: HONOR ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.HonorDTO> getHonors(String email) {
        User user = findUserByEmail(email);
        return honorRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream().map(this::mapToHonorDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.HonorDTO getHonorById(String email, Long id) {
        User user = findUserByEmail(email);
        UserHonor entity = honorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserHonor", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this honor record");
        }
        return mapToHonorDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.HonorDTO saveHonor(String email, FullProfileResponse.HonorDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getTitle() == null || dto.getTitle().trim().isBlank()) {
            throw new BadRequestException("Honor title is required");
        }

        UserHonor entity;
        if (dto.getId() != null) {
            entity = honorRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserHonor", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this honor record");
            }
        } else {
            entity = new UserHonor();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle().trim());
        entity.setIssuer(dto.getIssuer() != null ? dto.getIssuer().trim() : null);
        entity.setIssueDate(dto.getIssueDate() != null ? dto.getIssueDate().trim() : null);
        entity.setAssociatedWith(dto.getAssociatedWith() != null ? dto.getAssociatedWith().trim() : null);
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);

        UserHonor saved = honorRepository.save(entity);
        notifyProfileUpdate(user, "Honor & Award");
        return mapToHonorDTO(saved);
    }

    @Override
    @Transactional
    public void deleteHonor(String email, Long id) {
        User user = findUserByEmail(email);
        UserHonor entity = honorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserHonor", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this honor record");
        }
        honorRepository.delete(entity);
        notifyProfileUpdate(user, "Honor & Award");
    }

    // --- SECTION CRUD: PUBLICATION ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.PublicationDTO> getPublications(String email) {
        User user = findUserByEmail(email);
        return publicationRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream().map(this::mapToPublicationDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.PublicationDTO getPublicationById(String email, Long id) {
        User user = findUserByEmail(email);
        UserPublication entity = publicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserPublication", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this publication record");
        }
        return mapToPublicationDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.PublicationDTO savePublication(String email, FullProfileResponse.PublicationDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getTitle() == null || dto.getTitle().trim().isBlank()) {
            throw new BadRequestException("Publication title is required");
        }

        UserPublication entity;
        if (dto.getId() != null) {
            entity = publicationRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserPublication", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this publication record");
            }
        } else {
            entity = new UserPublication();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle().trim());
        entity.setPublisher(dto.getPublisher() != null ? dto.getPublisher().trim() : null);
        entity.setPublicationDate(dto.getPublicationDate() != null ? dto.getPublicationDate().trim() : null);
        entity.setAuthors(dto.getAuthors() != null ? dto.getAuthors().trim() : null);
        entity.setPublicationUrl(validateSafeUrl(dto.getPublicationUrl(), "Publication URL"));
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);

        UserPublication saved = publicationRepository.save(entity);
        notifyProfileUpdate(user, "Publication");
        return mapToPublicationDTO(saved);
    }

    @Override
    @Transactional
    public void deletePublication(String email, Long id) {
        User user = findUserByEmail(email);
        UserPublication entity = publicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserPublication", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this publication record");
        }
        publicationRepository.delete(entity);
        notifyProfileUpdate(user, "Publication");
    }

    // --- SECTION CRUD: PATENT ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.PatentDTO> getPatents(String email) {
        User user = findUserByEmail(email);
        return patentRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream().map(this::mapToPatentDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.PatentDTO getPatentById(String email, Long id) {
        User user = findUserByEmail(email);
        UserPatent entity = patentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserPatent", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this patent record");
        }
        return mapToPatentDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.PatentDTO savePatent(String email, FullProfileResponse.PatentDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getTitle() == null || dto.getTitle().trim().isBlank()) {
            throw new BadRequestException("Patent title is required");
        }

        UserPatent entity;
        if (dto.getId() != null) {
            entity = patentRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserPatent", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this patent record");
            }
        } else {
            entity = new UserPatent();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle().trim());
        entity.setPatentOffice(dto.getPatentOffice() != null ? dto.getPatentOffice().trim() : null);
        entity.setPatentNumber(dto.getPatentNumber() != null ? dto.getPatentNumber().trim() : null);
        entity.setIssueDate(dto.getIssueDate() != null ? dto.getIssueDate().trim() : null);
        entity.setPatentUrl(validateSafeUrl(dto.getPatentUrl(), "Patent URL"));
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);

        UserPatent saved = patentRepository.save(entity);
        notifyProfileUpdate(user, "Patent");
        return mapToPatentDTO(saved);
    }

    @Override
    @Transactional
    public void deletePatent(String email, Long id) {
        User user = findUserByEmail(email);
        UserPatent entity = patentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserPatent", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this patent record");
        }
        patentRepository.delete(entity);
        notifyProfileUpdate(user, "Patent");
    }

    // --- SECTION CRUD: TEST SCORE ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.TestScoreDTO> getTestScores(String email) {
        User user = findUserByEmail(email);
        return testScoreRepository.findByUserIdOrderByIdDesc(user.getId())
                .stream().map(this::mapToTestScoreDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.TestScoreDTO getTestScoreById(String email, Long id) {
        User user = findUserByEmail(email);
        UserTestScore entity = testScoreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserTestScore", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this test score record");
        }
        return mapToTestScoreDTO(entity);
    }

    @Override
    @Transactional
    public FullProfileResponse.TestScoreDTO saveTestScore(String email, FullProfileResponse.TestScoreDTO dto) {
        User user = findUserByEmail(email);
        if (dto.getTitle() == null || dto.getTitle().trim().isBlank()) {
            throw new BadRequestException("Test score title is required");
        }

        UserTestScore entity;
        if (dto.getId() != null) {
            entity = testScoreRepository.findById(dto.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("UserTestScore", "id", dto.getId()));
            if (!entity.getUser().getId().equals(user.getId())) {
                throw new AccessDeniedException("You do not have permission to modify this test score record");
            }
        } else {
            entity = new UserTestScore();
            entity.setUser(user);
        }

        entity.setTitle(dto.getTitle().trim());
        entity.setScore(dto.getScore() != null ? dto.getScore().trim() : null);
        entity.setTestDate(dto.getTestDate() != null ? dto.getTestDate().trim() : null);
        entity.setAssociatedWith(dto.getAssociatedWith() != null ? dto.getAssociatedWith().trim() : null);
        entity.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);

        UserTestScore saved = testScoreRepository.save(entity);
        notifyProfileUpdate(user, "Test Score");
        return mapToTestScoreDTO(saved);
    }

    @Override
    @Transactional
    public void deleteTestScore(String email, Long id) {
        User user = findUserByEmail(email);
        UserTestScore entity = testScoreRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserTestScore", "id", id));
        if (!entity.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this test score record");
        }
        testScoreRepository.delete(entity);
        notifyProfileUpdate(user, "Test Score");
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

    // --- SECTION CRUD: DOCUMENTS (RESUMES, CVS, PORTFOLIO DOCS) - MODULE 08 ---
    @Override
    @Transactional(readOnly = true)
    public List<FullProfileResponse.DocumentDTO> getDocuments(String email) {
        User user = findUserByEmail(email);
        return userDocumentRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(this::mapToDocumentDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.DocumentDTO getDocumentById(String email, Long id) {
        User user = findUserByEmail(email);
        UserDocument doc = userDocumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserDocument", "id", id));
        boolean isOwner = doc.getUser().getId().equals(user.getId());
        boolean isAdmin = user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN ||
                user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN;

        if (!isOwner && !isAdmin) {
            boolean isRecruiter = user.getRole() == com.hyrrapp.modules.auth.entity.Role.RECRUITER ||
                    user.getRole() == com.hyrrapp.modules.auth.entity.Role.COMPANY_ADMIN ||
                    user.getRole() == com.hyrrapp.modules.auth.entity.Role.COMPANY_OWNER;
            if (!isRecruiter && companyMemberRepository != null) {
                isRecruiter = companyMemberRepository.findByUserId(user.getId()).stream()
                        .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                        .anyMatch(m -> m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER
                                || m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN
                                || m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER
                                || m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER);
            }
            boolean showResumes = false;
            if (profilePrivacyService != null) {
                showResumes = profilePrivacyService.getOrCreatePrivacy(doc.getUser()).isShowResumes();
            }
            if (!isRecruiter || !showResumes) {
                throw new AccessDeniedException("You do not have permission to access this document");
            }
        }
        return mapToDocumentDTO(doc);
    }

    @Override
    @Transactional
    public FullProfileResponse.DocumentDTO uploadDocument(String email, String category, String description, Boolean isPrimary, org.springframework.web.multipart.MultipartFile file) {
        User user = findUserByEmail(email);

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded document file cannot be empty");
        }

        // 1. File size limit check (Max 10MB)
        long maxBytes = 10L * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("File size exceeds maximum permitted limit of 10MB");
        }

        // 2. Filename validation and path traversal protection
        String rawFilename = file.getOriginalFilename();
        if (rawFilename == null || rawFilename.isBlank()) {
            rawFilename = "document.pdf";
        }
        if (rawFilename.contains("..") || rawFilename.contains("/") || rawFilename.contains("\\") || rawFilename.contains("\0")) {
            throw new BadRequestException("Invalid or unsafe filename");
        }

        // 3. Extension allowlist check
        String lowerFilename = rawFilename.toLowerCase().trim();
        String extension = "";
        int dotIdx = lowerFilename.lastIndexOf('.');
        if (dotIdx > 0) {
            extension = lowerFilename.substring(dotIdx);
        }

        List<String> allowedExtensions = List.of(".pdf", ".docx", ".doc", ".txt", ".rtf", ".odt");
        if (!allowedExtensions.contains(extension)) {
            throw new BadRequestException("Unsupported document file format: " + extension + ". Allowed: PDF, DOCX, DOC, TXT, RTF, ODT");
        }

        // 4. Magic-byte signature and MIME type inspection
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (java.io.IOException ex) {
            throw new BadRequestException("Failed to read uploaded file contents: " + ex.getMessage());
        }

        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("Uploaded file contains zero bytes");
        }

        // Validate PDF signature if claiming to be PDF
        if (extension.equals(".pdf")) {
            if (bytes.length < 4 || bytes[0] != 0x25 || bytes[1] != 0x50 || bytes[2] != 0x44 || bytes[3] != 0x46) { // %PDF
                throw new BadRequestException("File content does not match genuine PDF magic-byte format");
            }
        }

        // Validate ZIP/DOCX signature if claiming to be DOCX
        if (extension.equals(".docx")) {
            if (bytes.length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B) { // PK header
                throw new BadRequestException("File content does not match genuine DOCX document format");
            }
        }

        // 5. Compute SHA-256 Checksum
        String checksum;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(bytes);
            checksum = java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            checksum = null;
        }

        // 6. Safe document category resolution
        String cat = (category != null && !category.isBlank()) ? category.trim().toUpperCase() : "RESUME";

        // 7. Store document content via storage abstraction
        String storageRef = documentStorageService.storeDocument(user.getId(), rawFilename, bytes);

        // 8. If marked primary or first resume, unset any existing primary flag
        boolean primaryFlag = Boolean.TRUE.equals(isPrimary);
        if (primaryFlag || !userDocumentRepository.existsByUserIdAndPrimaryTrue(user.getId())) {
            primaryFlag = true;
            userDocumentRepository.findByUserIdAndPrimaryTrue(user.getId()).ifPresent(existingPrimary -> {
                existingPrimary.setPrimary(false);
                userDocumentRepository.save(existingPrimary);
            });
        }

        UserDocument doc = UserDocument.builder()
                .user(user)
                .originalFilename(rawFilename)
                .storageReference(storageRef)
                .category(cat)
                .mimeType(file.getContentType() != null ? file.getContentType() : "application/octet-stream")
                .fileSize(file.getSize())
                .fileChecksum(checksum)
                .primary(primaryFlag)
                .description(description != null ? description.trim() : null)
                .build();

        UserDocument saved = userDocumentRepository.save(doc);
        notifyProfileUpdate(user, "Profile Document (" + cat + ")");
        return mapToDocumentDTO(saved);
    }

    @Override
    @Transactional
    public FullProfileResponse.DocumentDTO updateDocumentMetadata(String email, Long id, String description, Boolean isPrimary) {
        User user = findUserByEmail(email);
        UserDocument doc = userDocumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserDocument", "id", id));
        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this document");
        }

        if (description != null) {
            doc.setDescription(description.trim());
        }

        if (Boolean.TRUE.equals(isPrimary)) {
            userDocumentRepository.findByUserIdAndPrimaryTrue(user.getId()).ifPresent(existingPrimary -> {
                if (!existingPrimary.getId().equals(doc.getId())) {
                    existingPrimary.setPrimary(false);
                    userDocumentRepository.save(existingPrimary);
                }
            });
            doc.setPrimary(true);
        } else if (Boolean.FALSE.equals(isPrimary)) {
            doc.setPrimary(false);
        }

        UserDocument updated = userDocumentRepository.save(doc);
        notifyProfileUpdate(user, "Document Metadata");
        return mapToDocumentDTO(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadDocument(String email, Long id) {
        User user = findUserByEmail(email);
        UserDocument doc = userDocumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserDocument", "id", id));
        boolean isOwner = doc.getUser().getId().equals(user.getId());
        boolean isAdmin = user.getRole() == com.hyrrapp.modules.auth.entity.Role.ADMIN ||
                user.getRole() == com.hyrrapp.modules.auth.entity.Role.SUPER_ADMIN;

        if (!isOwner && !isAdmin) {
            boolean isRecruiter = user.getRole() == com.hyrrapp.modules.auth.entity.Role.RECRUITER ||
                    user.getRole() == com.hyrrapp.modules.auth.entity.Role.COMPANY_ADMIN ||
                    user.getRole() == com.hyrrapp.modules.auth.entity.Role.COMPANY_OWNER;
            if (!isRecruiter && companyMemberRepository != null) {
                isRecruiter = companyMemberRepository.findByUserId(user.getId()).stream()
                        .filter(m -> m.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                        .anyMatch(m -> m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.RECRUITER
                                || m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN
                                || m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER
                                || m.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.HIRING_MANAGER);
            }
            boolean showResumes = false;
            if (profilePrivacyService != null) {
                showResumes = profilePrivacyService.getOrCreatePrivacy(doc.getUser()).isShowResumes();
            }
            if (!isRecruiter || !showResumes) {
                throw new AccessDeniedException("You do not have permission to download this document");
            }
        }

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        user.getId(),
                        user.getEmail(),
                        doc.getUser().getId(),
                        doc.getUser().getEmail(),
                        "PROFILE_DOCUMENT_DOWNLOADED",
                        "Document ID " + doc.getId() + " (" + doc.getCategory() + ") downloaded by " + user.getEmail()
                );
            } catch (Exception ex) {
                log.warn("Failed to log document download audit: {}", ex.getMessage());
            }
        }

        return documentStorageService.retrieveDocument(doc.getStorageReference());
    }

    @Override
    @Transactional
    public void setPrimaryResume(String email, Long id) {
        User user = findUserByEmail(email);
        UserDocument doc = userDocumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserDocument", "id", id));
        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this document");
        }

        userDocumentRepository.findByUserIdAndPrimaryTrue(user.getId()).ifPresent(existingPrimary -> {
            existingPrimary.setPrimary(false);
            userDocumentRepository.save(existingPrimary);
        });

        doc.setPrimary(true);
        userDocumentRepository.save(doc);
        notifyProfileUpdate(user, "Primary Resume Selection");
    }

    @Override
    @Transactional
    public void deleteDocument(String email, Long id) {
        User user = findUserByEmail(email);
        UserDocument doc = userDocumentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("UserDocument", "id", id));
        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this document");
        }

        // Clean up physical file storage safely
        try {
            documentStorageService.deleteDocument(doc.getStorageReference());
        } catch (Exception ex) {
            log.warn("Storage deletion warning for document {}: {}", id, ex.getMessage());
        }

        userDocumentRepository.delete(doc);
        notifyProfileUpdate(user, "Document Deleted");
    }


    private int parseMonthNumber(String monthStr) {
        if (monthStr == null || monthStr.isBlank()) return 0;
        String s = monthStr.trim().toLowerCase();
        return switch (s) {
            case "1", "01", "jan", "january" -> 1;
            case "2", "02", "feb", "february" -> 2;
            case "3", "03", "mar", "march" -> 3;
            case "4", "04", "apr", "april" -> 4;
            case "5", "05", "may" -> 5;
            case "6", "06", "jun", "june" -> 6;
            case "7", "07", "jul", "july" -> 7;
            case "8", "08", "aug", "august" -> 8;
            case "9", "09", "sep", "september" -> 9;
            case "10", "oct", "october" -> 10;
            case "11", "nov", "november" -> 11;
            case "12", "dec", "december" -> 12;
            default -> 0;
        };
    }

    // --- HELPER MAPPERS ---
    private User findUserByEmail(String email) {
        String normalized = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
    }

    private UserProfile getOrCreateProfile(User user) {
        return userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    try {
                        return createDefaultProfile(user);
                    } catch (org.springframework.dao.DataIntegrityViolationException ex) {
                        return userProfileRepository.findByUserId(user.getId())
                                .orElseThrow(() -> ex);
                    }
                });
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

        if (user.getName() == null || user.getName().isBlank()) {
            user.setName(((fName != null ? fName : "") + " " + (lName != null ? lName : "")).trim());
            userRepository.save(user);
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
                .publicVisibility(true)
                .shareUpdates(true)
                .recruiterSignal(true)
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

        int completionPercentage = 0;
        List<String> incompleteSections = List.of();
        if (profileCompletionService != null) {
            try {
                var comp = profileCompletionService.calculateProfileCompletion(userId);
                if (comp != null) {
                    completionPercentage = comp.getTotalPercentage();
                    incompleteSections = comp.getMissingSections() != null
                            ? comp.getMissingSections().stream()
                                    .map(com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse.MissingSection::getTitle)
                                    .collect(Collectors.toList())
                            : List.of();
                }
            } catch (Exception e) {
                log.warn("Error calculating profile completion for FullProfileResponse (userId: {}): {}", userId, e.getMessage());
            }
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
                .profilePhotoUrl(sanitizeImageUrl(profile.getProfilePhotoUrl()))
                .coverPhotoUrl(sanitizeImageUrl(profile.getCoverPhotoUrl()))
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
                .experiences(experienceRepository.findByUserIdOrderByStartYearDesc(userId).stream().map(this::mapToExperienceDTO).collect(Collectors.toList()))
                .educations(educationRepository.findByUserIdOrderByStartYearDesc(userId).stream().map(this::mapToEducationDTO).collect(Collectors.toList()))
                .certifications(certificationRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToCertificationDTO).collect(Collectors.toList()))
                .projects(projectRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToProjectDTO).collect(Collectors.toList()))
                .skills(skillRepository.findByUserId(userId).stream().map(this::mapToSkillDTO).collect(Collectors.toList()))
                .volunteers(volunteerRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToVolunteerDTO).collect(Collectors.toList()))
                .honors(honorRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToHonorDTO).collect(Collectors.toList()))
                .publications(publicationRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToPublicationDTO).collect(Collectors.toList()))
                .patents(patentRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToPatentDTO).collect(Collectors.toList()))
                .testScores(testScoreRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToTestScoreDTO).collect(Collectors.toList()))
                .courses(courseRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToCourseDTO).collect(Collectors.toList()))
                .organizations(organizationRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToOrganizationDTO).collect(Collectors.toList()))
                .causes(causeRepository.findByUserId(userId).stream().map(UserCause::getCauseName).collect(Collectors.toList()))
                .careerBreaks(careerBreakRepository.findByUserIdOrderByIdDesc(userId).stream().map(this::mapToCareerBreakDTO).collect(Collectors.toList()))
                .documents(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::mapToDocumentDTO).collect(Collectors.toList()))
                .jobPreferences(jobPreferenceRepository.findByUserId(userId)
                        .map(p -> mapToJobPreferenceDTO(p, careerGoalRepository.findByUserId(userId).stream().map(UserCareerGoal::getGoal).collect(Collectors.toList()), profile.getRecruiterSignal()))
                        .orElseGet(() -> mapToJobPreferenceDTO(null, careerGoalRepository.findByUserId(userId).stream().map(UserCareerGoal::getGoal).collect(Collectors.toList()), profile.getRecruiterSignal())))
                .careerGoals(careerGoalRepository.findByUserId(userId).stream().map(UserCareerGoal::getGoal).collect(Collectors.toList()))
                .profileCompletionPercentage(completionPercentage)
                .incompleteSections(incompleteSections)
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

    private FullProfileResponse.SkillDTO mapToSkillDTO(UserSkill s) {
        return FullProfileResponse.SkillDTO.builder()
                .id(s.getId())
                .skillName(s.getSkill() != null ? s.getSkill().getName() : "Skill")
                .category(s.getSkill() != null ? s.getSkill().getCategory() : "Technical")
                .proficiency(5)
                .primary(s.isPrimary())
                .proficiencyLevel(s.getProficiencyLevel())
                .yearsOfExperience(s.getYearsOfExperience())
                .verifiedStatus(s.getVerifiedStatus())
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

    private FullProfileResponse.DocumentDTO mapToDocumentDTO(UserDocument d) {
        return FullProfileResponse.DocumentDTO.builder()
                .id(d.getId())
                .originalFilename(d.getOriginalFilename())
                .category(d.getCategory())
                .mimeType(d.getMimeType())
                .fileSize(d.getFileSize())
                .fileChecksum(d.getFileChecksum())
                .primary(d.getPrimary())
                .description(d.getDescription())
                .createdAt(d.getCreatedAt() != null ? d.getCreatedAt().toString() : null)
                .updatedAt(d.getUpdatedAt() != null ? d.getUpdatedAt().toString() : null)
                .build();
    }

    // --- SECTION: CANDIDATE CAREER & JOB PREFERENCES, RECRUITER AVAILABILITY (MODULE 09) ---

    @Override
    @Transactional(readOnly = true)
    public FullProfileResponse.JobPreferenceDTO getJobPreferences(String email) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);
        UserJobPreference pref = jobPreferenceRepository.findByUserId(user.getId()).orElse(null);
        List<String> goals = careerGoalRepository.findByUserId(user.getId()).stream()
                .map(UserCareerGoal::getGoal)
                .collect(Collectors.toList());
        return mapToJobPreferenceDTO(pref, goals, profile.getRecruiterSignal());
    }

    @Override
    @Transactional
    public FullProfileResponse.JobPreferenceDTO updateJobPreferences(String email, ProfileRequests.PreferencesRequest request) {
        User user = findUserByEmail(email);
        UserProfile profile = getOrCreateProfile(user);

        if (request.getPublicVisibility() != null) profile.setPublicVisibility(request.getPublicVisibility());
        if (request.getShareUpdates() != null) profile.setShareUpdates(request.getShareUpdates());
        if (request.getRecruiterSignal() != null) profile.setRecruiterSignal(request.getRecruiterSignal());
        userProfileRepository.save(profile);

        UserJobPreference pref = updateJobPreferencesInternal(user, request);
        List<String> goals = careerGoalRepository.findByUserId(user.getId()).stream()
                .map(UserCareerGoal::getGoal)
                .collect(Collectors.toList());

        notifyProfileUpdate(user, "Job Preferences");
        return mapToJobPreferenceDTO(pref, goals, profile.getRecruiterSignal());
    }

    @Override
    @Transactional
    public FullProfileResponse.JobPreferenceDTO updateCareerPreferences(String email, ProfileRequests.CareerPreferencesRequest request) {
        User user = findUserByEmail(email);
        ProfileRequests.PreferencesRequest prefReq = ProfileRequests.PreferencesRequest.builder()
                .careerObjective(request.getCareerObjective())
                .jobCategory(request.getJobCategory())
                .desiredJobTitles(request.getTargetJobTitles())
                .targetIndustry(request.getTargetIndustry())
                .preferredSeniority(request.getPreferredSeniority())
                .careerGoals(request.getCareerGoals())
                .build();
        return updateJobPreferences(email, prefReq);
    }

    @Override
    @Transactional
    public FullProfileResponse.JobPreferenceDTO updateJobCharacteristics(String email, ProfileRequests.JobCharacteristicsRequest request) {
        ProfileRequests.PreferencesRequest prefReq = ProfileRequests.PreferencesRequest.builder()
                .employmentTypes(request.getEmploymentTypes())
                .workModes(request.getWorkModes())
                .preferredLocations(request.getPreferredLocations())
                .willingToRelocate(request.getWillingToRelocate())
                .workAuthorization(request.getWorkAuthorization())
                .build();
        return updateJobPreferences(email, prefReq);
    }

    @Override
    @Transactional
    public FullProfileResponse.JobPreferenceDTO updateCompensationPreferences(String email, ProfileRequests.CompensationPreferencesRequest request) {
        ProfileRequests.PreferencesRequest prefReq = ProfileRequests.PreferencesRequest.builder()
                .salaryMin(request.getSalaryMin())
                .salaryMax(request.getSalaryMax())
                .salaryCurrency(request.getSalaryCurrency())
                .compensationPeriod(request.getCompensationPeriod())
                .expectedSalary(request.getExpectedSalary())
                .preferNotToSpecifySalary(request.getPreferNotToSpecifySalary())
                .build();
        return updateJobPreferences(email, prefReq);
    }

    @Override
    @Transactional
    public FullProfileResponse.JobPreferenceDTO updateAvailabilityPreferences(String email, ProfileRequests.AvailabilityPreferencesRequest request) {
        ProfileRequests.PreferencesRequest prefReq = ProfileRequests.PreferencesRequest.builder()
                .jobSearchStatus(request.getJobSearchStatus())
                .noticePeriod(request.getNoticePeriod())
                .startDate(request.getStartDate())
                .recruiterAvailability(request.getRecruiterAvailability())
                .availabilityNotes(request.getAvailabilityNotes())
                .build();
        return updateJobPreferences(email, prefReq);
    }

    @Override
    @Transactional
    public FullProfileResponse.JobPreferenceDTO updateRecruiterContactPreferences(String email, ProfileRequests.RecruiterContactPreferencesRequest request) {
        ProfileRequests.PreferencesRequest prefReq = ProfileRequests.PreferencesRequest.builder()
                .recruiterSignal(request.getRecruiterSignal())
                .recruiterAvailability(request.getRecruiterAvailability())
                .preferredContactMethod(request.getPreferredContactMethod())
                .availableTimeWindow(request.getAvailableTimeWindow())
                .timeZone(request.getTimeZone())
                .contactPhone(request.getContactPhone())
                .visibility(request.getVisibility())
                .build();
        return updateJobPreferences(email, prefReq);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> getCareerGoals(String email) {
        User user = findUserByEmail(email);
        return careerGoalRepository.findByUserId(user.getId()).stream()
                .map(UserCareerGoal::getGoal)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<String> updateCareerGoals(String email, List<String> goals) {
        User user = findUserByEmail(email);
        List<String> updated = updateCareerGoalsInternal(user, goals);
        notifyProfileUpdate(user, "Career Goals");
        return updated;
    }

    private UserJobPreference updateJobPreferencesInternal(User user, ProfileRequests.PreferencesRequest request) {
        UserJobPreference pref = jobPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> UserJobPreference.builder()
                        .user(user)
                        .jobCategory("Software Development")
                        .willingToRelocate(false)
                        .compensationPeriod("ANNUAL")
                        .recruiterAvailability("OPEN")
                        .preferredContactMethod("EMAIL")
                        .timeZone("Asia/Kolkata")
                        .build());

        if (request.getJobCategory() != null && !request.getJobCategory().isBlank()) {
            pref.setJobCategory(request.getJobCategory().trim());
        }
        if (request.getDesiredJobTitles() != null) {
            pref.setDesiredJobTitles(new java.util.HashSet<>(request.getDesiredJobTitles()));
        }
        if (request.getWorkModes() != null) {
            pref.setWorkModes(new java.util.HashSet<>(request.getWorkModes()));
        }
        if (request.getPreferredLocations() != null) {
            pref.setPreferredLocations(new java.util.HashSet<>(request.getPreferredLocations()));
        }
        if (request.getEmploymentTypes() != null) {
            pref.setEmploymentTypes(new java.util.HashSet<>(request.getEmploymentTypes()));
        }
        if (request.getCareerObjective() != null) {
            pref.setCareerObjective(request.getCareerObjective().trim());
        }
        if (request.getTargetIndustry() != null) {
            pref.setTargetIndustry(request.getTargetIndustry().trim());
        }
        if (request.getPreferredSeniority() != null) {
            pref.setPreferredSeniority(request.getPreferredSeniority().trim());
        }
        if (request.getWillingToRelocate() != null) {
            pref.setWillingToRelocate(request.getWillingToRelocate());
        }
        if (request.getWorkAuthorization() != null) {
            pref.setWorkAuthorization(request.getWorkAuthorization().trim());
        }

        // Compensation
        if (request.getSalaryMin() != null || request.getSalaryMax() != null) {
            java.math.BigDecimal min = request.getSalaryMin() != null ? request.getSalaryMin() : pref.getSalaryMin();
            java.math.BigDecimal max = request.getSalaryMax() != null ? request.getSalaryMax() : pref.getSalaryMax();
            validateCompensation(min, max);
        }
        if (request.getSalaryMin() != null) pref.setSalaryMin(request.getSalaryMin());
        if (request.getSalaryMax() != null) pref.setSalaryMax(request.getSalaryMax());
        if (request.getSalaryCurrency() != null) pref.setSalaryCurrency(request.getSalaryCurrency().trim().toUpperCase());
        if (request.getCompensationPeriod() != null) pref.setCompensationPeriod(request.getCompensationPeriod().trim().toUpperCase());
        if (request.getExpectedSalary() != null) pref.setExpectedSalary(request.getExpectedSalary().trim());
        if (request.getPreferNotToSpecifySalary() != null) pref.setPreferNotToSpecifySalary(request.getPreferNotToSpecifySalary());

        // Availability & Timing
        if (request.getNoticePeriod() != null) pref.setNoticePeriod(request.getNoticePeriod().trim());
        if (request.getStartDate() != null) pref.setStartDate(request.getStartDate().trim());
        if (request.getJobSearchStatus() != null) pref.setVisibility(request.getJobSearchStatus().trim());
        if (request.getVisibility() != null) pref.setVisibility(request.getVisibility().trim());

        // Recruiter Availability & Contact
        if (request.getRecruiterAvailability() != null) pref.setRecruiterAvailability(request.getRecruiterAvailability().trim());
        if (request.getPreferredContactMethod() != null) pref.setPreferredContactMethod(request.getPreferredContactMethod().trim());
        if (request.getAvailableTimeWindow() != null) pref.setAvailableTimeWindow(request.getAvailableTimeWindow().trim());
        if (request.getTimeZone() != null) {
            validateTimeZone(request.getTimeZone());
            pref.setTimeZone(request.getTimeZone().trim());
        }
        if (request.getContactPhone() != null) pref.setContactPhone(request.getContactPhone().trim());
        if (request.getAvailabilityNotes() != null) pref.setAvailabilityNotes(request.getAvailabilityNotes().trim());

        if (request.getCareerGoals() != null) {
            updateCareerGoalsInternal(user, request.getCareerGoals());
        }

        return jobPreferenceRepository.save(pref);
    }

    private List<String> updateCareerGoalsInternal(User user, List<String> goals) {
        careerGoalRepository.deleteByUserId(user.getId());
        if (goals != null && !goals.isEmpty()) {
            List<UserCareerGoal> entities = goals.stream()
                    .filter(g -> g != null && !g.isBlank())
                    .map(String::trim)
                    .distinct()
                    .map(g -> UserCareerGoal.builder().user(user).goal(g).build())
                    .collect(Collectors.toList());
            careerGoalRepository.saveAll(entities);
            return entities.stream().map(UserCareerGoal::getGoal).collect(Collectors.toList());
        }
        return Collections.emptyList();
    }

    private void validateCompensation(java.math.BigDecimal min, java.math.BigDecimal max) {
        if (min != null && min.compareTo(java.math.BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Minimum compensation must not be negative");
        }
        if (max != null && max.compareTo(java.math.BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Maximum compensation must not be negative");
        }
        if (min != null && max != null && min.compareTo(max) > 0) {
            throw new BadRequestException("Minimum compensation cannot exceed maximum compensation");
        }
    }

    private void validateTimeZone(String tz) {
        if (tz != null && !tz.isBlank()) {
            try {
                java.time.ZoneId.of(tz.trim());
            } catch (Exception ex) {
                throw new BadRequestException("Invalid time zone identifier: " + tz);
            }
        }
    }

    private FullProfileResponse.JobPreferenceDTO mapToJobPreferenceDTO(UserJobPreference pref, List<String> careerGoals, Boolean recruiterSignal) {
        if (pref == null) {
            return FullProfileResponse.JobPreferenceDTO.builder()
                    .jobCategory("Software Development")
                    .desiredJobTitles(Collections.emptySet())
                    .workModes(Collections.emptySet())
                    .preferredLocations(Collections.emptySet())
                    .employmentTypes(Collections.emptySet())
                    .willingToRelocate(false)
                    .compensationPeriod("ANNUAL")
                    .recruiterAvailability("OPEN")
                    .preferredContactMethod("EMAIL")
                    .timeZone("Asia/Kolkata")
                    .recruiterSignal(recruiterSignal != null ? recruiterSignal : true)
                    .careerGoals(careerGoals != null ? careerGoals : Collections.emptyList())
                    .build();
        }
        return FullProfileResponse.JobPreferenceDTO.builder()
                .id(pref.getId())
                .jobCategory(pref.getJobCategory())
                .desiredJobTitles(pref.getDesiredJobTitles() != null ? new java.util.HashSet<>(pref.getDesiredJobTitles()) : Collections.emptySet())
                .workModes(pref.getWorkModes() != null ? new java.util.HashSet<>(pref.getWorkModes()) : Collections.emptySet())
                .preferredLocations(pref.getPreferredLocations() != null ? new java.util.HashSet<>(pref.getPreferredLocations()) : Collections.emptySet())
                .employmentTypes(pref.getEmploymentTypes() != null ? new java.util.HashSet<>(pref.getEmploymentTypes()) : Collections.emptySet())
                .careerObjective(pref.getCareerObjective())
                .targetIndustry(pref.getTargetIndustry())
                .preferredSeniority(pref.getPreferredSeniority())
                .willingToRelocate(pref.getWillingToRelocate())
                .workAuthorization(pref.getWorkAuthorization())
                .salaryMin(pref.getSalaryMin())
                .salaryMax(pref.getSalaryMax())
                .salaryCurrency(pref.getSalaryCurrency())
                .compensationPeriod(pref.getCompensationPeriod())
                .expectedSalary(pref.getExpectedSalary())
                .preferNotToSpecifySalary(pref.isPreferNotToSpecifySalary())
                .noticePeriod(pref.getNoticePeriod())
                .startDate(pref.getStartDate())
                .jobSearchStatus(pref.getVisibility())
                .visibility(pref.getVisibility())
                .recruiterSignal(recruiterSignal != null ? recruiterSignal : true)
                .recruiterAvailability(pref.getRecruiterAvailability())
                .preferredContactMethod(pref.getPreferredContactMethod())
                .availableTimeWindow(pref.getAvailableTimeWindow())
                .timeZone(pref.getTimeZone())
                .contactPhone(pref.getContactPhone())
                .availabilityNotes(pref.getAvailabilityNotes())
                .careerGoals(careerGoals != null ? careerGoals : Collections.emptyList())
                .build();
    }

    private String sanitizeImageUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        if (s.startsWith("url(") || s.startsWith("URL(")) {
            int start = s.indexOf('(') + 1;
            int end = s.lastIndexOf(')');
            if (start > 0 && end > start) {
                s = s.substring(start, end).trim();
                if ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\""))) {
                    s = s.substring(1, s.length() - 1).trim();
                }
            }
        }
        if (s.contains(" center/") || s.contains(" no-repeat") || s.contains(" ")) {
            s = s.split("\\s+")[0].trim();
        }
        return (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("data:") || s.startsWith("/")) ? s : null;
    }
}

