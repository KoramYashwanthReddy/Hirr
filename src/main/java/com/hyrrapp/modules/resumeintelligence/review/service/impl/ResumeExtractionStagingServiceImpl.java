package com.hyrrapp.modules.resumeintelligence.review.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.*;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;
import com.hyrrapp.modules.resumeintelligence.review.engine.ReviewWorkflowStateMachine;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeReviewAuditEventEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewAuditAction;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeReviewAuditEventRepository;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ResumeExtractionStagingServiceImpl implements ResumeExtractionStagingService {

    private final ResumeExtractionStagingRepository stagingRepository;
    private final ResumeReviewAuditEventRepository auditRepository;
    private final ReviewWorkflowStateMachine stateMachine;
    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionService resumeVersionService;
    private final ObjectMapper objectMapper;

    // Upstream providers
    private final ObjectProvider<ResumeContactExtractionService> contactServiceProvider;
    private final ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    private final ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    private final ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    private final ObjectProvider<CandidateProfileService> candidateProfileServiceProvider;

    public ResumeExtractionStagingServiceImpl(
            ResumeExtractionStagingRepository stagingRepository,
            ResumeReviewAuditEventRepository auditRepository,
            ReviewWorkflowStateMachine stateMachine,
            UserDocumentRepository userDocumentRepository,
            UserRepository userRepository,
            ResumeVersionService resumeVersionService,
            ObjectMapper objectMapper,
            ObjectProvider<ResumeContactExtractionService> contactServiceProvider,
            ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider,
            ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider,
            ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider,
            ObjectProvider<CandidateProfileService> candidateProfileServiceProvider) {
        this.stagingRepository = stagingRepository;
        this.auditRepository = auditRepository;
        this.stateMachine = stateMachine;
        this.userDocumentRepository = userDocumentRepository;
        this.userRepository = userRepository;
        this.resumeVersionService = resumeVersionService;
        this.objectMapper = objectMapper;
        this.contactServiceProvider = contactServiceProvider;
        this.experienceServiceProvider = experienceServiceProvider;
        this.qualificationsServiceProvider = qualificationsServiceProvider;
        this.skillServiceProvider = skillServiceProvider;
        this.candidateProfileServiceProvider = candidateProfileServiceProvider;
    }

    @Override
    @Transactional
    public ResumeStagingProfileDto createOrGetStaging(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // Check if an existing staging record exists for this version
        Optional<ResumeExtractionStagingEntity> existingOpt = stagingRepository.findByResumeVersionId(version.getId());
        if (existingOpt.isPresent()) {
            return mapEntityToDto(existingOpt.get());
        }

        // Assemble raw extraction snapshot from upstream services
        StagedProfileData rawData = assembleExtractionSnapshot(principal, doc.getId());
        String rawJson = serializeJson(rawData);

        // Supersede any earlier active staging records for the same document
        List<ResumeExtractionStagingEntity> earlierStagings = stagingRepository.findByDocumentIdOrderByCreatedAtDesc(doc.getId());
        for (ResumeExtractionStagingEntity earlier : earlierStagings) {
            if (earlier.getStatus() != ReviewWorkflowStatus.SUPERSEDED) {
                stateMachine.transition(earlier, ReviewWorkflowStatus.SUPERSEDED);
                stagingRepository.save(earlier);
                recordAudit(earlier, version, user, ReviewAuditAction.REVIEW_SUPERSEDED,
                        earlier.getRevisionNumber(), "status", earlier.getStatus().name(), ReviewWorkflowStatus.SUPERSEDED.name(),
                        "Superseded by newer resume version staging");
            }
        }

        String stagingKey = "stage_" + doc.getId() + "_v" + (version.getVersionNumber() != null ? version.getVersionNumber() : 1)
                + "_" + UUID.randomUUID().toString().substring(0, 8);

        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .stagingKey(stagingKey)
                .resumeVersion(version)
                .document(doc)
                .candidate(user)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .revisionNumber(1)
                .rawExtractedJson(rawJson)
                .candidateEditedJson(rawJson)
                .conflictSummaryJson(serializeJson(detectProfileConflicts(principal, rawData)))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ResumeExtractionStagingEntity saved = stagingRepository.saveAndFlush(staging);

        recordAudit(saved, version, user, ReviewAuditAction.STAGING_CREATED, 1,
                "all", null, ReviewWorkflowStatus.PENDING_REVIEW.name(), "Extraction staging record initialized");

        return mapEntityToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeStagingProfileDto getStagingById(UserPrincipal principal, Long stagingId) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);
        return mapEntityToDto(staging);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeStagingProfileDto getStagingByVersionId(UserPrincipal principal, Long resumeVersionId) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findByResumeVersionId(resumeVersionId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found for version ID: " + resumeVersionId));

        authorizeStagingAccess(user, staging);
        return mapEntityToDto(staging);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeStagingProfileDto getLatestStagingForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeExtractionStagingEntity staging = stagingRepository.findTopByDocumentIdOrderByCreatedAtDesc(doc.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No staging records found for document ID: " + documentId));

        authorizeStagingAccess(user, staging);
        return mapEntityToDto(staging);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResumeStagingProfileDto> listMyStagings(UserPrincipal principal) {
        User user = resolveUser(principal);
        List<ResumeExtractionStagingEntity> list = stagingRepository.findByCandidateIdOrderByCreatedAtDesc(user.getId());
        return list.stream().map(this::mapEntityToDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ResumeStagingProfileDto startReview(UserPrincipal principal, Long stagingId) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);

        if (staging.getStatus() == ReviewWorkflowStatus.PENDING_REVIEW) {
            stateMachine.transition(staging, ReviewWorkflowStatus.IN_REVIEW);
            staging.setReviewedBy(user);
            staging.setUpdatedAt(LocalDateTime.now());
            stagingRepository.saveAndFlush(staging);

            recordAudit(staging, staging.getResumeVersion(), user, ReviewAuditAction.REVIEW_STARTED,
                    staging.getRevisionNumber(), "status", ReviewWorkflowStatus.PENDING_REVIEW.name(), ReviewWorkflowStatus.IN_REVIEW.name(),
                    "Candidate opened review workspace");
        }

        return mapEntityToDto(staging);
    }

    @Override
    @Transactional
    public ResumeStagingProfileDto saveDraft(UserPrincipal principal, Long stagingId, SaveReviewDraftRequest request) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);

        if (!staging.getStatus().canBeEdited()) {
            throw new BadRequestException("Staging record [" + stagingId + "] cannot be edited in status: " + staging.getStatus());
        }

        // Optimistic concurrency check
        if (request.getRevisionNumber() != null && request.getRevisionNumber() != staging.getRevisionNumber()) {
            throw new BadRequestException("Stale update conflict: Staging record has been updated to revision "
                    + staging.getRevisionNumber() + " (client provided " + request.getRevisionNumber() + ")");
        }

        // Validate draft corrections
        validateStagedData(request.getEditedData(), false);

        staging.setCandidateEditedJson(serializeJson(request.getEditedData()));
        staging.setRevisionNumber(staging.getRevisionNumber() + 1);
        staging.setConflictSummaryJson(serializeJson(detectProfileConflicts(principal, request.getEditedData())));
        staging.setUpdatedAt(LocalDateTime.now());

        if (staging.getStatus() != ReviewWorkflowStatus.DRAFT_SAVED) {
            stateMachine.transition(staging, ReviewWorkflowStatus.DRAFT_SAVED);
        }

        stagingRepository.saveAndFlush(staging);

        recordAudit(staging, staging.getResumeVersion(), user, ReviewAuditAction.DRAFT_SAVED,
                staging.getRevisionNumber(), "candidateEditedJson", null, null, "Candidate saved review draft");

        return mapEntityToDto(staging);
    }

    @Override
    @Transactional
    public ResumeStagingProfileDto submitReview(UserPrincipal principal, Long stagingId, SubmitReviewRequest request) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);

        if (!staging.getStatus().canBeSubmitted()) {
            throw new BadRequestException("Staging record [" + stagingId + "] cannot be submitted in status: " + staging.getStatus());
        }

        // Optimistic concurrency check
        if (request.getRevisionNumber() != null && request.getRevisionNumber() != staging.getRevisionNumber()) {
            throw new BadRequestException("Stale update conflict: Staging revision has changed to "
                    + staging.getRevisionNumber() + " (client provided " + request.getRevisionNumber() + ")");
        }

        StagedProfileData dataToSubmit;
        if (request.getEditedData() != null) {
            dataToSubmit = request.getEditedData();
            staging.setCandidateEditedJson(serializeJson(dataToSubmit));
        } else {
            dataToSubmit = deserializeJson(staging.getCandidateEditedJson(), StagedProfileData.class);
        }

        // Validate submission requirements strictly
        validateStagedData(dataToSubmit, true);

        staging.setRevisionNumber(staging.getRevisionNumber() + 1);
        staging.setConflictSummaryJson(serializeJson(detectProfileConflicts(principal, dataToSubmit)));
        staging.setUpdatedAt(LocalDateTime.now());
        staging.setReviewedBy(user);

        stateMachine.transition(staging, ReviewWorkflowStatus.SUBMITTED);
        stagingRepository.saveAndFlush(staging);

        recordAudit(staging, staging.getResumeVersion(), user, ReviewAuditAction.REVIEW_SUBMITTED,
                staging.getRevisionNumber(), "status", staging.getStatus().name(), ReviewWorkflowStatus.SUBMITTED.name(),
                "Candidate submitted reviewed resume information for final approval");

        return mapEntityToDto(staging);
    }

    @Override
    @Transactional
    public ResumeStagingProfileDto approveReview(UserPrincipal principal, Long stagingId, ApproveReviewRequest request) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);

        // Idempotency check: if already approved, return current approved state
        if (staging.getStatus() == ReviewWorkflowStatus.APPROVED) {
            log.info("Staging record [{}] is already APPROVED, returning idempotent result", stagingId);
            return mapEntityToDto(staging);
        }

        if (staging.getStatus() != ReviewWorkflowStatus.SUBMITTED
                && staging.getStatus() != ReviewWorkflowStatus.DRAFT_SAVED
                && staging.getStatus() != ReviewWorkflowStatus.PENDING_REVIEW
                && staging.getStatus() != ReviewWorkflowStatus.IN_REVIEW) {
            throw new BadRequestException("Staging record [" + stagingId + "] cannot be approved in status: "
                    + staging.getStatus());
        }

        // Deserialize reviewed data
        StagedProfileData approvedData;
        if (request != null && request.getApprovedData() != null) {
            approvedData = request.getApprovedData();
        } else {
            approvedData = deserializeJson(staging.getCandidateEditedJson(), StagedProfileData.class);
            if (approvedData == null) {
                approvedData = deserializeJson(staging.getRawExtractedJson(), StagedProfileData.class);
            }
        }

        // Atomic Publication to Candidate Profile
        publishToCandidateProfile(principal, staging.getCandidate(), approvedData);

        staging.setApprovedDataJson(serializeJson(approvedData));
        staging.setApprovedBy(user);
        staging.setRevisionNumber(staging.getRevisionNumber() + 1);
        staging.setUpdatedAt(LocalDateTime.now());

        stateMachine.transition(staging, ReviewWorkflowStatus.APPROVED);
        stagingRepository.saveAndFlush(staging);

        recordAudit(staging, staging.getResumeVersion(), user, ReviewAuditAction.REVIEW_APPROVED,
                staging.getRevisionNumber(), "status", ReviewWorkflowStatus.SUBMITTED.name(), ReviewWorkflowStatus.APPROVED.name(),
                request != null && request.getNotes() != null ? request.getNotes() : "Approved and published to candidate profile");

        recordAudit(staging, staging.getResumeVersion(), user, ReviewAuditAction.PROFILE_PUBLISHED,
                staging.getRevisionNumber(), "profile", null, "PUBLISHED",
                "Approved candidate fields atomically merged into authoritative candidate profile");

        return mapEntityToDto(staging);
    }

    @Override
    @Transactional
    public ResumeStagingProfileDto requestChanges(UserPrincipal principal, Long stagingId, RequestChangesRequest request) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);

        if (staging.getStatus() != ReviewWorkflowStatus.SUBMITTED && staging.getStatus() != ReviewWorkflowStatus.IN_REVIEW) {
            throw new BadRequestException("Cannot request changes on staging record in status: " + staging.getStatus());
        }

        if (request == null || request.getReason() == null || request.getReason().isBlank()) {
            throw new BadRequestException("Reason for requesting changes is required");
        }

        staging.setRejectionReason(request.getReason().trim());
        staging.setRevisionNumber(staging.getRevisionNumber() + 1);
        staging.setUpdatedAt(LocalDateTime.now());

        stateMachine.transition(staging, ReviewWorkflowStatus.CHANGES_REQUESTED);
        stagingRepository.saveAndFlush(staging);

        recordAudit(staging, staging.getResumeVersion(), user, ReviewAuditAction.CHANGES_REQUESTED,
                staging.getRevisionNumber(), "status", ReviewWorkflowStatus.SUBMITTED.name(), ReviewWorkflowStatus.CHANGES_REQUESTED.name(),
                request.getReason().trim());

        return mapEntityToDto(staging);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewAuditEventDto> getReviewHistory(UserPrincipal principal, Long stagingId) {
        User user = resolveUser(principal);
        ResumeExtractionStagingEntity staging = stagingRepository.findById(stagingId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with ID: " + stagingId));

        authorizeStagingAccess(user, staging);
        List<ResumeReviewAuditEventEntity> events = auditRepository.findByStagingIdOrderByCreatedAtDesc(stagingId);
        return events.stream().map(this::mapAuditEventToDto).collect(Collectors.toList());
    }

    // ==========================================
    // EXTRACTION SNAPSHOT ASSEMBLY
    // ==========================================
    private StagedProfileData assembleExtractionSnapshot(UserPrincipal principal, Long docId) {
        StagedPersonalInfoDto personalInfo = StagedPersonalInfoDto.builder().build();
        List<StagedEmploymentDto> employments = new ArrayList<>();
        List<StagedEducationDto> educations = new ArrayList<>();
        List<StagedSkillDto> skills = new ArrayList<>();
        List<StagedCertificationDto> certifications = new ArrayList<>();
        List<StagedProjectDto> projects = new ArrayList<>();
        List<StagedLanguageDto> languages = new ArrayList<>();

        // Contact
        ResumeContactExtractionService contactService = contactServiceProvider.getIfAvailable();
        if (contactService != null) {
            try {
                ExtractedContactProfileDto contact = contactService.getContactForDocument(principal, docId);
                if (contact != null) {
                    personalInfo.setFullName(contact.getFullName());
                    personalInfo.setEmail(contact.getPrimaryEmail());
                    personalInfo.setPhone(contact.getPrimaryPhone());
                    personalInfo.setCity(contact.getCity());
                    personalInfo.setCountry(contact.getCountry());
                    personalInfo.setLinkedinUrl(contact.getLinkedinUrl());
                    personalInfo.setGithubUrl(contact.getGithubUrl());
                    personalInfo.setPortfolioUrl(contact.getPortfolioUrl());
                }
            } catch (Exception ex) {
                log.debug("Contact extraction not available for staging: {}", ex.getMessage());
            }
        }

        // Experience
        ResumeExperienceExtractionService expService = experienceServiceProvider.getIfAvailable();
        if (expService != null) {
            try {
                ExtractedExperienceProfileDto exp = expService.getExperienceForDocument(principal, docId);
                if (exp != null && exp.getRecords() != null) {
                    int order = 1;
                    for (ExtractedExperienceRecordDto r : exp.getRecords()) {
                        String achievementsStr = (r.getAchievements() != null && !r.getAchievements().isEmpty())
                                ? String.join("\n", r.getAchievements())
                                : null;
                        if (achievementsStr != null && achievementsStr.length() > 1500) {
                            achievementsStr = achievementsStr.substring(0, 1500);
                        }
                        employments.add(StagedEmploymentDto.builder()
                                .companyName(r.getCompanyName())
                                .jobTitle(r.getJobTitle())
                                .employmentType(r.getEmploymentType() != null ? r.getEmploymentType().name() : null)
                                .location(r.getLocation())
                                .startDate(parseLocalDate(r.getStartDate()))
                                .endDate(parseLocalDate(r.getEndDate()))
                                .current(r.isCurrent())
                                .description(r.getDescription())
                                .achievements(achievementsStr)
                                .displayOrder(order++)
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Experience extraction not available for staging: {}", ex.getMessage());
            }
        }

        // Qualifications
        ResumeQualificationsExtractionService qualService = qualificationsServiceProvider.getIfAvailable();
        if (qualService != null) {
            try {
                ExtractedQualificationsProfileDto qual = qualService.getQualificationsForDocument(principal, docId);
                if (qual != null) {
                    if (qual.getEducationRecords() != null) {
                        int order = 1;
                        for (ExtractedEducationRecordDto ed : qual.getEducationRecords()) {
                            educations.add(StagedEducationDto.builder()
                                    .institution(ed.getInstitution())
                                    .degree(ed.getQualification() != null ? ed.getQualification() : ed.getDegreeType())
                                    .fieldOfStudy(ed.getFieldOfStudy())
                                    .startYear(parseYear(ed.getStartDate()))
                                    .endYear(parseYear(ed.getEndDate() != null ? ed.getEndDate() : ed.getGraduationDate()))
                                    .grade(ed.getGrade())
                                    .description(ed.getDescription())
                                    .displayOrder(order++)
                                    .build());
                        }
                    }
                    if (qual.getCertifications() != null) {
                        for (ExtractedCertificationRecordDto c : qual.getCertifications()) {
                            certifications.add(StagedCertificationDto.builder()
                                    .name(c.getName())
                                    .issuingOrganization(c.getIssuingOrganization())
                                    .issueDate(parseLocalDate(c.getIssueDate()))
                                    .expirationDate(parseLocalDate(c.getExpirationDate()))
                                    .credentialId(c.getCredentialId())
                                    .credentialUrl(c.getCredentialUrl())
                                    .build());
                        }
                    }
                    if (qual.getProjects() != null) {
                        for (ExtractedProjectRecordDto p : qual.getProjects()) {
                            String techs = (p.getTechnologies() != null && !p.getTechnologies().isEmpty())
                                    ? String.join(", ", p.getTechnologies())
                                    : null;
                            if (techs != null && techs.length() > 500) {
                                techs = techs.substring(0, 500);
                            }
                            projects.add(StagedProjectDto.builder()
                                    .title(p.getName())
                                    .description(p.getDescription())
                                    .role(p.getRoleOrTeam())
                                    .technologies(techs)
                                    .projectUrl(p.getProjectUrl())
                                    .startYear(parseYear(p.getStartDate()))
                                    .endYear(parseYear(p.getEndDate()))
                                    .build());
                        }
                    }
                    if (qual.getLanguages() != null) {
                        for (ExtractedLanguageRecordDto l : qual.getLanguages()) {
                            languages.add(StagedLanguageDto.builder()
                                    .language(l.getLanguage())
                                    .proficiency(l.getProficiency())
                                    .build());
                        }
                    }
                }
            } catch (Exception ex) {
                log.debug("Qualifications extraction not available for staging: {}", ex.getMessage());
            }
        }

        // Skills
        ResumeSkillCanonicalizationService skillService = skillServiceProvider.getIfAvailable();
        if (skillService != null) {
            try {
                ResumeSkillCanonicalizationProfileDto skillsProfile = skillService.getSkillsForDocument(principal, docId);
                if (skillsProfile != null && skillsProfile.getCanonicalSkills() != null) {
                    int order = 1;
                    for (CanonicalSkillMatchDto s : skillsProfile.getCanonicalSkills()) {
                        skills.add(StagedSkillDto.builder()
                                .skillName(s.getOriginalTerm() != null ? s.getOriginalTerm() : s.getCanonicalName())
                                .canonicalSkillName(s.getCanonicalName())
                                .category(s.getCategory())
                                .proficiencyLevel("INTERMEDIATE")
                                .experienceYears(1)
                                .primary(false)
                                .matchMethod(s.getMatchMethod() != null ? s.getMatchMethod().name() : null)
                                .displayOrder(order++)
                                .build());
                    }
                }
            } catch (Exception ex) {
                log.debug("Skills extraction not available for staging: {}", ex.getMessage());
            }
        }

        return StagedProfileData.builder()
                .personalInfo(personalInfo)
                .employments(employments)
                .educations(educations)
                .skills(skills)
                .certifications(certifications)
                .projects(projects)
                .languages(languages)
                .build();
    }

    // ==========================================
    // VALIDATION
    // ==========================================
    private void validateStagedData(StagedProfileData data, boolean isSubmitting) {
        if (data == null) {
            throw new BadRequestException("Profile review data cannot be null");
        }

        // Personal Info Validation
        StagedPersonalInfoDto personal = data.getPersonalInfo();
        if (personal != null) {
            if (isSubmitting && (personal.getFullName() == null || personal.getFullName().isBlank())) {
                throw new BadRequestException("Full name is required for submission");
            }
            if (personal.getEmail() != null && !personal.getEmail().isBlank()) {
                String email = personal.getEmail().trim();
                if (!email.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
                    throw new BadRequestException("Invalid email format: " + email);
                }
            }
        }

        // Employment Dates Validation
        if (data.getEmployments() != null) {
            for (StagedEmploymentDto emp : data.getEmployments()) {
                if (isSubmitting && (emp.getCompanyName() == null || emp.getCompanyName().isBlank())) {
                    throw new BadRequestException("Company name is required for all employment entries");
                }
                if (isSubmitting && (emp.getJobTitle() == null || emp.getJobTitle().isBlank())) {
                    throw new BadRequestException("Job title is required for all employment entries");
                }
                if (emp.getStartDate() != null && emp.getEndDate() != null) {
                    if (emp.getStartDate().isAfter(emp.getEndDate()) && !Boolean.TRUE.equals(emp.getCurrent())) {
                        throw new BadRequestException("Start date [" + emp.getStartDate() + "] cannot be after end date ["
                                + emp.getEndDate() + "] for company: " + emp.getCompanyName());
                    }
                }
            }
        }

        // Education Validation
        if (data.getEducations() != null) {
            for (StagedEducationDto edu : data.getEducations()) {
                if (isSubmitting && (edu.getInstitution() == null || edu.getInstitution().isBlank())) {
                    throw new BadRequestException("Institution name is required for all education entries");
                }
                if (edu.getStartYear() != null && edu.getEndYear() != null) {
                    if (edu.getStartYear() > edu.getEndYear()) {
                        throw new BadRequestException("Education start year [" + edu.getStartYear()
                                + "] cannot be greater than end year [" + edu.getEndYear() + "]");
                    }
                }
            }
        }
    }

    // ==========================================
    // PROFILE CONFLICT DETECTION
    // ==========================================
    private List<ProfileConflictDto> detectProfileConflicts(UserPrincipal principal, StagedProfileData proposed) {
        List<ProfileConflictDto> conflicts = new ArrayList<>();
        CandidateProfileService profileService = candidateProfileServiceProvider.getIfAvailable();
        if (profileService == null || proposed == null) {
            return conflicts;
        }

        try {
            CandidateProfileDto current = profileService.getMyProfile(principal);
            if (current == null) return conflicts;

            // Personal info differences
            StagedPersonalInfoDto p = proposed.getPersonalInfo();
            if (p != null) {
                if (current.getFullName() != null && p.getFullName() != null
                        && !current.getFullName().trim().equalsIgnoreCase(p.getFullName().trim())) {
                    conflicts.add(ProfileConflictDto.builder()
                            .fieldCategory("PERSONAL")
                            .fieldIdentifier("fullName")
                            .profileValue(current.getFullName())
                            .proposedValue(p.getFullName())
                            .conflictType("DISCREPANCY")
                            .resolutionStrategy("PROPOSED_OVERWRITES_PROFILE")
                            .build());
                }
                if (current.getPhone() != null && p.getPhone() != null
                        && !current.getPhone().trim().equalsIgnoreCase(p.getPhone().trim())) {
                    conflicts.add(ProfileConflictDto.builder()
                            .fieldCategory("PERSONAL")
                            .fieldIdentifier("phone")
                            .profileValue(current.getPhone())
                            .proposedValue(p.getPhone())
                            .conflictType("DISCREPANCY")
                            .resolutionStrategy("PROPOSED_OVERWRITES_PROFILE")
                            .build());
                }
            }

            // Employment duplicate checks
            if (proposed.getEmployments() != null && current.getEmployments() != null) {
                for (StagedEmploymentDto emp : proposed.getEmployments()) {
                    boolean exists = current.getEmployments().stream().anyMatch(e ->
                            e.getCompanyName() != null && emp.getCompanyName() != null
                                    && e.getCompanyName().trim().equalsIgnoreCase(emp.getCompanyName().trim())
                                    && e.getJobTitle() != null && emp.getJobTitle() != null
                                    && e.getJobTitle().trim().equalsIgnoreCase(emp.getJobTitle().trim()));
                    if (exists) {
                        conflicts.add(ProfileConflictDto.builder()
                                .fieldCategory("EMPLOYMENT")
                                .fieldIdentifier(emp.getCompanyName() + " - " + emp.getJobTitle())
                                .profileValue("Existing Role in Profile")
                                .proposedValue(emp.getJobTitle() + " at " + emp.getCompanyName())
                                .conflictType("EXISTING_RECORD_OVERLAP")
                                .resolutionStrategy("PROFILE_PRESERVED")
                                .build());
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Unable to compute profile conflicts: {}", ex.getMessage());
        }

        return conflicts;
    }

    // ==========================================
    // ATOMIC PROFILE PUBLICATION
    // ==========================================
    private void publishToCandidateProfile(UserPrincipal principal, User candidate, StagedProfileData data) {
        CandidateProfileService profileService = candidateProfileServiceProvider.getIfAvailable();
        if (profileService == null || data == null) {
            log.warn("CandidateProfileService unavailable, skipping profile publication");
            return;
        }

        // 1. Update personal info (headline, summary, phone, location, links)
        StagedPersonalInfoDto p = data.getPersonalInfo();
        if (p != null) {
            CandidateProfileUpdateRequest updateReq = CandidateProfileUpdateRequest.builder()
                    .headline(p.getHeadline())
                    .summary(p.getSummary())
                    .phone(p.getPhone())
                    .city(p.getCity())
                    .country(p.getCountry())
                    .websiteUrl(p.getWebsiteUrl())
                    .linkedinUrl(p.getLinkedinUrl())
                    .githubUrl(p.getGithubUrl())
                    .portfolioUrl(p.getPortfolioUrl())
                    .build();
            try {
                profileService.updateMyProfile(principal, updateReq);
            } catch (Exception ex) {
                log.warn("Failed updating personal profile fields: {}", ex.getMessage());
            }
        }

        // 2. Publish Employments (skipping duplicates)
        if (data.getEmployments() != null) {
            List<CandidateEmploymentDto> existingEmps = Collections.emptyList();
            try {
                existingEmps = profileService.getMyEmploymentHistory(principal);
            } catch (Exception ignored) {}

            for (StagedEmploymentDto emp : data.getEmployments()) {
                boolean duplicate = existingEmps.stream().anyMatch(e ->
                        e.getCompanyName() != null && emp.getCompanyName() != null
                                && e.getCompanyName().trim().equalsIgnoreCase(emp.getCompanyName().trim())
                                && e.getJobTitle() != null && emp.getJobTitle() != null
                                && e.getJobTitle().trim().equalsIgnoreCase(emp.getJobTitle().trim()));

                if (!duplicate && emp.getCompanyName() != null && emp.getJobTitle() != null) {
                    try {
                        CandidateEmploymentDto addDto = CandidateEmploymentDto.builder()
                                .companyName(emp.getCompanyName().trim())
                                .jobTitle(emp.getJobTitle().trim())
                                .employmentType(emp.getEmploymentType())
                                .location(emp.getLocation())
                                .startDate(emp.getStartDate())
                                .endDate(emp.getEndDate())
                                .current(emp.getCurrent())
                                .description(emp.getDescription())
                                .achievements(emp.getAchievements())
                                .displayOrder(emp.getDisplayOrder())
                                .build();
                        profileService.addEmployment(principal, addDto);
                    } catch (Exception ex) {
                        log.debug("Skipping employment add due to: {}", ex.getMessage());
                    }
                }
            }
        }

        // 3. Publish Educations (skipping duplicates)
        if (data.getEducations() != null) {
            List<CandidateEducationDto> existingEdus = Collections.emptyList();
            try {
                existingEdus = profileService.getMyEducationHistory(principal);
            } catch (Exception ignored) {}

            for (StagedEducationDto edu : data.getEducations()) {
                boolean duplicate = existingEdus.stream().anyMatch(e ->
                        e.getInstitution() != null && edu.getInstitution() != null
                                && e.getInstitution().trim().equalsIgnoreCase(edu.getInstitution().trim())
                                && e.getDegree() != null && edu.getDegree() != null
                                && e.getDegree().trim().equalsIgnoreCase(edu.getDegree().trim()));

                if (!duplicate && edu.getInstitution() != null && edu.getDegree() != null) {
                    try {
                        CandidateEducationDto addDto = CandidateEducationDto.builder()
                                .institution(edu.getInstitution().trim())
                                .degree(edu.getDegree().trim())
                                .fieldOfStudy(edu.getFieldOfStudy())
                                .startYear(edu.getStartYear())
                                .endYear(edu.getEndYear())
                                .grade(edu.getGrade())
                                .description(edu.getDescription())
                                .displayOrder(edu.getDisplayOrder())
                                .build();
                        profileService.addEducation(principal, addDto);
                    } catch (Exception ex) {
                        log.debug("Skipping education add due to: {}", ex.getMessage());
                    }
                }
            }
        }

        // 4. Publish Skills (skipping duplicates)
        if (data.getSkills() != null) {
            List<CandidateSkillDto> existingSkills = Collections.emptyList();
            try {
                existingSkills = profileService.getMySkills(principal);
            } catch (Exception ignored) {}

            for (StagedSkillDto s : data.getSkills()) {
                String skillName = s.getCanonicalSkillName() != null ? s.getCanonicalSkillName() : s.getSkillName();
                if (skillName != null && !skillName.isBlank()) {
                    boolean duplicate = existingSkills.stream().anyMatch(e ->
                            e.getSkillName() != null && e.getSkillName().trim().equalsIgnoreCase(skillName.trim()));

                    if (!duplicate) {
                        try {
                            CandidateSkillDto addDto = CandidateSkillDto.builder()
                                    .skillName(skillName.trim())
                                    .proficiencyLevel(s.getProficiencyLevel() != null ? s.getProficiencyLevel() : "INTERMEDIATE")
                                    .experienceYears(s.getExperienceYears() != null ? s.getExperienceYears() : 1)
                                    .primary(Boolean.TRUE.equals(s.getPrimary()))
                                    .build();
                            profileService.addSkill(principal, addDto);
                        } catch (Exception ex) {
                            log.debug("Skipping skill add due to: {}", ex.getMessage());
                        }
                    }
                }
            }
        }

        // 5. Publish Certifications
        if (data.getCertifications() != null) {
            for (StagedCertificationDto cert : data.getCertifications()) {
                if (cert.getName() != null && cert.getIssuingOrganization() != null) {
                    try {
                        CandidateCertificationDto addDto = CandidateCertificationDto.builder()
                                .name(cert.getName().trim())
                                .issuingOrganization(cert.getIssuingOrganization().trim())
                                .issueDate(cert.getIssueDate())
                                .expirationDate(cert.getExpirationDate())
                                .credentialId(cert.getCredentialId())
                                .credentialUrl(cert.getCredentialUrl())
                                .build();
                        profileService.addCertification(principal, addDto);
                    } catch (Exception ex) {
                        log.debug("Skipping certification add: {}", ex.getMessage());
                    }
                }
            }
        }

        // 6. Publish Projects
        if (data.getProjects() != null) {
            for (StagedProjectDto proj : data.getProjects()) {
                if (proj.getTitle() != null && !proj.getTitle().isBlank()) {
                    try {
                        CandidateProjectDto addDto = CandidateProjectDto.builder()
                                .title(proj.getTitle().trim())
                                .description(proj.getDescription())
                                .role(proj.getRole())
                                .technologies(proj.getTechnologies())
                                .projectUrl(proj.getProjectUrl())
                                .startYear(proj.getStartYear())
                                .endYear(proj.getEndYear())
                                .build();
                        profileService.addProject(principal, addDto);
                    } catch (Exception ex) {
                        log.debug("Skipping project add: {}", ex.getMessage());
                    }
                }
            }
        }
    }

    // ==========================================
    // HELPERS & SECURITY
    // ==========================================
    private void recordAudit(ResumeExtractionStagingEntity staging, ResumeVersion version, User actor,
                             ReviewAuditAction action, int revision, String field, String prev, String next, String notes) {
        try {
            ResumeReviewAuditEventEntity event = ResumeReviewAuditEventEntity.builder()
                    .staging(staging)
                    .resumeVersion(version)
                    .actor(actor)
                    .actionType(action)
                    .revisionNumber(revision)
                    .fieldIdentifier(field)
                    .previousValue(prev)
                    .newValue(next)
                    .notes(notes)
                    .createdAt(LocalDateTime.now())
                    .build();
            auditRepository.save(event);
        } catch (Exception ex) {
            log.error("Failed recording review audit event: {}", ex.getMessage());
        }
    }

    private ResumeStagingProfileDto mapEntityToDto(ResumeExtractionStagingEntity entity) {
        if (entity == null) return null;

        StagedProfileData extracted = deserializeJson(entity.getRawExtractedJson(), StagedProfileData.class);
        StagedProfileData edited = deserializeJson(entity.getCandidateEditedJson(), StagedProfileData.class);
        StagedProfileData approved = deserializeJson(entity.getApprovedDataJson(), StagedProfileData.class);
        List<ProfileConflictDto> conflicts = deserializeJsonList(entity.getConflictSummaryJson(), new TypeReference<List<ProfileConflictDto>>() {});

        List<ReviewAuditEventDto> auditList = Collections.emptyList();
        if (entity.getId() != null) {
            List<ResumeReviewAuditEventEntity> events = auditRepository.findByStagingIdOrderByCreatedAtDesc(entity.getId());
            auditList = events.stream().map(this::mapAuditEventToDto).collect(Collectors.toList());
        }

        return ResumeStagingProfileDto.builder()
                .id(entity.getId())
                .stagingKey(entity.getStagingKey())
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .versionNumber(entity.getResumeVersion() != null ? entity.getResumeVersion().getVersionNumber() : 1)
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .documentFilename(entity.getDocument() != null ? entity.getDocument().getOriginalFilename() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .status(entity.getStatus())
                .revisionNumber(entity.getRevisionNumber())
                .extractedData(extracted)
                .editedData(edited)
                .approvedData(approved)
                .conflicts(conflicts)
                .rejectionReason(entity.getRejectionReason())
                .reviewedById(entity.getReviewedBy() != null ? entity.getReviewedBy().getId() : null)
                .approvedById(entity.getApprovedBy() != null ? entity.getApprovedBy().getId() : null)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .submittedAt(entity.getSubmittedAt())
                .approvedAt(entity.getApprovedAt())
                .supersededAt(entity.getSupersededAt())
                .auditEvents(auditList)
                .build();
    }

    private ReviewAuditEventDto mapAuditEventToDto(ResumeReviewAuditEventEntity a) {
        if (a == null) return null;
        return ReviewAuditEventDto.builder()
                .id(a.getId())
                .stagingId(a.getStaging() != null ? a.getStaging().getId() : null)
                .resumeVersionId(a.getResumeVersion() != null ? a.getResumeVersion().getId() : null)
                .actorId(a.getActor() != null ? a.getActor().getId() : null)
                .actorEmail(a.getActor() != null ? a.getActor().getEmail() : null)
                .actionType(a.getActionType())
                .revisionNumber(a.getRevisionNumber())
                .fieldIdentifier(a.getFieldIdentifier())
                .previousValue(a.getPreviousValue())
                .newValue(a.getNewValue())
                .notes(a.getNotes())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with ID: " + principal.getId()));
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate resume document not found with ID: " + documentId));

        if (doc.getUser() == null || !doc.getUser().getId().equals(user.getId())) {
            log.warn("Access denied: User [{}] attempted to access document [{}] belonging to [{}]",
                    user.getId(), documentId, doc.getUser() != null ? doc.getUser().getId() : null);
            throw new AccessDeniedException("You do not have permission to access this resume");
        }

        if (Boolean.FALSE.equals(doc.getActive())) {
            throw new BadRequestException("Resume document is inactive or marked for deletion");
        }

        return doc;
    }

    private void authorizeStagingAccess(User user, ResumeExtractionStagingEntity staging) {
        if (staging.getCandidate() == null || !staging.getCandidate().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access staging record ID: " + staging.getId());
        }
    }

    private void validateScanStatus(UserDocument doc) {
        if (doc.getScanStatus() != null) {
            String scan = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (scan.contains("INFECTED") || scan.contains("QUARANTINED") || scan.contains("SCAN_FAILED")) {
                throw new BadRequestException("Document " + doc.getId() + " cannot be staged due to security scan status: " + scan);
            }
        }
    }

    private String serializeJson(Object object) {
        if (object == null) return "{}";
        try {
            return objectMapper.writeValueAsString(object);
        } catch (Exception ex) {
            log.warn("Error serializing JSON for staging: {}", ex.getMessage());
            return "{}";
        }
    }

    private <T> T deserializeJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank() || "{}".equals(json.trim())) return null;
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception ex) {
            log.warn("Error deserializing JSON: {}", ex.getMessage());
            return null;
        }
    }

    private <T> List<T> deserializeJsonList(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank() || "[]".equals(json.trim()) || "{}".equals(json.trim())) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception ex) {
            log.warn("Error deserializing JSON list: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private Integer parseYear(String str) {
        if (str == null || str.isBlank()) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\b(19|20)\\d{2}\\b").matcher(str);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group());
            } catch (Exception ignored) {}
        }
        return null;
    }

    private LocalDate parseLocalDate(String str) {
        if (str == null || str.isBlank()) return null;
        try {
            return LocalDate.parse(str.trim());
        } catch (Exception ex) {
            Integer year = parseYear(str);
            if (year != null) {
                return LocalDate.of(year, 1, 1);
            }
            return null;
        }
    }
}
