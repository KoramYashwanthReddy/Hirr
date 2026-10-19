package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.dto.privacy.ProfilePrivacyResponse;
import com.hyrrapp.modules.user.dto.privacy.UpdateProfilePrivacyRequest;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.ProfileVisibilityMode;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import com.hyrrapp.modules.user.service.ProfilePrivacyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfilePrivacyServiceImpl implements ProfilePrivacyService {

    private final UserProfilePrivacyRepository privacyRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserRepository userRepository;
    private final CacheInvalidationService cacheInvalidationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public ProfilePrivacyResponse getPrivacySettings(String email) {
        User user = findUserByEmail(email);
        UserProfilePrivacy privacy = getOrCreatePrivacy(user);
        return mapToResponse(privacy);
    }

    @Override
    @Transactional(readOnly = true)
    public ProfilePrivacyResponse getPrivacySettingsByUserId(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        UserProfilePrivacy privacy = getOrCreatePrivacy(user);
        return mapToResponse(privacy);
    }

    @Override
    @Transactional
    public ProfilePrivacyResponse updatePrivacySettings(String email, UpdateProfilePrivacyRequest request) {
        User user = findUserByEmail(email);
        UserProfilePrivacy privacy = getOrCreatePrivacy(user);

        // 1. Overall Profile Visibility Mode
        if (request.getVisibilityMode() != null) {
            privacy.setVisibilityMode(request.getVisibilityMode());
        }

        // 2. Contact Privacy Controls
        if (request.getShowContactInfo() != null) privacy.setShowContactInfo(request.getShowContactInfo());
        if (request.getShowEmail() != null) privacy.setShowEmail(request.getShowEmail());
        if (request.getShowPhone() != null) privacy.setShowPhone(request.getShowPhone());
        if (request.getShowAddress() != null) privacy.setShowAddress(request.getShowAddress());
        if (request.getShowBirthday() != null) privacy.setShowBirthday(request.getShowBirthday());
        if (request.getShowInstantMessaging() != null) privacy.setShowInstantMessaging(request.getShowInstantMessaging());

        // 3. Section-Level Visibility Controls
        if (request.getShowHeadline() != null) privacy.setShowHeadline(request.getShowHeadline());
        if (request.getShowSummary() != null) privacy.setShowSummary(request.getShowSummary());
        if (request.getShowExperience() != null) privacy.setShowExperience(request.getShowExperience());
        if (request.getShowEducation() != null) privacy.setShowEducation(request.getShowEducation());
        if (request.getShowSkills() != null) privacy.setShowSkills(request.getShowSkills());
        if (request.getShowProjects() != null) privacy.setShowProjects(request.getShowProjects());
        if (request.getShowCertifications() != null) privacy.setShowCertifications(request.getShowCertifications());
        if (request.getShowHonors() != null) privacy.setShowHonors(request.getShowHonors());
        if (request.getShowPublications() != null) privacy.setShowPublications(request.getShowPublications());
        if (request.getShowPatents() != null) privacy.setShowPatents(request.getShowPatents());
        if (request.getShowCourses() != null) privacy.setShowCourses(request.getShowCourses());
        if (request.getShowVolunteer() != null) privacy.setShowVolunteer(request.getShowVolunteer());
        if (request.getShowTestScores() != null) privacy.setShowTestScores(request.getShowTestScores());
        if (request.getShowOrganizations() != null) privacy.setShowOrganizations(request.getShowOrganizations());
        if (request.getShowCauses() != null) privacy.setShowCauses(request.getShowCauses());
        if (request.getShowCareerBreaks() != null) privacy.setShowCareerBreaks(request.getShowCareerBreaks());

        // 4. Documents & Career Preferences
        if (request.getShowJobPreferences() != null) privacy.setShowJobPreferences(request.getShowJobPreferences());
        if (request.getShowResumes() != null) privacy.setShowResumes(request.getShowResumes());
        if (request.getShowNetwork() != null) privacy.setShowNetwork(request.getShowNetwork());

        // 5. Signals & Updates
        if (request.getRecruiterSignal() != null) privacy.setRecruiterSignal(request.getRecruiterSignal());
        if (request.getShareUpdates() != null) privacy.setShareUpdates(request.getShareUpdates());

        UserProfilePrivacy saved = privacyRepository.save(privacy);

        // Keep UserProfile in sync for backward compatibility
        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(user.getId());
        if (profileOpt.isPresent()) {
            UserProfile profile = profileOpt.get();
            profile.setPublicVisibility(saved.getVisibilityMode() == ProfileVisibilityMode.PUBLIC);
            profile.setShareUpdates(saved.isShareUpdates());
            profile.setRecruiterSignal(saved.isRecruiterSignal());
            userProfileRepository.save(profile);
        }

        // Invalidate relevant caches when privacy changes
        try {
            cacheInvalidationService.invalidateUserDashboard(user.getId());
            cacheInvalidationService.invalidateCandidateCache(null, user.getId());
            cacheInvalidationService.invalidateCandidateDiscovery(null);
        } catch (Exception ex) {
            log.warn("Cache invalidation error after privacy update for userId {}: {}", user.getId(), ex.getMessage());
        }

        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        user.getId(),
                        user.getEmail(),
                        user.getId(),
                        user.getEmail(),
                        "PROFILE_PRIVACY_UPDATED",
                        "Personal profile visibility set to " + saved.getVisibilityMode() +
                                ", recruiterSignal: " + saved.isRecruiterSignal() +
                                ", showResumes: " + saved.isShowResumes() +
                                ", showContactInfo: " + saved.isShowContactInfo()
                );
            } catch (Exception ex) {
                log.warn("Failed to log privacy update audit: {}", ex.getMessage());
            }
        }

        log.info("Updated personal profile privacy preferences for userId: {} (mode: {})", user.getId(), saved.getVisibilityMode());
        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public UserProfilePrivacy getOrCreatePrivacy(User user) {
        return privacyRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    // Seed from existing UserProfile publicVisibility or default to PUBLIC
                    boolean isPublic = true;
                    boolean recruiterSignal = true;
                    boolean shareUpdates = true;

                    Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(user.getId());
                    if (profileOpt.isPresent()) {
                        UserProfile up = profileOpt.get();
                        if (Boolean.FALSE.equals(up.getPublicVisibility())) {
                            isPublic = false;
                        }
                        if (up.getRecruiterSignal() != null) {
                            recruiterSignal = up.getRecruiterSignal();
                        }
                        if (up.getShareUpdates() != null) {
                            shareUpdates = up.getShareUpdates();
                        }
                    }

                    UserProfilePrivacy initial = UserProfilePrivacy.builder()
                            .user(user)
                            .visibilityMode(isPublic ? ProfileVisibilityMode.PUBLIC : ProfileVisibilityMode.PRIVATE)
                            .showContactInfo(false)
                            .showEmail(false)
                            .showPhone(false)
                            .showAddress(false)
                            .showBirthday(false)
                            .showInstantMessaging(false)
                            .showHeadline(true)
                            .showSummary(true)
                            .showExperience(true)
                            .showEducation(true)
                            .showSkills(true)
                            .showProjects(true)
                            .showCertifications(true)
                            .showHonors(true)
                            .showPublications(true)
                            .showPatents(true)
                            .showCourses(true)
                            .showVolunteer(true)
                            .showTestScores(true)
                            .showOrganizations(true)
                            .showCauses(true)
                            .showCareerBreaks(true)
                            .showJobPreferences(false)
                            .showResumes(false)
                            .showNetwork(true)
                            .recruiterSignal(recruiterSignal)
                            .shareUpdates(shareUpdates)
                            .build();

                    return privacyRepository.save(initial);
                });
    }

    @Override
    public boolean canViewProfile(User targetUser, UserPrincipal viewerPrincipal) {
        if (targetUser == null) return false;

        boolean isSelf = viewerPrincipal != null && viewerPrincipal.getId() != null && viewerPrincipal.getId().equals(targetUser.getId());
        if (isSelf) return true;

        boolean isPrivileged = viewerPrincipal != null && viewerPrincipal.getAuthorities() != null &&
                viewerPrincipal.getAuthorities().stream().anyMatch(a ->
                        a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (isPrivileged) return true;

        UserProfilePrivacy privacy = privacyRepository.findByUserId(targetUser.getId())
                .orElse(null);

        ProfileVisibilityMode mode = (privacy != null) ? privacy.getVisibilityMode() : ProfileVisibilityMode.PUBLIC;

        if (mode == ProfileVisibilityMode.PRIVATE) {
            return false;
        }

        if (mode == ProfileVisibilityMode.AUTHENTICATED) {
            return viewerPrincipal != null;
        }

        return true; // PUBLIC
    }

    @Override
    public FullProfileResponse filterProfileResponse(FullProfileResponse response, User targetUser, UserPrincipal viewerPrincipal) {
        if (response == null || targetUser == null) return response;

        boolean isSelf = viewerPrincipal != null && viewerPrincipal.getId() != null && viewerPrincipal.getId().equals(targetUser.getId());
        if (isSelf) {
            // Profile owner viewing own profile: full, unrestricted access to all PII and sections
            return response;
        }

        boolean isPrivileged = viewerPrincipal != null && viewerPrincipal.getAuthorities() != null &&
                viewerPrincipal.getAuthorities().stream().anyMatch(a ->
                        a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        UserProfilePrivacy privacy = privacyRepository.findByUserId(targetUser.getId())
                .orElseGet(() -> {
                    // Fallback to legacy UserProfile publicVisibility
                    boolean isPublic = response.getPublicVisibility() == null || Boolean.TRUE.equals(response.getPublicVisibility());
                    return UserProfilePrivacy.builder()
                            .user(targetUser)
                            .visibilityMode(isPublic ? ProfileVisibilityMode.PUBLIC : ProfileVisibilityMode.PRIVATE)
                            .showContactInfo(false)
                            .showEmail(false)
                            .showPhone(false)
                            .showAddress(false)
                            .showBirthday(false)
                            .showInstantMessaging(false)
                            .showHeadline(true)
                            .showSummary(true)
                            .showExperience(true)
                            .showEducation(true)
                            .showSkills(true)
                            .showProjects(true)
                            .showCertifications(true)
                            .showHonors(true)
                            .showPublications(true)
                            .showPatents(true)
                            .showCourses(true)
                            .showVolunteer(true)
                            .showTestScores(true)
                            .showOrganizations(true)
                            .showCauses(true)
                            .showCareerBreaks(true)
                            .showJobPreferences(false)
                            .showResumes(false)
                            .showNetwork(true)
                            .recruiterSignal(response.getRecruiterSignal() == null || Boolean.TRUE.equals(response.getRecruiterSignal()))
                            .shareUpdates(response.getShareUpdates() == null || Boolean.TRUE.equals(response.getShareUpdates()))
                            .build();
                });

        ProfileVisibilityMode mode = privacy.getVisibilityMode();

        // Administrator access
        if (isPrivileged) {
            // Administrators can view user details and career history, but direct personal contact info is redacted
            // unless explicit administrative view endpoint is used
            if (!privacy.isShowPhone()) {
                response.setPhone(null);
                response.setPhoneType(null);
            }
            if (!privacy.isShowBirthday()) {
                response.setBirthdayMonth(null);
                response.setBirthdayDay(null);
            }
            if (!privacy.isShowInstantMessaging()) {
                response.setInstantMessaging(null);
            }
            return response;
        }

        // Case 1: Target Profile is completely PRIVATE
        if (mode == ProfileVisibilityMode.PRIVATE) {
            applyPrivateProfileRestrictedResponse(response);
            return response;
        }

        // Case 2: Target Profile is AUTHENTICATED only and requester is anonymous
        if (mode == ProfileVisibilityMode.AUTHENTICATED && viewerPrincipal == null) {
            applyAuthenticatedProfileAnonymousRestrictedResponse(response);
            return response;
        }

        // Case 3: Permitted Viewer (Public or Authenticated) - Apply Section-Level & Contact-Level Privacy
        applyContactPrivacy(response, privacy);
        applySectionPrivacy(response, privacy);
        applyDocumentPrivacy(response, privacy, viewerPrincipal);
        applyCareerPreferencesPrivacy(response, privacy, viewerPrincipal);

        return response;
    }

    private void applyPrivateProfileRestrictedResponse(FullProfileResponse response) {
        // Redact all personal contact details
        response.setEmail(null);
        response.setPhone(null);
        response.setPhoneType(null);
        response.setBirthdayMonth(null);
        response.setBirthdayDay(null);
        response.setInstantMessaging(null);
        response.setWebsiteUrl(null);
        response.setCity(null);
        response.setState(null);

        // Safe private placeholder text
        response.setHeadline("Private Profile");
        response.setAboutSummary("This user's profile is private.");

        // Clear all detailed portfolio sections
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
    }

    private void applyAuthenticatedProfileAnonymousRestrictedResponse(FullProfileResponse response) {
        response.setEmail(null);
        response.setPhone(null);
        response.setPhoneType(null);
        response.setBirthdayMonth(null);
        response.setBirthdayDay(null);
        response.setInstantMessaging(null);
        response.setWebsiteUrl(null);
        response.setCity(null);
        response.setState(null);

        response.setHeadline("HirrApp Member");
        response.setAboutSummary("Sign in to view this profile.");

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
    }

    private void applyContactPrivacy(FullProfileResponse response, UserProfilePrivacy privacy) {
        if (!privacy.isShowContactInfo() || !privacy.isShowEmail()) {
            response.setEmail(null);
        }
        if (!privacy.isShowContactInfo() || !privacy.isShowPhone()) {
            response.setPhone(null);
            response.setPhoneType(null);
        }
        if (!privacy.isShowContactInfo() || !privacy.isShowAddress()) {
            response.setCity(null);
            response.setState(null);
        }
        if (!privacy.isShowContactInfo() || !privacy.isShowBirthday()) {
            response.setBirthdayMonth(null);
            response.setBirthdayDay(null);
        }
        if (!privacy.isShowContactInfo() || !privacy.isShowInstantMessaging()) {
            response.setInstantMessaging(null);
        }
    }

    private void applySectionPrivacy(FullProfileResponse response, UserProfilePrivacy privacy) {
        if (!privacy.isShowHeadline()) {
            response.setHeadline(null);
            response.setCurrentPosition(null);
        }
        if (!privacy.isShowSummary()) {
            response.setAboutSummary(null);
        }
        if (!privacy.isShowExperience()) {
            response.setExperiences(Collections.emptyList());
        }
        if (!privacy.isShowEducation()) {
            response.setEducations(Collections.emptyList());
        }
        if (!privacy.isShowSkills()) {
            response.setSkills(Collections.emptyList());
        }
        if (!privacy.isShowProjects()) {
            response.setProjects(Collections.emptyList());
        }
        if (!privacy.isShowCertifications()) {
            response.setCertifications(Collections.emptyList());
        }
        if (!privacy.isShowHonors()) {
            response.setHonors(Collections.emptyList());
        }
        if (!privacy.isShowPublications()) {
            response.setPublications(Collections.emptyList());
        }
        if (!privacy.isShowPatents()) {
            response.setPatents(Collections.emptyList());
        }
        if (!privacy.isShowCourses()) {
            response.setCourses(Collections.emptyList());
        }
        if (!privacy.isShowVolunteer()) {
            response.setVolunteers(Collections.emptyList());
        }
        if (!privacy.isShowTestScores()) {
            response.setTestScores(Collections.emptyList());
        }
        if (!privacy.isShowOrganizations()) {
            response.setOrganizations(Collections.emptyList());
        }
        if (!privacy.isShowCauses()) {
            response.setCauses(Collections.emptyList());
        }
        if (!privacy.isShowCareerBreaks()) {
            response.setCareerBreaks(Collections.emptyList());
        }
    }

    private void applyDocumentPrivacy(FullProfileResponse response, UserProfilePrivacy privacy, UserPrincipal viewerPrincipal) {
        // Resumes and private profile documents are never public to anonymous visitors
        if (!privacy.isShowResumes() || viewerPrincipal == null) {
            response.setDocuments(Collections.emptyList());
        }
    }

    private void applyCareerPreferencesPrivacy(FullProfileResponse response, UserProfilePrivacy privacy, UserPrincipal viewerPrincipal) {
        if (!privacy.isShowJobPreferences()) {
            response.setJobPreferences(null);
            response.setCareerGoals(Collections.emptyList());
            return;
        }

        // Only verified recruiters and company members with active recruiter signals may view career preferences
        boolean isRecruiter = viewerPrincipal != null && viewerPrincipal.getAuthorities() != null &&
                viewerPrincipal.getAuthorities().stream().anyMatch(a ->
                        a.getAuthority().equals("ROLE_RECRUITER") ||
                        a.getAuthority().equals("ROLE_COMPANY_ADMIN") ||
                        a.getAuthority().equals("ROLE_COMPANY_OWNER") ||
                        a.getAuthority().equals("ROLE_HIRING_MANAGER"));

        if (!isRecruiter || !privacy.isRecruiterSignal()) {
            // Redact sensitive compensation and private contact fields from job preferences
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

    private User findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));
    }

    private ProfilePrivacyResponse mapToResponse(UserProfilePrivacy entity) {
        return ProfilePrivacyResponse.builder()
                .userId(entity.getUserId())
                .visibilityMode(entity.getVisibilityMode())
                .showContactInfo(entity.isShowContactInfo())
                .showEmail(entity.isShowEmail())
                .showPhone(entity.isShowPhone())
                .showAddress(entity.isShowAddress())
                .showBirthday(entity.isShowBirthday())
                .showInstantMessaging(entity.isShowInstantMessaging())
                .showHeadline(entity.isShowHeadline())
                .showSummary(entity.isShowSummary())
                .showExperience(entity.isShowExperience())
                .showEducation(entity.isShowEducation())
                .showSkills(entity.isShowSkills())
                .showProjects(entity.isShowProjects())
                .showCertifications(entity.isShowCertifications())
                .showHonors(entity.isShowHonors())
                .showPublications(entity.isShowPublications())
                .showPatents(entity.isShowPatents())
                .showCourses(entity.isShowCourses())
                .showVolunteer(entity.isShowVolunteer())
                .showTestScores(entity.isShowTestScores())
                .showOrganizations(entity.isShowOrganizations())
                .showCauses(entity.isShowCauses())
                .showCareerBreaks(entity.isShowCareerBreaks())
                .showJobPreferences(entity.isShowJobPreferences())
                .showResumes(entity.isShowResumes())
                .showNetwork(entity.isShowNetwork())
                .recruiterSignal(entity.isRecruiterSignal())
                .shareUpdates(entity.isShareUpdates())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
