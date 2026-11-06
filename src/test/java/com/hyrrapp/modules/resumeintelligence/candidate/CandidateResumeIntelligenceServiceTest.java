package com.hyrrapp.modules.resumeintelligence.candidate;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.CandidateResumeIntelligenceDashboardDto;
import com.hyrrapp.modules.resumeintelligence.candidate.dto.ResumeIntelligenceDetailDto;
import com.hyrrapp.modules.resumeintelligence.candidate.service.impl.CandidateResumeIntelligenceServiceImpl;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.enrichment.service.CandidateProfileEnrichmentService;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import com.hyrrapp.modules.resumeintelligence.orchestration.service.ResumeProcessingJobService;
import com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.review.dto.ResumeStagingProfileDto;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.service.ResumeExtractionStagingService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 19: Candidate Resume Intelligence Service Unit Tests")
class CandidateResumeIntelligenceServiceTest {

    @Mock
    private CandidateResumeService resumeService;
    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ObjectProvider<ResumeProcessingJobService> jobServiceProvider;
    @Mock
    private ResumeProcessingJobService jobService;

    @Mock
    private ObjectProvider<ResumeQualityAssessmentService> qualityServiceProvider;
    @Mock
    private ResumeQualityAssessmentService qualityService;

    @Mock
    private ObjectProvider<ResumeExtractionStagingService> stagingServiceProvider;
    @Mock
    private ResumeExtractionStagingService stagingService;

    @Mock
    private ObjectProvider<ResumeContactExtractionService> contactServiceProvider;
    @Mock
    private ResumeContactExtractionService contactService;

    @Mock
    private ObjectProvider<ResumeExperienceExtractionService> experienceServiceProvider;
    @Mock
    private ResumeExperienceExtractionService experienceService;

    @Mock
    private ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    @Mock
    private ResumeQualificationsExtractionService qualificationsService;

    @Mock
    private ObjectProvider<ResumeSkillCanonicalizationService> skillServiceProvider;
    @Mock
    private ResumeSkillCanonicalizationService skillService;

    @Mock
    private ObjectProvider<ResumeEmploymentTimelineService> timelineServiceProvider;
    @Mock
    private ObjectProvider<ResumeExtractionProvenanceService> provenanceServiceProvider;
    @Mock
    private ObjectProvider<ResumeVersionService> versionServiceProvider;
    @Mock
    private ObjectProvider<CandidateProfileEnrichmentService> enrichmentServiceProvider;

    private CandidateResumeIntelligenceServiceImpl intelligenceService;

    private User candidateUser;
    private User otherUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherPrincipal;
    private UserDocument testDocument;

