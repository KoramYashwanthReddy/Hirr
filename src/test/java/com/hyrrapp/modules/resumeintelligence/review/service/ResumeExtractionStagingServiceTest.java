package com.hyrrapp.modules.resumeintelligence.review.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.resumeintelligence.review.dto.*;
import com.hyrrapp.modules.resumeintelligence.review.engine.ReviewWorkflowStateMachineImpl;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeReviewAuditEventEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewAuditAction;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeReviewAuditEventRepository;
import com.hyrrapp.modules.resumeintelligence.review.service.impl.ResumeExtractionStagingServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 15: Resume Extraction Staging Service Tests")
class ResumeExtractionStagingServiceTest {

    @Mock
    private ResumeExtractionStagingRepository stagingRepository;
    @Mock
    private ResumeReviewAuditEventRepository auditRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ResumeVersionService resumeVersionService;
    @Mock
    private CandidateProfileService candidateProfileService;
    @Mock
    private ObjectProvider<CandidateProfileService> candidateProfileServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService> contactProvider;
    @Mock
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService> experienceProvider;
    @Mock
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService> qualificationsProvider;
    @Mock
    private ObjectProvider<com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService> skillProvider;

    private ObjectMapper objectMapper;
    private ResumeExtractionStagingService stagingService;

    private User candidateUser;
    private UserPrincipal candidatePrincipal;
    private UserDocument userDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        lenient().when(candidateProfileServiceProvider.getIfAvailable()).thenReturn(candidateProfileService);

        stagingService = new ResumeExtractionStagingServiceImpl(
                stagingRepository,
                auditRepository,
                new ReviewWorkflowStateMachineImpl(),
                userDocumentRepository,
                userRepository,
                resumeVersionService,
                objectMapper,
                contactProvider,
                experienceProvider,
                qualificationsProvider,
                skillProvider,
                candidateProfileServiceProvider
        );

