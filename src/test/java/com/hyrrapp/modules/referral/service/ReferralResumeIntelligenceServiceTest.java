package com.hyrrapp.modules.referral.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralResumeEventIdempotencyEntity;
import com.hyrrapp.modules.referral.entity.ReferralResumeLinkageEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.ResumeProcessingIntegrationStatus;
import com.hyrrapp.modules.referral.repository.ReferralResumeEventIdempotencyRepository;
import com.hyrrapp.modules.referral.repository.ReferralResumeLinkageRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralResumeIntelligenceServiceImpl;
import com.hyrrapp.modules.resumeintelligence.candidate.service.CandidateResumeIntelligenceService;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.experience.entity.ResumeExperienceExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.experience.repository.ResumeExperienceExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.repository.ResumeProcessingJobRepository;
import com.hyrrapp.modules.resumeintelligence.qualifications.entity.ResumeQualificationExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.qualifications.repository.ResumeQualificationExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.quality.entity.ResumeQualityAssessmentEntity;
import com.hyrrapp.modules.resumeintelligence.quality.repository.ResumeQualityAssessmentRepository;
import com.hyrrapp.modules.resumeintelligence.skills.entity.ResumeSkillCanonicalizationEntity;
import com.hyrrapp.modules.resumeintelligence.skills.repository.ResumeSkillCanonicalizationRepository;
import com.hyrrapp.modules.search.suggestion.CanonicalSkillDictionary;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 28: Referral Resume Intelligence Service Tests")
class ReferralResumeIntelligenceServiceTest {

    @Mock
    private ReferralResumeLinkageRepository referralResumeLinkageRepository;

    @Mock
    private ReferralResumeEventIdempotencyRepository referralResumeEventIdempotencyRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ResumeProcessingJobRepository jobRepository;

    @Mock
    private ResumeContactExtractionRepository contactRepository;

    @Mock
    private ResumeExperienceExtractionRepository experienceRepository;

    @Mock
    private ResumeQualificationExtractionRepository qualificationRepository;

    @Mock
    private ResumeQualityAssessmentRepository qualityRepository;

    @Mock
    private ResumeSkillCanonicalizationRepository skillRepository;

    @Mock
    private ObjectProvider<CandidateResumeIntelligenceService> candidateIntelligenceServiceProvider;

    private CanonicalSkillDictionary canonicalSkillDictionary;
    private ObjectMapper objectMapper;
    private ReferralResumeIntelligenceServiceImpl service;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal referrerPrincipal;
    private ReferralSubmissionEntity sampleSubmission;
    private ReferralResumeLinkageEntity sampleLinkage;

    @BeforeEach
    void setUp() {
        canonicalSkillDictionary = new CanonicalSkillDictionary();
        objectMapper = new ObjectMapper();

        service = new ReferralResumeIntelligenceServiceImpl(
                referralResumeLinkageRepository,
                referralResumeEventIdempotencyRepository,
                referralSubmissionRepository,
                userDocumentRepository,
                jobRepository,
                contactRepository,
                experienceRepository,
                qualificationRepository,
                qualityRepository,
                skillRepository,
                canonicalSkillDictionary,
                candidateIntelligenceServiceProvider,
                objectMapper
        );

        candidatePrincipal = UserPrincipal.builder()
                .id(42L)
                .email("candidate@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(99L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
                .build();

        referrerPrincipal = UserPrincipal.builder()
                .id(77L)
                .email("referrer@example.com")
                .role(Role.USER)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        sampleSubmission = ReferralSubmissionEntity.builder()
                .id(10L)
                .companyId(5L)
                .campaignId(1L)
                .candidateUserId(42L)
                .candidateEmail("candidate@example.com")
                .referrerUserId(77L)
                .jobId(100L)
                .build();

        sampleLinkage = ReferralResumeLinkageEntity.builder()
                .id(1L)
                .referralSubmissionId(10L)
                .candidateUserId(42L)
                .companyId(5L)
                .jobId(100L)
                .documentId(200L)
                .resumeVersion(2)
                .processingStatus(ResumeProcessingIntegrationStatus.COMPLETED)
                .canonicalSkillsCount(5)
                .qualityScore(90.0)
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("getReferralResumeStatus returns status when linkage exists")
    void testGetReferralResumeStatus_Success_ActiveLinkage() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .jobKey("JOB-KEY-1")
                .status(ProcessingJobStatus.COMPLETED)
                .progressPercentage(100)
                .build();
        when(jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(200L)).thenReturn(Optional.of(job));
        when(referralResumeLinkageRepository.save(any())).thenReturn(sampleLinkage);

        ResumeProcessingStatusDto result = service.getReferralResumeStatus(10L, candidatePrincipal);

        assertNotNull(result);
        assertEquals(10L, result.getSubmissionId());
        assertEquals(ResumeProcessingIntegrationStatus.COMPLETED, result.getStatus());
        assertEquals(100, result.getProgressPercentage());
    }

    @Test
    @DisplayName("getReferralResumeStatus auto-links primary document when no prior linkage exists")
    void testGetReferralResumeStatus_AutoLinkPrimaryDoc() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.empty());

