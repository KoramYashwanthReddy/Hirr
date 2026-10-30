package com.hyrrapp.modules.candidate.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.user.dto.onboarding.ProfileCompletionResponse;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.user.service.ProfileCompletionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateProfileServiceImpl implements CandidateProfileService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserExperienceProfileRepository experienceProfileRepository;
    private final UserJobPreferenceRepository jobPreferenceRepository;
    private final UserProfilePrivacyRepository privacyRepository;
    private final UserSkillRepository userSkillRepository;
    private final SkillRepository skillRepository;
    private final UserExperienceRepository experienceRepository;
    private final UserEducationRepository educationRepository;
    private final UserCertificationRepository certificationRepository;
    private final UserProjectRepository projectRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ProfileCompletionService profileCompletionService;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    private final ObjectProvider<CacheManager> cacheManagerProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private JobApplicationRepository jobApplicationRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private InterviewRepository interviewRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private JobOfferRepository jobOfferRepository;

    public void setJobApplicationRepository(JobApplicationRepository jobApplicationRepository) {
        this.jobApplicationRepository = jobApplicationRepository;
    }

    public void setInterviewRepository(InterviewRepository interviewRepository) {
        this.interviewRepository = interviewRepository;
    }

    public void setJobOfferRepository(JobOfferRepository jobOfferRepository) {
        this.jobOfferRepository = jobOfferRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateProfileDto getMyProfile(UserPrincipal principal) {
        User user = resolveUser(principal);
        return buildCandidateProfileDto(user, true);
    }

    @Override
    @Transactional
    public CandidateProfileDto initializeMyProfile(UserPrincipal principal) {
        User user = resolveUser(principal);
        userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> userProfileRepository.save(UserProfile.builder()
                        .user(user)
                        .firstName(user.getFirstName() != null ? user.getFirstName() : "")
                        .lastName(user.getLastName() != null ? user.getLastName() : "")
                        .country("India")
                        .state("Karnataka")
                        .city("Bangalore")
                        .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                        .headline("Software Professional")
                        .build()));

        privacyRepository.findByUserId(user.getId())
                .orElseGet(() -> privacyRepository.save(UserProfilePrivacy.builder()
                        .user(user)
                        .visibilityMode(ProfileVisibilityMode.PUBLIC)
                        .showEmail(false)
                        .showPhone(false)
                        .recruiterSignal(true)
                        .build()));

        experienceProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> experienceProfileRepository.save(UserExperienceProfile.builder()
                        .user(user)
                        .experienceLevel(ExperienceLevel.THREE_TO_FIVE_YEARS)
                        .yearsOfExperience(BigDecimal.ZERO)
                        .build()));

        jobPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> jobPreferenceRepository.save(UserJobPreference.builder()
                        .user(user)
                        .jobCategory("Software Engineering")
                        .build()));

        evictProfileCaches(user.getId());
        return buildCandidateProfileDto(user, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateProfileDto getCandidateProfile(Long candidateId, UserPrincipal principal) {
        if (candidateId == null) {
            throw new BadRequestException("Candidate ID is required");
        }
        User targetUser = userRepository.findById(candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found with ID: " + candidateId));

        if (!targetUser.isActive() || targetUser.isDeleted()) {
            throw new ResourceNotFoundException("Candidate not found with ID: " + candidateId);
        }

        boolean isSelf = principal != null && targetUser.getId().equals(principal.getId());
        if (!isSelf) {
            enforceProfileVisibility(targetUser, principal);
        }

        return buildCandidateProfileDto(targetUser, isSelf);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateProfileDto getProfileByUserId(Long userId) {
        if (userId == null) {
            throw new BadRequestException("User ID is required");
        }
        User targetUser = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate user not found with ID: " + userId));

        return buildCandidateProfileDto(targetUser, true);
    }

    @Override
    @Transactional
    public CandidateProfileDto updateMyProfile(UserPrincipal principal, CandidateProfileUpdateRequest request) {
        User user = resolveUser(principal);
        UserProfile profile = userProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> UserProfile.builder()
                        .user(user)
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .country("India")
                        .state("Karnataka")
                        .city("Bangalore")
                        .currentStatus(UserStatus.WORKING_PROFESSIONAL)
                        .build());

        if (request.getHeadline() != null) {
            profile.setHeadline(request.getHeadline().trim());
        }
        if (request.getSummary() != null) {
            profile.setAboutSummary(request.getSummary().trim());
        }
        if (request.getCurrentJobTitle() != null) {
            profile.setCurrentPosition(request.getCurrentJobTitle().trim());
        }
        if (request.getCurrentStatus() != null && !request.getCurrentStatus().isBlank()) {
            profile.setCurrentStatus(UserStatus.fromString(request.getCurrentStatus()));
        }
        if (request.getPhone() != null) {
            profile.setPhone(request.getPhone().trim());
        }
        if (request.getCity() != null) {
            profile.setCity(request.getCity().trim());
        }
        if (request.getCountry() != null) {
            profile.setCountry(request.getCountry().trim());
        }
        if (request.getWebsiteUrl() != null) {
            profile.setWebsiteUrl(validateUrl(request.getWebsiteUrl()));
        }
        if (request.getLinkedinUrl() != null) {
            profile.setCustomUrl(validateUrl(request.getLinkedinUrl()));
        }
        userProfileRepository.save(profile);

        // Update experience profile if years of experience or current job title supplied
        if (request.getTotalYearsOfExperience() != null || request.getCurrentJobTitle() != null) {
            UserExperienceProfile expProf = experienceProfileRepository.findByUserId(user.getId())
                    .orElseGet(() -> UserExperienceProfile.builder()
                            .user(user)
                            .experienceLevel(ExperienceLevel.THREE_TO_FIVE_YEARS)
                            .build());

            if (request.getTotalYearsOfExperience() != null) {
                if (request.getTotalYearsOfExperience() < 0) {
                    throw new BadRequestException("Years of experience cannot be negative");
                }
                expProf.setYearsOfExperience(BigDecimal.valueOf(request.getTotalYearsOfExperience()));
            }
            if (request.getCurrentJobTitle() != null) {
                expProf.setCurrentJobTitle(request.getCurrentJobTitle().trim());
            }
            experienceProfileRepository.save(expProf);
        }

        // Update Job Preferences if provided
        if (request.getPreferredEmploymentTypes() != null || request.getPreferredWorkArrangements() != null || request.getPreferredLocations() != null) {
            UserJobPreference pref = jobPreferenceRepository.findByUserId(user.getId())
                    .orElseGet(() -> UserJobPreference.builder()
                            .user(user)
                            .jobCategory("Software Engineering")
                            .build());

            if (request.getPreferredEmploymentTypes() != null) {
                pref.setEmploymentTypes(new HashSet<>(request.getPreferredEmploymentTypes()));
            }
            if (request.getPreferredWorkArrangements() != null) {
                pref.setWorkModes(new HashSet<>(request.getPreferredWorkArrangements()));
            }
            if (request.getPreferredLocations() != null) {
                pref.setPreferredLocations(new HashSet<>(request.getPreferredLocations()));
            }
            jobPreferenceRepository.save(pref);
        }

        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.profile.updated", user.getId(), Map.of(
                "candidateId", user.getId(),
                "headline", profile.getHeadline() != null ? profile.getHeadline() : "",
                "updatedAt", LocalDateTime.now().toString()
        ));

        return buildCandidateProfileDto(user, true);
    }

    @Override
    @Transactional
    public CandidateProfileDto updateMyVisibility(UserPrincipal principal, CandidateProfileVisibilityRequest request) {
        User user = resolveUser(principal);
        if (request.getVisibilityMode() == null || request.getVisibilityMode().isBlank()) {
            throw new BadRequestException("Visibility mode is required");
        }

        String rawMode = request.getVisibilityMode().trim().toUpperCase();
        ProfileVisibilityMode targetMode;
        if (rawMode.contains("PRIVATE")) {
            targetMode = ProfileVisibilityMode.PRIVATE;
        } else if (rawMode.contains("AUTH") || rawMode.contains("RECRUIT") || rawMode.contains("REGISTERED")) {
            targetMode = ProfileVisibilityMode.AUTHENTICATED;
        } else {
            targetMode = ProfileVisibilityMode.PUBLIC;
        }

        UserProfilePrivacy privacy = privacyRepository.findByUserId(user.getId())
                .orElseGet(() -> UserProfilePrivacy.builder().user(user).build());
        privacy.setVisibilityMode(targetMode);
        privacyRepository.save(privacy);

        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.profile.visibility_changed", user.getId(), Map.of(
                "candidateId", user.getId(),
                "visibilityMode", targetMode.name()
        ));

        return buildCandidateProfileDto(user, true);
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileCompletionResponse getMyCompleteness(UserPrincipal principal) {
        User user = resolveUser(principal);
        return profileCompletionService.calculateProfileCompletion(user.getId());
    }

    // ==========================================
    // PRIVACY SETTINGS
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public CandidatePrivacySettingsDto getMyPrivacySettings(UserPrincipal principal) {
        User user = resolveUser(principal);
        UserProfilePrivacy privacy = privacyRepository.findByUserId(user.getId())
                .orElseGet(() -> UserProfilePrivacy.builder().user(user).build());

        return CandidatePrivacySettingsDto.builder()
                .candidateId(user.getId())
                .visibilityMode(privacy.getVisibilityMode() != null ? privacy.getVisibilityMode().name() : "PUBLIC")
                .showEmail(privacy.isShowEmail())
                .showPhone(privacy.isShowPhone())
                .showResumes(privacy.isShowResumes())
                .allowRecruiterDiscovery(privacy.isRecruiterSignal())
                .shareUpdates(privacy.isShareUpdates())
                .updatedAt(privacy.getUpdatedAt() != null ? privacy.getUpdatedAt() : LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public CandidatePrivacySettingsDto updateMyPrivacySettings(UserPrincipal principal, CandidatePrivacySettingsDto dto) {
        User user = resolveUser(principal);
        UserProfilePrivacy privacy = privacyRepository.findByUserId(user.getId())
                .orElseGet(() -> UserProfilePrivacy.builder().user(user).build());

        if (dto.getVisibilityMode() != null && !dto.getVisibilityMode().isBlank()) {
            String raw = dto.getVisibilityMode().trim().toUpperCase();
            if (raw.contains("PRIVATE")) {
                privacy.setVisibilityMode(ProfileVisibilityMode.PRIVATE);
            } else if (raw.contains("AUTH") || raw.contains("RECRUIT")) {
                privacy.setVisibilityMode(ProfileVisibilityMode.AUTHENTICATED);
            } else {
                privacy.setVisibilityMode(ProfileVisibilityMode.PUBLIC);
            }
        }
        if (dto.getShowEmail() != null) {
            privacy.setShowEmail(dto.getShowEmail());
        }
        if (dto.getShowPhone() != null) {
            privacy.setShowPhone(dto.getShowPhone());
        }
        if (dto.getShowResumes() != null) {
            privacy.setShowResumes(dto.getShowResumes());
        }
        if (dto.getAllowRecruiterDiscovery() != null) {
            privacy.setRecruiterSignal(dto.getAllowRecruiterDiscovery());
        }
        if (dto.getShareUpdates() != null) {
            privacy.setShareUpdates(dto.getShareUpdates());
        }

        UserProfilePrivacy saved = privacyRepository.save(privacy);
        evictProfileCaches(user.getId());
        return CandidatePrivacySettingsDto.builder()
                .candidateId(user.getId())
                .visibilityMode(saved.getVisibilityMode() != null ? saved.getVisibilityMode().name() : "PUBLIC")
                .showEmail(saved.isShowEmail())
                .showPhone(saved.isShowPhone())
                .showResumes(saved.isShowResumes())
                .allowRecruiterDiscovery(saved.isRecruiterSignal())
                .shareUpdates(saved.isShareUpdates())
                .updatedAt(saved.getUpdatedAt() != null ? saved.getUpdatedAt() : LocalDateTime.now())
                .build();
    }

    // ==========================================
    // RECRUITMENT RECORD RELATIONSHIPS (REC-008)
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public List<CandidateApplicationSummaryDto> getMyApplications(UserPrincipal principal) {
        User user = resolveUser(principal);
        if (jobApplicationRepository == null) {
            return Collections.emptyList();
        }
        List<JobApplication> apps = jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        return apps.stream()
                .map(this::mapToCandidateApplicationSummary)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateApplicationSummaryDto getMyApplicationById(UserPrincipal principal, Long applicationId) {
        User user = resolveUser(principal);
        if (applicationId == null) {
            throw new BadRequestException("Application ID is required");
        }
        if (jobApplicationRepository == null) {
            throw new ResourceNotFoundException("Application not found with ID: " + applicationId);
        }
        JobApplication app = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with ID: " + applicationId));

        // Ownership enforcement: candidate can only view their own applications
        if (!app.getUserId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to view this application");
        }

        return mapToCandidateApplicationSummary(app);
    }

    private CandidateApplicationSummaryDto mapToCandidateApplicationSummary(JobApplication app) {
        String milestone = deriveMilestoneStage(app.getStatus());

        // Check for upcoming interview
        boolean hasUpcoming = false;
        LocalDateTime upcomingDt = null;
        String interviewType = null;
        if (interviewRepository != null) {
            List<Interview> interviews = interviewRepository.findByApplicationIdOrderByScheduledAtAsc(app.getId());
            LocalDateTime now = LocalDateTime.now();
            Optional<Interview> nextInterview = interviews.stream()
                    .filter(i -> i.getScheduledAt() != null && i.getScheduledAt().isAfter(now))
                    .filter(i -> i.getStatus() != InterviewStatus.CANCELLED)
                    .findFirst();
            if (nextInterview.isPresent()) {
                hasUpcoming = true;
                upcomingDt = nextInterview.get().getScheduledAt();
                interviewType = nextInterview.get().getInterviewType() != null ? nextInterview.get().getInterviewType().name() : null;
            }
        }

        // Check for offer
        boolean offerExtended = false;
        String offerStatus = null;
        if (jobOfferRepository != null) {
            Optional<JobOffer> offerOpt = jobOfferRepository.findByApplicationId(app.getId());
            if (offerOpt.isPresent()) {
                JobOffer offer = offerOpt.get();
                // Candidates only see offers that are extended, accepted, rejected, or expired (not internal drafts)
                if (offer.getStatus() == OfferStatus.EXTENDED || offer.getStatus() == OfferStatus.ACCEPTED ||
                        offer.getStatus() == OfferStatus.REJECTED || offer.getStatus() == OfferStatus.EXPIRED) {
                    offerExtended = true;
                    offerStatus = offer.getStatus().name();
                }
            }
        }

        return CandidateApplicationSummaryDto.builder()
                .applicationId(app.getId())
                .jobId(app.getJobId())
                .jobTitle(app.getJobTitle())
                .companyId(app.getCompanyId())
                .companyName(app.getCompanyName())
                .location(app.getLocation())
                .employmentType(app.getEmploymentType() != null ? app.getEmploymentType().name() : null)
                .appliedDate(app.getAppliedDate())
                .status(app.getStatus())
                .milestoneStage(milestone)
                .hasUpcomingInterview(hasUpcoming)
                .upcomingInterviewScheduledAt(upcomingDt)
                .upcomingInterviewType(interviewType)
                .offerExtended(offerExtended)
                .offerStatus(offerStatus)
                .isWithdrawn(app.getWithdrawnAt() != null || app.getStatus() == ApplicationStatus.WITHDRAWN)
                .withdrawnAt(app.getWithdrawnAt())
                .createdAt(app.getCreatedAt())
                .updatedAt(app.getUpdatedAt())
                .build();
    }

    private String deriveMilestoneStage(ApplicationStatus status) {
        if (status == null) return "Application Submitted";
        return switch (status) {
            case APPLIED -> "Application Submitted";
            case SCREENING -> "In Screening Review";
            case SHORTLISTED -> "Shortlisted";
            case INTERVIEW -> "Interview Stage";
            case OFFER -> "Offer Extended";
            case HIRED -> "Hired";
            case WITHDRAWN -> "Application Withdrawn";
            case REJECTED -> "Application Concluded";
            default -> "Under Review";
        };
    }

    // ==========================================
    // SKILLS
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public List<CandidateSkillDto> getMySkills(UserPrincipal principal) {
        User user = resolveUser(principal);
        return userSkillRepository.findByUserId(user.getId()).stream()
                .map(this::mapToSkillDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CandidateSkillDto addSkill(UserPrincipal principal, CandidateSkillDto dto) {
        User user = resolveUser(principal);
        if (dto.getSkillName() == null || dto.getSkillName().isBlank()) {
            throw new BadRequestException("Skill name is required");
        }
        String normalized = dto.getSkillName().trim().toLowerCase();

        boolean duplicate = userSkillRepository.findByUserId(user.getId()).stream()
                .anyMatch(s -> s.getSkill() != null && s.getSkill().getName() != null && s.getSkill().getName().trim().equalsIgnoreCase(normalized));
        if (duplicate) {
            throw new BadRequestException("Skill '" + dto.getSkillName().trim() + "' is already added to your profile");
        }

        Skill skillMaster = skillRepository.findByNameIgnoreCase(dto.getSkillName().trim())
                .orElseGet(() -> skillRepository.save(Skill.builder()
                        .name(dto.getSkillName().trim())
                        .category("TECHNICAL")
                        .build()));

        UserSkill userSkill = UserSkill.builder()
                .user(user)
                .skill(skillMaster)
                .yearsOfExperience(dto.getExperienceYears() != null ? dto.getExperienceYears().doubleValue() : 1.0)
                .proficiencyLevel(dto.getProficiencyLevel() != null ? dto.getProficiencyLevel().trim() : "INTERMEDIATE")
                .primary(Boolean.TRUE.equals(dto.getPrimary()))
                .build();

        UserSkill saved = userSkillRepository.save(userSkill);
        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.skills.updated", user.getId(), Map.of(
                "candidateId", user.getId(),
                "action", "SKILL_ADDED",
                "skillName", dto.getSkillName().trim()
        ));
        return mapToSkillDto(saved);
    }

    @Override
    @Transactional
    public CandidateSkillDto updateSkill(UserPrincipal principal, Long skillId, CandidateSkillDto dto) {
        User user = resolveUser(principal);
        UserSkill skill = userSkillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + skillId));
        if (!skill.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this skill");
        }

        if (dto.getSkillName() != null && !dto.getSkillName().isBlank()) {
            if (skill.getSkill() != null) {
                skill.getSkill().setName(dto.getSkillName().trim());
            }
        }
        if (dto.getExperienceYears() != null) {
            skill.setYearsOfExperience(dto.getExperienceYears().doubleValue());
        }
        if (dto.getProficiencyLevel() != null) {
            skill.setProficiencyLevel(dto.getProficiencyLevel().trim());
        }
        if (dto.getPrimary() != null) {
            skill.setPrimary(dto.getPrimary());
        }

        UserSkill saved = userSkillRepository.save(skill);
        evictProfileCaches(user.getId());
        return mapToSkillDto(saved);
    }

    @Override
    @Transactional
    public void deleteSkill(UserPrincipal principal, Long skillId) {
        User user = resolveUser(principal);
        UserSkill skill = userSkillRepository.findById(skillId)
                .orElseThrow(() -> new ResourceNotFoundException("Skill not found with ID: " + skillId));
        if (!skill.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this skill");
        }
        userSkillRepository.delete(skill);
        evictProfileCaches(user.getId());
    }

    // ==========================================
    // EMPLOYMENT
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public List<CandidateEmploymentDto> getMyEmploymentHistory(UserPrincipal principal) {
        User user = resolveUser(principal);
        return experienceRepository.findByUserIdOrderByStartYearDesc(user.getId()).stream()
                .map(this::mapToEmploymentDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CandidateEmploymentDto addEmployment(UserPrincipal principal, CandidateEmploymentDto dto) {
        User user = resolveUser(principal);
        validateEmploymentDates(dto);

        int startYr = dto.getStartDate() != null ? dto.getStartDate().getYear() : (dto.getEndDate() != null ? dto.getEndDate().getYear() : 2022);
        Integer endYr = (Boolean.TRUE.equals(dto.getCurrent()) || dto.getEndDate() == null) ? null : dto.getEndDate().getYear();

        UserExperience exp = UserExperience.builder()
                .user(user)
                .companyName(dto.getCompanyName().trim())
                .title(dto.getJobTitle().trim())
                .employmentType(dto.getEmploymentType() != null ? dto.getEmploymentType().trim() : "FULL_TIME")
                .location(dto.getLocation() != null ? dto.getLocation().trim() : null)
                .currentlyWorking(Boolean.TRUE.equals(dto.getCurrent()))
                .startYear(startYr)
                .startMonth(dto.getStartDate() != null ? dto.getStartDate().getMonth().name() : "JANUARY")
                .endYear(endYr)
                .endMonth((dto.getEndDate() != null && !Boolean.TRUE.equals(dto.getCurrent())) ? dto.getEndDate().getMonth().name() : null)
                .description(dto.getDescription() != null ? dto.getDescription().trim() : null)
                .skills(dto.getAchievements() != null ? dto.getAchievements().trim() : null)
                .build();

        UserExperience saved = experienceRepository.save(exp);
        evictProfileCaches(user.getId());
        publishCandidateEvent("candidate.profile.updated", user.getId(), Map.of(
                "candidateId", user.getId(),
                "action", "EMPLOYMENT_ADDED",
                "company", exp.getCompanyName()
        ));
        return mapToEmploymentDto(saved);
    }

    @Override
    @Transactional
    public CandidateEmploymentDto updateEmployment(UserPrincipal principal, Long id, CandidateEmploymentDto dto) {
        User user = resolveUser(principal);
        UserExperience exp = experienceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employment record not found with ID: " + id));
        if (!exp.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this employment record");
        }
        validateEmploymentDates(dto);

        if (dto.getCompanyName() != null) exp.setCompanyName(dto.getCompanyName().trim());
        if (dto.getJobTitle() != null) exp.setTitle(dto.getJobTitle().trim());
        if (dto.getEmploymentType() != null) exp.setEmploymentType(dto.getEmploymentType().trim());
        if (dto.getLocation() != null) exp.setLocation(dto.getLocation().trim());
        if (dto.getCurrent() != null) {
            exp.setCurrentlyWorking(dto.getCurrent());
            if (Boolean.TRUE.equals(dto.getCurrent())) {
                exp.setEndYear(null);
                exp.setEndMonth(null);
            }
        }
        if (dto.getStartDate() != null) {
            exp.setStartYear(dto.getStartDate().getYear());
            exp.setStartMonth(dto.getStartDate().getMonth().name());
        }
        if (!Boolean.TRUE.equals(exp.getCurrentlyWorking()) && dto.getEndDate() != null) {
            exp.setEndYear(dto.getEndDate().getYear());
            exp.setEndMonth(dto.getEndDate().getMonth().name());
        }
        if (dto.getDescription() != null) exp.setDescription(dto.getDescription().trim());
        if (dto.getAchievements() != null) exp.setSkills(dto.getAchievements().trim());

        UserExperience saved = experienceRepository.save(exp);
        evictProfileCaches(user.getId());
        return mapToEmploymentDto(saved);
    }

    @Override
    @Transactional
    public void deleteEmployment(UserPrincipal principal, Long id) {
        User user = resolveUser(principal);
        UserExperience exp = experienceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employment record not found with ID: " + id));
        if (!exp.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this employment record");
        }
        experienceRepository.delete(exp);
        evictProfileCaches(user.getId());
    }

    // ==========================================
    // EDUCATION
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public List<CandidateEducationDto> getMyEducationHistory(UserPrincipal principal) {
        User user = resolveUser(principal);
        return educationRepository.findByUserIdOrderByStartYearDesc(user.getId()).stream()
                .map(this::mapToEducationDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CandidateEducationDto addEducation(UserPrincipal principal, CandidateEducationDto dto) {
        User user = resolveUser(principal);
        validateEducationYears(dto.getStartYear(), dto.getEndYear());

        UserEducation edu = UserEducation.builder()
                .user(user)
                .school(dto.getInstitution().trim())
                .degree(dto.getDegree().trim())
                .fieldOfStudy(dto.getFieldOfStudy() != null ? dto.getFieldOfStudy().trim() : null)
                .startYear(dto.getStartYear() != null ? dto.getStartYear() : 2020)
                .endYear(dto.getEndYear())
                .grade(dto.getGrade() != null ? dto.getGrade().trim() : null)
                .description(dto.getDescription() != null ? dto.getDescription().trim() : null)
                .build();

        UserEducation saved = educationRepository.save(edu);
        evictProfileCaches(user.getId());
        return mapToEducationDto(saved);
    }

    @Override
    @Transactional
    public CandidateEducationDto updateEducation(UserPrincipal principal, Long id, CandidateEducationDto dto) {
        User user = resolveUser(principal);
        UserEducation edu = educationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Education record not found with ID: " + id));
        if (!edu.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this education record");
        }
        validateEducationYears(dto.getStartYear(), dto.getEndYear());

        if (dto.getInstitution() != null) edu.setSchool(dto.getInstitution().trim());
        if (dto.getDegree() != null) edu.setDegree(dto.getDegree().trim());
        if (dto.getFieldOfStudy() != null) edu.setFieldOfStudy(dto.getFieldOfStudy().trim());
        if (dto.getStartYear() != null) edu.setStartYear(dto.getStartYear());
        if (dto.getEndYear() != null) edu.setEndYear(dto.getEndYear());
        if (dto.getGrade() != null) edu.setGrade(dto.getGrade().trim());
        if (dto.getDescription() != null) edu.setDescription(dto.getDescription().trim());

        UserEducation saved = educationRepository.save(edu);
        evictProfileCaches(user.getId());
        return mapToEducationDto(saved);
    }

    @Override
    @Transactional
    public void deleteEducation(UserPrincipal principal, Long id) {
        User user = resolveUser(principal);
        UserEducation edu = educationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Education record not found with ID: " + id));
        if (!edu.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this education record");
        }
        educationRepository.delete(edu);
        evictProfileCaches(user.getId());
    }

    // ==========================================
    // CERTIFICATIONS
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public List<CandidateCertificationDto> getMyCertifications(UserPrincipal principal) {
        User user = resolveUser(principal);
        return certificationRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(this::mapToCertificationDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CandidateCertificationDto addCertification(UserPrincipal principal, CandidateCertificationDto dto) {
        User user = resolveUser(principal);

        Integer issueYr = dto.getIssueDate() != null ? dto.getIssueDate().getYear() : 2023;
        String issueMo = dto.getIssueDate() != null ? dto.getIssueDate().getMonth().name() : "JANUARY";
        Integer expYr = dto.getExpirationDate() != null ? dto.getExpirationDate().getYear() : null;
        String expMo = dto.getExpirationDate() != null ? dto.getExpirationDate().getMonth().name() : null;

        UserCertification cert = UserCertification.builder()
                .user(user)
                .name(dto.getName().trim())
                .issuingOrganization(dto.getIssuingOrganization().trim())
                .issueYear(issueYr)
                .issueMonth(issueMo)
                .expirationYear(expYr)
                .expirationMonth(expMo)
                .credentialId(dto.getCredentialId() != null ? dto.getCredentialId().trim() : null)
                .credentialUrl(dto.getCredentialUrl() != null ? validateUrl(dto.getCredentialUrl()) : null)
                .build();

        UserCertification saved = certificationRepository.save(cert);
        evictProfileCaches(user.getId());
        return mapToCertificationDto(saved);
    }

    @Override
    @Transactional
    public CandidateCertificationDto updateCertification(UserPrincipal principal, Long id, CandidateCertificationDto dto) {
        User user = resolveUser(principal);
        UserCertification cert = certificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Certification not found with ID: " + id));
        if (!cert.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this certification");
        }

        if (dto.getName() != null) cert.setName(dto.getName().trim());
        if (dto.getIssuingOrganization() != null) cert.setIssuingOrganization(dto.getIssuingOrganization().trim());
        if (dto.getIssueDate() != null) {
            cert.setIssueYear(dto.getIssueDate().getYear());
            cert.setIssueMonth(dto.getIssueDate().getMonth().name());
        }
        if (dto.getExpirationDate() != null) {
            cert.setExpirationYear(dto.getExpirationDate().getYear());
            cert.setExpirationMonth(dto.getExpirationDate().getMonth().name());
        }
        if (dto.getCredentialId() != null) cert.setCredentialId(dto.getCredentialId().trim());
        if (dto.getCredentialUrl() != null) cert.setCredentialUrl(validateUrl(dto.getCredentialUrl()));

        UserCertification saved = certificationRepository.save(cert);
        evictProfileCaches(user.getId());
        return mapToCertificationDto(saved);
    }

    @Override
    @Transactional
    public void deleteCertification(UserPrincipal principal, Long id) {
        User user = resolveUser(principal);
        UserCertification cert = certificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Certification not found with ID: " + id));
        if (!cert.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this certification");
        }
        certificationRepository.delete(cert);
        evictProfileCaches(user.getId());
    }

    // ==========================================
    // PROJECTS
    // ==========================================
    @Override
    @Transactional(readOnly = true)
    public List<CandidateProjectDto> getMyProjects(UserPrincipal principal) {
        User user = resolveUser(principal);
        return projectRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(this::mapToProjectDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CandidateProjectDto addProject(UserPrincipal principal, CandidateProjectDto dto) {
        User user = resolveUser(principal);
        UserProject project = UserProject.builder()
                .user(user)
                .name(dto.getTitle().trim())
                .description(dto.getDescription() != null ? dto.getDescription().trim() : null)
                .associatedWith(dto.getRole() != null ? dto.getRole().trim() : null)
                .skills(dto.getTechnologies() != null ? dto.getTechnologies().trim() : null)
                .projectUrl(dto.getProjectUrl() != null ? validateUrl(dto.getProjectUrl()) : null)
                .startYear(dto.getStartYear() != null ? dto.getStartYear() : 2023)
                .endYear(dto.getEndYear())
                .build();

        UserProject saved = projectRepository.save(project);
        evictProfileCaches(user.getId());
        return mapToProjectDto(saved);
    }

    @Override
    @Transactional
    public CandidateProjectDto updateProject(UserPrincipal principal, Long id, CandidateProjectDto dto) {
        User user = resolveUser(principal);
        UserProject project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + id));
        if (!project.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to modify this project");
        }

        if (dto.getTitle() != null) project.setName(dto.getTitle().trim());
        if (dto.getDescription() != null) project.setDescription(dto.getDescription().trim());
        if (dto.getRole() != null) project.setAssociatedWith(dto.getRole().trim());
        if (dto.getTechnologies() != null) project.setSkills(dto.getTechnologies().trim());
        if (dto.getProjectUrl() != null) project.setProjectUrl(validateUrl(dto.getProjectUrl()));
        if (dto.getStartYear() != null) project.setStartYear(dto.getStartYear());
        if (dto.getEndYear() != null) project.setEndYear(dto.getEndYear());

        UserProject saved = projectRepository.save(project);
        evictProfileCaches(user.getId());
        return mapToProjectDto(saved);
    }

    @Override
    @Transactional
    public void deleteProject(UserPrincipal principal, Long id) {
        User user = resolveUser(principal);
        UserProject project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with ID: " + id));
        if (!project.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to delete this project");
        }
        projectRepository.delete(project);
        evictProfileCaches(user.getId());
    }

    // ==========================================
    // HELPERS & VALIDATION
    // ==========================================
    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getUsername() == null) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Authentication required");
        }
        User user = userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated candidate not found"));
        if (!user.isActive() || user.isDeleted()) {
            throw new com.hyrrapp.common.exception.UnauthorizedException("Candidate account is suspended or inactive");
        }
        return user;
    }

    private void enforceProfileVisibility(User targetUser, UserPrincipal viewer) {
        UserProfilePrivacy privacy = privacyRepository.findByUserId(targetUser.getId())
                .orElse(null);
        ProfileVisibilityMode mode = privacy != null && privacy.getVisibilityMode() != null
                ? privacy.getVisibilityMode()
                : ProfileVisibilityMode.PUBLIC;

        if (mode == ProfileVisibilityMode.PRIVATE) {
            throw new AccessDeniedException("This candidate profile is private");
        }

        if (mode == ProfileVisibilityMode.AUTHENTICATED) {
            if (viewer == null) {
                throw new AccessDeniedException("Authentication required to view this candidate profile");
            }
        }
    }

    private void validateEmploymentDates(CandidateEmploymentDto dto) {
        if (dto.getStartDate() != null && dto.getEndDate() != null) {
            if (dto.getEndDate().isBefore(dto.getStartDate())) {
                throw new BadRequestException("Employment end date cannot precede start date");
            }
        }
    }

    private void validateEducationYears(Integer startYear, Integer endYear) {
        if (startYear != null && endYear != null) {
            if (endYear < startYear) {
                throw new BadRequestException("Education completion year cannot precede start year");
            }
        }
    }

    private String validateUrl(String url) {
        if (url == null || url.isBlank()) return null;
        String trimmed = url.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            return "https://" + trimmed;
        }
        return trimmed;
    }

    private CandidateProfileDto buildCandidateProfileDto(User user, boolean includePrivateDetails) {
        UserProfile profile = userProfileRepository.findByUserId(user.getId()).orElse(null);
        UserExperienceProfile expProf = experienceProfileRepository.findByUserId(user.getId()).orElse(null);
        UserJobPreference pref = jobPreferenceRepository.findByUserId(user.getId()).orElse(null);
        UserProfilePrivacy privacy = privacyRepository.findByUserId(user.getId()).orElse(null);

        int completeness = profileCompletionService.getCompletionPercentage(user.getId());

        List<CandidateSkillDto> skills = userSkillRepository.findByUserId(user.getId()).stream()
                .map(this::mapToSkillDto)
                .collect(Collectors.toList());

        List<CandidateEmploymentDto> employments = experienceRepository.findByUserIdOrderByStartYearDesc(user.getId()).stream()
                .map(this::mapToEmploymentDto)
                .collect(Collectors.toList());

        List<CandidateEducationDto> educations = educationRepository.findByUserIdOrderByStartYearDesc(user.getId()).stream()
                .map(this::mapToEducationDto)
                .collect(Collectors.toList());

        List<CandidateCertificationDto> certifications = certificationRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(this::mapToCertificationDto)
                .collect(Collectors.toList());

        List<CandidateProjectDto> projects = projectRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(this::mapToProjectDto)
                .collect(Collectors.toList());

        List<CandidateResumeDto> resumes = Collections.emptyList();
        if (includePrivateDetails) {
            resumes = userDocumentRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(user.getId()).stream()
                    .filter(d -> "RESUME".equalsIgnoreCase(d.getCategory()))
                    .map(this::mapToResumeDto)
                    .collect(Collectors.toList());
        }

        Integer totalYears = (expProf != null && expProf.getYearsOfExperience() != null)
                ? expProf.getYearsOfExperience().intValue()
                : 0;
        String currentJobTitle = expProf != null && expProf.getCurrentJobTitle() != null
                ? expProf.getCurrentJobTitle()
                : (profile != null ? profile.getCurrentPosition() : null);

        List<String> preferredEmpTypes = pref != null && pref.getEmploymentTypes() != null
                ? new ArrayList<>(pref.getEmploymentTypes()) : Collections.emptyList();
        List<String> preferredWorkModes = pref != null && pref.getWorkModes() != null
                ? new ArrayList<>(pref.getWorkModes()) : Collections.emptyList();
        List<String> preferredLocations = pref != null && pref.getPreferredLocations() != null
                ? new ArrayList<>(pref.getPreferredLocations()) : Collections.emptyList();

        return CandidateProfileDto.builder()
                .candidateId(user.getId())
                .userId(user.getId())
                .email(includePrivateDetails ? user.getEmail() : null)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .fullName(user.getFirstName() + " " + user.getLastName())
                .headline(profile != null ? profile.getHeadline() : null)
                .summary(profile != null ? profile.getAboutSummary() : null)
                .currentJobTitle(currentJobTitle)
                .totalYearsOfExperience(totalYears)
                .currentStatus(profile != null && profile.getCurrentStatus() != null ? profile.getCurrentStatus().name() : null)
                .phone(includePrivateDetails && profile != null ? profile.getPhone() : null)
                .city(profile != null ? profile.getCity() : null)
                .country(profile != null ? profile.getCountry() : null)
                .websiteUrl(profile != null ? profile.getWebsiteUrl() : null)
                .linkedinUrl(profile != null ? profile.getCustomUrl() : null)
                .photoUrl(profile != null ? profile.getProfilePhotoUrl() : null)
                .coverPhotoUrl(profile != null ? profile.getCoverPhotoUrl() : null)
                .preferredEmploymentTypes(preferredEmpTypes)
                .preferredWorkArrangements(preferredWorkModes)
                .preferredLocations(preferredLocations)
                .completionPercentage(completeness)
                .visibility(privacy != null && privacy.getVisibilityMode() != null ? privacy.getVisibilityMode().name() : ProfileVisibilityMode.PUBLIC.name())
                .createdAt(profile != null ? profile.getCreatedAt() : user.getCreatedAt())
                .updatedAt(profile != null ? profile.getUpdatedAt() : user.getUpdatedAt())
                .skills(skills)
                .employments(employments)
                .educations(educations)
                .certifications(certifications)
                .projects(projects)
                .resumes(resumes)
                .build();
    }

    private CandidateSkillDto mapToSkillDto(UserSkill s) {
        return CandidateSkillDto.builder()
                .id(s.getId())
                .skillName(s.getSkill() != null ? s.getSkill().getName() : "")
                .normalizedSkillName(s.getSkill() != null && s.getSkill().getName() != null ? s.getSkill().getName().toLowerCase() : "")
                .experienceYears(s.getYearsOfExperience() != null ? s.getYearsOfExperience().intValue() : 1)
                .proficiencyLevel(s.getProficiencyLevel())
                .primary(s.isPrimary())
                .build();
    }

    private CandidateEmploymentDto mapToEmploymentDto(UserExperience exp) {
        LocalDate startDt = (exp.getStartYear() != null) ? LocalDate.of(exp.getStartYear(), 1, 1) : null;
        LocalDate endDt = (exp.getEndYear() != null) ? LocalDate.of(exp.getEndYear(), 1, 1) : null;
        return CandidateEmploymentDto.builder()
                .id(exp.getId())
                .companyName(exp.getCompanyName())
                .jobTitle(exp.getTitle())
                .employmentType(exp.getEmploymentType())
                .location(exp.getLocation())
                .startDate(startDt)
                .endDate(endDt)
                .current(Boolean.TRUE.equals(exp.getCurrentlyWorking()))
                .description(exp.getDescription())
                .achievements(exp.getSkills())
                .build();
    }

    private CandidateEducationDto mapToEducationDto(UserEducation edu) {
        return CandidateEducationDto.builder()
                .id(edu.getId())
                .institution(edu.getSchool())
                .degree(edu.getDegree())
                .fieldOfStudy(edu.getFieldOfStudy())
                .startYear(edu.getStartYear())
                .endYear(edu.getEndYear())
                .grade(edu.getGrade())
                .description(edu.getDescription())
                .build();
    }

    private CandidateCertificationDto mapToCertificationDto(UserCertification c) {
        LocalDate issueDt = (c.getIssueYear() != null) ? LocalDate.of(c.getIssueYear(), 1, 1) : null;
        LocalDate expDt = (c.getExpirationYear() != null) ? LocalDate.of(c.getExpirationYear(), 1, 1) : null;
        return CandidateCertificationDto.builder()
                .id(c.getId())
                .name(c.getName())
                .issuingOrganization(c.getIssuingOrganization())
                .issueDate(issueDt)
                .expirationDate(expDt)
                .credentialId(c.getCredentialId())
                .credentialUrl(c.getCredentialUrl())
                .build();
    }

    private CandidateProjectDto mapToProjectDto(UserProject p) {
        return CandidateProjectDto.builder()
                .id(p.getId())
                .title(p.getName())
                .description(p.getDescription())
                .role(p.getAssociatedWith())
                .technologies(p.getSkills())
                .projectUrl(p.getProjectUrl())
                .startYear(p.getStartYear())
                .endYear(p.getEndYear())
                .build();
    }

    private CandidateResumeDto mapToResumeDto(UserDocument doc) {
        return CandidateResumeDto.builder()
                .id(doc.getId())
                .candidateId(doc.getUser().getId())
                .originalFilename(doc.getOriginalFilename())
                .category(doc.getCategory())
                .mimeType(doc.getMimeType())
                .fileSize(doc.getFileSize())
                .fileChecksum(doc.getFileChecksum())
                .primary(Boolean.TRUE.equals(doc.getPrimary()))
                .version(doc.getVersion() != null ? doc.getVersion() : 1)
                .active(Boolean.TRUE.equals(doc.getActive()))
                .scanStatus(doc.getScanStatus() != null ? doc.getScanStatus() : "UNSCANNED")
                .parentDocumentId(doc.getParentDocumentId())
                .description(doc.getDescription())
                .createdAt(doc.getCreatedAt())
                .updatedAt(doc.getUpdatedAt())
                .downloadUri("/api/v1/candidates/me/resumes/" + doc.getId() + "/download")
                .build();
    }

    private void evictProfileCaches(Long userId) {
        try {
            CacheManager cacheManager = cacheManagerProvider.getIfAvailable();
            if (cacheManager != null) {
                var candidatesCache = cacheManager.getCache("hirr_candidates");
                if (candidatesCache != null) candidatesCache.evict(userId);
                var dashboardCache = cacheManager.getCache("hirr_dashboard");
                if (dashboardCache != null) dashboardCache.evict(userId);
            }
        } catch (Exception ex) {
            log.warn("Failed to evict candidate profile caches for userId {}: {}", userId, ex.getMessage());
        }
    }

    private void publishCandidateEvent(String eventType, Long candidateId, Map<String, Object> payload) {
        try {
            TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
            if (outboxService != null) {
                EventEnvelope envelope = EventEnvelope.builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .aggregateType("CANDIDATE_PROFILE")
                        .aggregateId(String.valueOf(candidateId))
                        .tenantId(null)
                        .correlationId(UUID.randomUUID().toString())
                        .payload(payload)
                        .occurredAt(Instant.now())
                        .build();
                outboxService.recordEnvelope(envelope);
            }
        } catch (Exception ex) {
            log.warn("Failed to publish outbox event {}: {}", eventType, ex.getMessage());
        }
    }
}