    @BeforeEach
    void setUp() {
        when(jobServiceProvider.getIfAvailable()).thenReturn(jobService);
        when(qualityServiceProvider.getIfAvailable()).thenReturn(qualityService);
        when(stagingServiceProvider.getIfAvailable()).thenReturn(stagingService);
        when(contactServiceProvider.getIfAvailable()).thenReturn(contactService);
        when(experienceServiceProvider.getIfAvailable()).thenReturn(experienceService);
        when(qualificationsServiceProvider.getIfAvailable()).thenReturn(qualificationsService);
        when(skillServiceProvider.getIfAvailable()).thenReturn(skillService);

        intelligenceService = new CandidateResumeIntelligenceServiceImpl(
                resumeService,
                userDocumentRepository,
                jobServiceProvider,
                qualityServiceProvider,
                stagingServiceProvider,
                contactServiceProvider,
                experienceServiceProvider,
                qualificationsServiceProvider,
                skillServiceProvider,
                timelineServiceProvider,
                provenanceServiceProvider,
                versionServiceProvider,
                enrichmentServiceProvider
        );

        candidateUser = User.builder().id(101L).email("cand@example.com").role(Role.USER).build();
        candidatePrincipal = UserPrincipal.create(candidateUser);

        otherUser = User.builder().id(999L).email("intruder@example.com").role(Role.USER).build();
        otherPrincipal = UserPrincipal.create(otherUser);

        testDocument = UserDocument.builder()
                .id(501L)
                .user(candidateUser)
                .originalFilename("resume.pdf")
                .fileSize(102400L)
                .mimeType("application/pdf")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("getDashboard: Successfully calculates authoritative metrics and list for candidate")
    void testGetDashboard_Success() {
        CandidateResumeDto r1 = CandidateResumeDto.builder()
                .id(501L)
                .originalFilename("Software_Engineer_CV.pdf")
                .fileSize(102400L)
                .mimeType("application/pdf")
                .version(1)
                .primary(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(resumeService.listResumes(candidatePrincipal)).thenReturn(List.of(r1));

        ResumeProcessingJobDto job = ResumeProcessingJobDto.builder()
                .id(201L)
                .documentId(501L)
                .status(ProcessingJobStatus.COMPLETED)
                .build();
        when(jobService.getLatestJobForDocument(candidatePrincipal, 501L)).thenReturn(job);

        ResumeStagingProfileDto staging = ResumeStagingProfileDto.builder()
                .id(301L)
                .status(ReviewWorkflowStatus.PENDING_REVIEW)
                .build();
        when(stagingService.getLatestStagingForDocument(candidatePrincipal, 501L)).thenReturn(staging);

        ResumeQualityAssessmentProfileDto quality = ResumeQualityAssessmentProfileDto.builder()
                .overallScore(88)
                .passedRulesCount(9)
                .failedRulesCount(1)
                .build();
        when(qualityService.getAssessmentForDocument(candidatePrincipal, 501L)).thenReturn(quality);

        CandidateResumeIntelligenceDashboardDto dashboard = intelligenceService.getDashboard(candidatePrincipal);

        assertThat(dashboard).isNotNull();
        assertThat(dashboard.getTotalResumes()).isEqualTo(1);
        assertThat(dashboard.getCompletedResumes()).isEqualTo(1);
        assertThat(dashboard.getProcessingResumes()).isEqualTo(0);
        assertThat(dashboard.getAwaitingReviewResumes()).isEqualTo(1);
        assertThat(dashboard.getLatestDocumentId()).isEqualTo(501L);

        assertThat(dashboard.getResumes()).hasSize(1);
        var item = dashboard.getResumes().get(0);
        assertThat(item.getFilename()).isEqualTo("Software_Engineer_CV.pdf");
        assertThat(item.getProcessingStatus()).isEqualTo("COMPLETED");
        assertThat(item.getReviewStatus()).isEqualTo("PENDING_REVIEW");
        assertThat(item.getQualityScore()).isEqualTo(88.0);
        assertThat(item.getQualityGrade()).isEqualTo("B");
    }

    @Test
    @DisplayName("getDashboard: Gracefully handles empty candidate resume library")
    void testGetDashboard_EmptyList() {
        when(resumeService.listResumes(candidatePrincipal)).thenReturn(Collections.emptyList());

        CandidateResumeIntelligenceDashboardDto dashboard = intelligenceService.getDashboard(candidatePrincipal);

        assertThat(dashboard).isNotNull();
        assertThat(dashboard.getTotalResumes()).isEqualTo(0);
        assertThat(dashboard.getCompletedResumes()).isEqualTo(0);
        assertThat(dashboard.getResumes()).isEmpty();
    }

    @Test
    @DisplayName("getResumeIntelligenceDetail: Successfully aggregates all section intelligence")
    void testGetResumeIntelligenceDetail_Success() {
        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(testDocument));

        CandidateResumeDto resumeDto = CandidateResumeDto.builder()
                .id(501L)
                .originalFilename("resume.pdf")
                .fileSize(102400L)
                .build();
        when(resumeService.getResume(candidatePrincipal, 501L)).thenReturn(resumeDto);

        ExtractedContactProfileDto contact = ExtractedContactProfileDto.builder()
                .fullName("Jane Doe")
                .primaryEmail("jane@example.com")
                .build();
        when(contactService.getContactForDocument(candidatePrincipal, 501L)).thenReturn(contact);

        ResumeIntelligenceDetailDto detail = intelligenceService.getResumeIntelligenceDetail(candidatePrincipal, 501L);

        assertThat(detail).isNotNull();
        assertThat(detail.getResume()).isNotNull();
        assertThat(detail.getResume().getId()).isEqualTo(501L);
        assertThat(detail.getContact()).isNotNull();
        assertThat(detail.getContact().getFullName()).isEqualTo("Jane Doe");
    }

    @Test
    @DisplayName("getResumeIntelligenceDetail: Throws AccessDeniedException when accessing another user's resume")
    void testGetResumeIntelligenceDetail_BOLA_Forbidden() {
        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(testDocument));

        assertThatThrownBy(() -> intelligenceService.getResumeIntelligenceDetail(otherPrincipal, 501L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied: You do not own resume document ID 501");
    }

    @Test
    @DisplayName("getResumeIntelligenceDetail: Throws ResourceNotFoundException when document does not exist")
    void testGetResumeIntelligenceDetail_NotFound() {
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> intelligenceService.getResumeIntelligenceDetail(candidatePrincipal, 999L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Resume document not found");
    }

    @Test
    @DisplayName("retryProcessing: Triggers jobService.retryJob on failed processing job")
    void testRetryProcessing_Success() {
        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(testDocument));

        ResumeProcessingJobDto failedJob = ResumeProcessingJobDto.builder()
                .id(777L)
                .documentId(501L)
                .status(ProcessingJobStatus.FAILED)
                .build();
        when(jobService.getLatestJobForDocument(candidatePrincipal, 501L)).thenReturn(failedJob);

        ResumeProcessingJobDto retriedJob = ResumeProcessingJobDto.builder()
                .id(777L)
                .documentId(501L)
                .status(ProcessingJobStatus.QUEUED)
                .build();
        when(jobService.retryJob(candidatePrincipal, 777L)).thenReturn(retriedJob);

        ResumeProcessingJobDto result = intelligenceService.retryProcessing(candidatePrincipal, 501L);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ProcessingJobStatus.QUEUED);
        verify(jobService).retryJob(candidatePrincipal, 777L);
    }
}