        UserDocument doc = UserDocument.builder()
                .id(205L)
                .version(1)
                .primary(true)
                .active(true)
                .category("RESUME")
                .build();
        when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(42L)).thenReturn(Optional.of(doc));
        when(referralResumeLinkageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResumeProcessingStatusDto result = service.getReferralResumeStatus(10L, candidatePrincipal);

        assertNotNull(result);
        assertEquals(205L, result.getDocumentId());
        verify(referralResumeLinkageRepository, atLeastOnce()).save(any(ReferralResumeLinkageEntity.class));
    }

    @Test
    @DisplayName("getReferralResumeStatus returns NOT_REQUESTED when candidate has no resume")
    void testGetReferralResumeStatus_NotRequestedWhenNoDoc() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.empty());
        when(userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(42L)).thenReturn(Optional.empty());
        when(userDocumentRepository.findByUserIdAndCategoryAndActiveTrueOrderByCreatedAtDesc(42L, "RESUME"))
                .thenReturn(Collections.emptyList());

        ResumeProcessingStatusDto result = service.getReferralResumeStatus(10L, candidatePrincipal);

        assertNotNull(result);
        assertEquals(ResumeProcessingIntegrationStatus.NOT_REQUESTED, result.getStatus());
        assertEquals(0, result.getCanonicalSkillsCount());
    }

    @Test
    @DisplayName("getReferralResumeProfile returns unmasked details for candidate and recruiter")
    void testGetReferralResumeProfile_UnmaskedForRecruiter() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeContactExtractionEntity contact = ResumeContactExtractionEntity.builder()
                .fullName("John Doe")
                .primaryEmail("john.doe@example.com")
                .primaryPhone("+1 555-0100")
                .formattedLocation("New York, NY")
                .build();
        when(contactRepository.findByDocumentId(200L)).thenReturn(Optional.of(contact));

        ExtractedResumeProfileDto profile = service.getReferralResumeProfile(10L, recruiterPrincipal);

        assertNotNull(profile);
        assertEquals("John Doe", profile.getFullName());
        assertEquals("john.doe@example.com", profile.getEmail());
        assertEquals("+1 555-0100", profile.getPhone());
    }

    @Test
    @DisplayName("getReferralResumeProfile masks email and phone when caller is referrer")
    void testGetReferralResumeProfile_MaskedForReferrer() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeContactExtractionEntity contact = ResumeContactExtractionEntity.builder()
                .fullName("John Doe")
                .primaryEmail("john.doe@example.com")
                .primaryPhone("+1 555-0100")
                .build();
        when(contactRepository.findByDocumentId(200L)).thenReturn(Optional.of(contact));

        ExtractedResumeProfileDto profile = service.getReferralResumeProfile(10L, referrerPrincipal);

        assertNotNull(profile);
        assertEquals("John Doe", profile.getFullName());
        assertTrue(profile.getEmail().contains("***"));
        assertTrue(profile.getPhone().contains("***"));
    }

    @Test
    @DisplayName("getReferralResumeSkills normalizes skills and enriches with dictionary metadata")
    void testGetReferralResumeSkills_NormalizedCanonicalMatch() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        String skillsJson = "[{\"canonicalName\":\"Java\",\"originalTerm\":\"Core Java\",\"category\":\"LANGUAGE\",\"confidenceScore\":1.0}]";
        ResumeSkillCanonicalizationEntity entity = ResumeSkillCanonicalizationEntity.builder()
                .canonicalizedSkillsJson(skillsJson)
                .canonicalSkillsCount(1)
                .build();

        when(skillRepository.findByDocumentIdAndCandidateIdOrderByVersionDesc(200L, 42L))
                .thenReturn(List.of(entity));

        List<NormalizedSkillDto> skills = service.getReferralResumeSkills(10L, candidatePrincipal);

        assertNotNull(skills);
        assertEquals(1, skills.size());
        assertEquals("Java", skills.get(0).getName());
        assertEquals("LANGUAGE", skills.get(0).getCategory());
        assertEquals("skill_java", skills.get(0).getCanonicalId());
        assertTrue(skills.get(0).getComplementarySkills().contains("Spring Boot"));
    }

    @Test
    @DisplayName("reprocessReferralResume sets status to RETRY_PENDING and re-queues job")
    void testReprocessReferralResume_Success() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        ResumeProcessingJobEntity job = ResumeProcessingJobEntity.builder()
                .jobKey("JOB-KEY-1")
                .status(ProcessingJobStatus.FAILED)
                .build();
        when(jobRepository.findTopByDocumentIdOrderByCreatedAtDesc(200L)).thenReturn(Optional.of(job));
        when(referralResumeLinkageRepository.save(any())).thenReturn(sampleLinkage);

        ResumeProcessingStatusDto result = service.reprocessReferralResume(10L,
                ReprocessResumeRequest.builder().reason("Testing retry").build(), recruiterPrincipal);

        assertNotNull(result);
        assertEquals(ResumeProcessingIntegrationStatus.RETRY_PENDING, sampleLinkage.getProcessingStatus());
        assertEquals(ProcessingJobStatus.QUEUED, job.getStatus());
    }

    @Test
    @DisplayName("linkCandidateResume throws exception if document belongs to different user")
    void testLinkCandidateResume_UnauthorizedDocumentThrows() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));

        UserDocument otherDoc = UserDocument.builder()
                .id(999L)
                .userId(888L) // Different candidate ID
                .build();
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.of(otherDoc));

        ReferralResumeLinkRequest request = ReferralResumeLinkRequest.builder()
                .submissionId(10L)
                .documentId(999L)
                .version(1)
                .build();

        assertThrows(ReferralAccessDeniedException.class, () ->
                service.linkCandidateResume(request, recruiterPrincipal));
    }

    @Test
    @DisplayName("linkCandidateResume deactivates older linkages and links new document")
    void testLinkCandidateResume_Success() {
        when(referralSubmissionRepository.findById(10L)).thenReturn(Optional.of(sampleSubmission));

        UserDocument candidateDoc = UserDocument.builder()
                .id(300L)
                .userId(42L)
                .version(3)
                .build();
        when(userDocumentRepository.findById(300L)).thenReturn(Optional.of(candidateDoc));
        when(referralResumeLinkageRepository.findByReferralSubmissionIdOrderByResumeVersionDesc(10L))
                .thenReturn(List.of(sampleLinkage));
        when(referralResumeLinkageRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ReferralResumeLinkRequest request = ReferralResumeLinkRequest.builder()
                .submissionId(10L)
                .documentId(300L)
                .version(3)
                .build();

        ResumeProcessingStatusDto result = service.linkCandidateResume(request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(300L, result.getDocumentId());
        assertEquals(3, result.getResumeVersion());
        assertFalse(sampleLinkage.getIsActive());
    }

    @Test
    @DisplayName("handleCandidateResumeEvent skips duplicate event idempotently")
    void testHandleCandidateResumeEvent_DuplicateSkipped() {
        when(referralResumeEventIdempotencyRepository.existsByEventId("EVT-1001")).thenReturn(true);

        boolean processed = service.handleCandidateResumeEvent("EVT-1001", "candidate.resume.uploaded", 42L, 200L, 1);

        assertFalse(processed);
        verify(referralResumeLinkageRepository, never()).save(any());
    }

    @Test
    @DisplayName("handleCandidateResumeEvent skips out of order version update")
    void testHandleCandidateResumeEvent_OutOfOrderVersionSkipped() {
        when(referralResumeEventIdempotencyRepository.existsByEventId("EVT-1002")).thenReturn(false);
        when(referralSubmissionRepository.findAll()).thenReturn(List.of(sampleSubmission));

        // Sample linkage has version 2
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        // Incoming event has older version 1
        boolean processed = service.handleCandidateResumeEvent("EVT-1002", "candidate.resume.uploaded", 42L, 199L, 1);

        assertFalse(processed);
        // Linkage version should remain active and unchanged
        assertTrue(sampleLinkage.getIsActive());
        verify(referralResumeEventIdempotencyRepository).save(argThat(r -> "SKIPPED_OUT_OF_ORDER".equals(r.getStatus())));
    }

    @Test
    @DisplayName("handleCandidateResumeEvent processes newer version successfully")
    void testHandleCandidateResumeEvent_Success() {
        when(referralResumeEventIdempotencyRepository.existsByEventId("EVT-1003")).thenReturn(false);
        when(referralSubmissionRepository.findAll()).thenReturn(List.of(sampleSubmission));

        // Sample linkage has version 2
        when(referralResumeLinkageRepository.findFirstByReferralSubmissionIdAndIsActiveTrueOrderByResumeVersionDesc(10L))
                .thenReturn(Optional.of(sampleLinkage));

        // Incoming event has newer version 3
        boolean processed = service.handleCandidateResumeEvent("EVT-1003", "candidate.resume.version_created", 42L, 300L, 3);

        assertTrue(processed);
        assertFalse(sampleLinkage.getIsActive());
        verify(referralResumeLinkageRepository).save(sampleLinkage);
        verify(referralResumeLinkageRepository, atLeastOnce()).save(argThat(l ->
                l.getResumeVersion() == 3 && l.getDocumentId() == 300L && Boolean.TRUE.equals(l.getIsActive())));
        verify(referralResumeEventIdempotencyRepository).save(argThat(r -> "PROCESSED".equals(r.getStatus())));
    }

    @Test
    @DisplayName("getCandidateResumes returns documents list for candidate")
    void testGetCandidateResumes_Success() {
        UserDocument doc1 = UserDocument.builder().id(101L).version(1).category("RESUME").active(true).createdAt(LocalDateTime.now()).build();
        UserDocument doc2 = UserDocument.builder().id(102L).version(2).category("RESUME").active(true).createdAt(LocalDateTime.now()).build();

        when(userDocumentRepository.findByUserIdAndCategoryAndActiveTrueOrderByCreatedAtDesc(42L, "RESUME"))
                .thenReturn(List.of(doc2, doc1));

        List<ResumeProcessingStatusDto> resumes = service.getCandidateResumes(candidatePrincipal);

        assertNotNull(resumes);
        assertEquals(2, resumes.size());
        assertEquals(102L, resumes.get(0).getDocumentId());
        assertEquals(101L, resumes.get(1).getDocumentId());
    }
}