        candidateUser = User.builder()
                .id(42L)
                .email("candidate@example.com")
                .firstName("Jane")
                .lastName("Doe")
                .role(Role.USER)
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);

        userDocument = UserDocument.builder()
                .id(100L)
                .user(candidateUser)
                .originalFilename("Jane_Doe_Resume.pdf")
                .active(true)
                .scanStatus("CLEAN")
                .build();

        resumeVersion = ResumeVersion.builder()
                .id(200L)
                .document(userDocument)
                .candidate(candidateUser)
                .versionNumber(1)
                .build();
    }

    @Test
    @DisplayName("Should create staging record when none exists and record STAGING_CREATED audit event")
    void testCreateStagingSuccess() {
        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(userDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, userDocument)).thenReturn(resumeVersion);
        when(stagingRepository.findByResumeVersionId(200L)).thenReturn(Optional.empty());
        when(stagingRepository.findByDocumentIdOrderByCreatedAtDesc(100L)).thenReturn(Collections.emptyList());

        ResumeExtractionStagingEntity savedEntity = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .stagingKey("stg_100_v1_abc")
                .candidate(candidateUser)
                .document(userDocument)
                .resumeVersion(resumeVersion)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .revisionNumber(1)
                .rawExtractedJson("{\"personalInfo\":{\"fullName\":\"Jane Doe\",\"email\":\"candidate@example.com\"}}")
                .candidateEditedJson("{\"personalInfo\":{\"fullName\":\"Jane Doe\",\"email\":\"candidate@example.com\"}}")
                .createdAt(LocalDateTime.now())
                .build();

        when(stagingRepository.saveAndFlush(any(ResumeExtractionStagingEntity.class))).thenReturn(savedEntity);

        ResumeStagingProfileDto result = stagingService.createOrGetStaging(candidatePrincipal, 100L);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(501L);
        assertThat(result.getStatus()).isEqualTo(ReviewWorkflowStatus.PENDING_REVIEW);
        assertThat(result.getRevisionNumber()).isEqualTo(1);

        verify(auditRepository, atLeastOnce()).save(argThat(event ->
                event.getActionType() == ReviewAuditAction.STAGING_CREATED &&
                event.getRevisionNumber() == 1
        ));
    }

    @Test
    @DisplayName("Should reject staging creation if document scan status is INFECTED")
    void testInfectedDocumentThrowsException() {
        userDocument.setScanStatus("INFECTED");
        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(userDocument));

        assertThatThrownBy(() -> stagingService.createOrGetStaging(candidatePrincipal, 100L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("security scan status");
    }

    @Test
    @DisplayName("Should reject access if principal does not own document (IDOR defense)")
    void testUnauthorizedDocumentAccessDenied() {
        User otherUser = User.builder().id(999L).email("intruder@example.com").build();
        userDocument.setUser(otherUser);

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(100L)).thenReturn(Optional.of(userDocument));

        assertThatThrownBy(() -> stagingService.createOrGetStaging(candidatePrincipal, 100L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("permission");
    }

    @Test
    @DisplayName("Should transition from PENDING_REVIEW to IN_REVIEW when startReview is called")
    void testStartReviewSuccess() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .candidate(candidateUser)
                .document(userDocument)
                .resumeVersion(resumeVersion)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .revisionNumber(1)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(staging));

        ResumeStagingProfileDto result = stagingService.startReview(candidatePrincipal, 501L);

        assertThat(result.getStatus()).isEqualTo(ReviewWorkflowStatus.IN_REVIEW);
        verify(auditRepository).save(argThat(event ->
                event.getActionType() == ReviewAuditAction.REVIEW_STARTED
        ));
    }

    @Test
    @DisplayName("Should save draft and increment revision number with optimistic locking check")
    void testSaveDraftSuccess() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .candidate(candidateUser)
                .document(userDocument)
                .resumeVersion(resumeVersion)
                .status(ReviewWorkflowStatus.IN_REVIEW)
                .revisionNumber(2)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(staging));

        StagedProfileData data = StagedProfileData.builder()
                .personalInfo(StagedPersonalInfoDto.builder().fullName("Jane M. Doe").email("jane@example.com").build())
                .build();

        SaveReviewDraftRequest request = SaveReviewDraftRequest.builder()
                .revisionNumber(2)
                .editedData(data)
                .notes("Saved middle initial")
                .build();

        ResumeStagingProfileDto result = stagingService.saveDraft(candidatePrincipal, 501L, request);

        assertThat(staging.getRevisionNumber()).isEqualTo(3);
        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.DRAFT_SAVED);
        verify(auditRepository).save(argThat(event ->
                event.getActionType() == ReviewAuditAction.DRAFT_SAVED &&
                event.getRevisionNumber() == 3
        ));
    }

    @Test
    @DisplayName("Should reject draft save when revision number does not match (optimistic concurrency conflict)")
    void testSaveDraftRevisionConflict() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .candidate(candidateUser)
                .document(userDocument)
                .status(ReviewWorkflowStatus.IN_REVIEW)
                .revisionNumber(5)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(staging));

        SaveReviewDraftRequest request = SaveReviewDraftRequest.builder()
                .revisionNumber(4) // Stale revision
                .editedData(new StagedProfileData())
                .build();

        assertThatThrownBy(() -> stagingService.saveDraft(candidatePrincipal, 501L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Draft conflict: Current revision is 5, but request provided 4");
    }

    @Test
    @DisplayName("Should submit review and validate required full name and email")
    void testSubmitReviewValidation() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .candidate(candidateUser)
                .document(userDocument)
                .status(ReviewWorkflowStatus.IN_REVIEW)
                .revisionNumber(1)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(staging));

        // Missing full name
        StagedProfileData invalidData = StagedProfileData.builder()
                .personalInfo(StagedPersonalInfoDto.builder().email("jane@example.com").build())
                .build();

        SubmitReviewRequest request = SubmitReviewRequest.builder()
                .revisionNumber(1)
                .editedData(invalidData)
                .build();

        assertThatThrownBy(() -> stagingService.submitReview(candidatePrincipal, 501L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Full name is required");
    }

    @Test
    @DisplayName("Should approve review and atomically publish fields to CandidateProfileService")
    void testApproveReviewAndAtomicPublication() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .candidate(candidateUser)
                .document(userDocument)
                .resumeVersion(resumeVersion)
                .status(ReviewWorkflowStatus.SUBMITTED)
                .revisionNumber(2)
                .candidateEditedJson("{\"personalInfo\":{\"fullName\":\"Jane Doe\",\"email\":\"candidate@example.com\",\"headline\":\"Cloud Architect\"}}")
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(staging));

        StagedProfileData dataToApprove = StagedProfileData.builder()
                .personalInfo(StagedPersonalInfoDto.builder()
                        .fullName("Jane Doe")
                        .email("candidate@example.com")
                        .headline("Cloud Architect")
                        .city("New York")
                        .build())
                .employments(List.of(StagedEmploymentDto.builder()
                        .jobTitle("Principal Engineer")
                        .companyName("TechCorp")
                        .startDate(LocalDate.of(2020, 1, 1))
                        .current(true)
                        .build()))
                .educations(List.of(StagedEducationDto.builder()
                        .institution("MIT")
                        .degree("B.S. Computer Science")
                        .startYear(2014)
                        .endYear(2018)
                        .build()))
                .skills(List.of(StagedSkillDto.builder()
                        .skillName("Java")
                        .canonicalSkillName("Java")
                        .experienceYears(8)
                        .primary(true)
                        .build()))
                .certifications(List.of(StagedCertificationDto.builder()
                        .name("AWS Solutions Architect")
                        .issuingOrganization("AWS")
                        .build()))
                .projects(List.of(StagedProjectDto.builder()
                        .title("HirrApp Career Platform")
                        .role("Lead")
                        .build()))
                .build();

        ApproveReviewRequest request = ApproveReviewRequest.builder()
                .notes("Verified candidate qualifications")
                .approvedData(dataToApprove)
                .build();

        ResumeStagingProfileDto result = stagingService.approveReview(candidatePrincipal, 501L, request);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.APPROVED);
        assertThat(staging.getApprovedAt()).isNotNull();

        // Verify calls to CandidateProfileService
        verify(candidateProfileService).updateMyProfile(eq(candidatePrincipal), any());
        verify(candidateProfileService).addEmployment(eq(candidatePrincipal), any());
        verify(candidateProfileService).addEducation(eq(candidatePrincipal), any());
        verify(candidateProfileService).addSkill(eq(candidatePrincipal), any());
        verify(candidateProfileService).addCertification(eq(candidatePrincipal), any());
        verify(candidateProfileService).addProject(eq(candidatePrincipal), any());

        // Verify audit records
        verify(auditRepository).save(argThat(event ->
                event.getActionType() == ReviewAuditAction.REVIEW_APPROVED
        ));
        verify(auditRepository).save(argThat(event ->
                event.getActionType() == ReviewAuditAction.PROFILE_PUBLISHED
        ));
    }

    @Test
    @DisplayName("Should request changes on submitted staging record")
    void testRequestChangesSuccess() {
        ResumeExtractionStagingEntity staging = ResumeExtractionStagingEntity.builder()
                .id(501L)
                .candidate(candidateUser)
                .document(userDocument)
                .resumeVersion(resumeVersion)
                .status(ReviewWorkflowStatus.SUBMITTED)
                .revisionNumber(2)
                .build();

        when(userRepository.findById(42L)).thenReturn(Optional.of(candidateUser));
        when(stagingRepository.findById(501L)).thenReturn(Optional.of(staging));

        RequestChangesRequest request = RequestChangesRequest.builder()
                .reason("Please clarify employment dates for 2021")
                .build();

        ResumeStagingProfileDto result = stagingService.requestChanges(candidatePrincipal, 501L, request);

        assertThat(staging.getStatus()).isEqualTo(ReviewWorkflowStatus.CHANGES_REQUESTED);
        verify(auditRepository).save(argThat(event ->
                event.getActionType() == ReviewAuditAction.CHANGES_REQUESTED
        ));
    }
}

