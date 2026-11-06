package com.hyrrapp.modules.resumeintelligence.quality;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.quality.dto.ResumeQualityAssessmentProfileDto;
import com.hyrrapp.modules.resumeintelligence.quality.engine.ResumeQualityAssessmentEngine;
import com.hyrrapp.modules.resumeintelligence.quality.entity.ResumeQualityAssessmentEntity;
import com.hyrrapp.modules.resumeintelligence.quality.enums.AssessmentStatus;
import com.hyrrapp.modules.resumeintelligence.quality.model.ResumeQualityAssessmentProfile;
import com.hyrrapp.modules.resumeintelligence.quality.repository.ResumeQualityAssessmentRepository;
import com.hyrrapp.modules.resumeintelligence.quality.service.ResumeQualityAssessmentService;
import com.hyrrapp.modules.resumeintelligence.quality.service.impl.ResumeQualityAssessmentServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 12: Resume Quality Assessment Security & Authorization Tests")
class ResumeQualityAssessmentSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeVersionService resumeVersionService;

    @Mock
    private ResumeQualityAssessmentRepository qualityAssessmentRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeQualityAssessmentEngine qualityEngine;

    @Mock
    private ObjectProvider textExtractionServiceProvider;
    @Mock
    private ObjectProvider formatCompatibilityServiceProvider;
    @Mock
    private ObjectProvider sectionRecognitionServiceProvider;
    @Mock
    private ObjectProvider contactExtractionServiceProvider;
    @Mock
    private ObjectProvider experienceExtractionServiceProvider;
    @Mock
    private ObjectProvider qualificationsExtractionServiceProvider;
    @Mock
    private ObjectProvider skillCanonicalizationServiceProvider;
    @Mock
    private ObjectProvider timelineServiceProvider;

    private ResumeQualityAssessmentService qualityService;

    private User candidateUser;
    private User attackerUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal attackerPrincipal;
    private UserDocument candidateDoc;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        qualityService = new ResumeQualityAssessmentServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                resumeVersionService,
                qualityAssessmentRepository,
                parsingResultRepository,
                qualityEngine,
                textExtractionServiceProvider,
                formatCompatibilityServiceProvider,
                sectionRecognitionServiceProvider,
                contactExtractionServiceProvider,
                experienceExtractionServiceProvider,
                qualificationsExtractionServiceProvider,
                skillCanonicalizationServiceProvider,
                timelineServiceProvider
        );

        candidateUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .name("Jane Candidate")
                .build();

        attackerUser = User.builder()
                .id(200L)
                .email("attacker@example.com")
                .name("Eve Attacker")
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        attackerPrincipal = UserPrincipal.create(attackerUser);

        candidateDoc = UserDocument.builder()
                .id(50L)
                .user(candidateUser)
                .active(true)
                .scanStatus("CLEAN")
                .build();

        resumeVersion = ResumeVersion.builder()
                .id(1L)
                .candidateId(100L)
                .rootDocumentId(50L)
                .versionNumber(1)
                .build();
    }

    @Test
    @DisplayName("Blocks unauthenticated access with AccessDeniedException")
    void testUnauthenticatedAccess() {
        assertThrows(AccessDeniedException.class, () ->
                qualityService.assessQuality(null, 50L));
    }

    @Test
    @DisplayName("Blocks IDOR: Candidate A cannot evaluate Candidate B's resume")
    void testIdorPreventedOnAssessQuality() {
        when(userRepository.findById(attackerPrincipal.getId())).thenReturn(Optional.of(attackerUser));
        when(userDocumentRepository.findById(50L)).thenReturn(Optional.of(candidateDoc));

        assertThrows(AccessDeniedException.class, () ->
                qualityService.assessQuality(attackerPrincipal, 50L));
    }

    @Test
    @DisplayName("Blocks processing of quarantined or infected documents")
    void testQuarantinedDocumentBlocked() {
        candidateDoc.setScanStatus("QUARANTINED");
        when(userRepository.findById(candidatePrincipal.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(50L)).thenReturn(Optional.of(candidateDoc));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                qualityService.assessQuality(candidatePrincipal, 50L));

        assertThat(ex.getMessage()).contains("security scan status");
    }

    @Test
    @DisplayName("Blocks processing of inactive or deleted resumes")
    void testInactiveDocumentBlocked() {
        candidateDoc.setActive(false);
        when(userRepository.findById(candidatePrincipal.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(50L)).thenReturn(Optional.of(candidateDoc));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                qualityService.assessQuality(candidatePrincipal, 50L));

        assertThat(ex.getMessage()).contains("inactive or marked for deletion");
    }

    @Test
    @DisplayName("Throws ResourceNotFoundException when resume document does not exist")
    void testNonExistentDocumentThrowsNotFound() {
        when(userRepository.findById(candidatePrincipal.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                qualityService.assessQuality(candidatePrincipal, 999L));
    }

    @Test
    @DisplayName("Blocks IDOR when retrieving assessment for specific version")
    void testIdorPreventedOnVersionRetrieval() {
        when(userRepository.findById(attackerPrincipal.getId())).thenReturn(Optional.of(attackerUser));

        UserDocument attackerDoc = UserDocument.builder()
                .id(75L)
                .user(attackerUser)
                .active(true)
                .build();
        when(userDocumentRepository.findById(75L)).thenReturn(Optional.of(attackerDoc));

        ResumeVersion stolenVersion = ResumeVersion.builder()
                .id(2L)
                .candidateId(100L) // belongs to candidate, not attacker
                .rootDocumentId(75L)
                .versionNumber(1)
                .build();
        when(versionRepository.findByRootDocumentIdAndVersionNumber(75L, 1)).thenReturn(Optional.of(stolenVersion));

        assertThrows(AccessDeniedException.class, () ->
                qualityService.getAssessmentForVersion(attackerPrincipal, 75L, 1));
    }

    @Test
    @DisplayName("Calculates and persists quality assessment successfully for authorized candidate")
    void testSuccessfulAssessment() {
        when(userRepository.findById(candidatePrincipal.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(50L)).thenReturn(Optional.of(candidateDoc));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, candidateDoc)).thenReturn(resumeVersion);

        ResumeQualityAssessmentProfile mockProfile = ResumeQualityAssessmentProfile.builder()
                .resumeVersionId(1L)
                .documentId(50L)
                .candidateId(100L)
                .overallScore(85)
                .status(AssessmentStatus.COMPLETE)
                .passedRulesCount(20)
                .failedRulesCount(1)
                .totalIssuesCount(1)
                .recommendations(List.of("Keep up the good work"))
                .build();

        when(qualityEngine.evaluateQuality(any())).thenReturn(mockProfile);

        ResumeQualityAssessmentEntity savedEntity = ResumeQualityAssessmentEntity.builder()
                .id(10L)
                .resumeVersion(resumeVersion)
                .document(candidateDoc)
                .candidate(candidateUser)
                .overallScore(85)
                .status(AssessmentStatus.COMPLETE)
                .calculatedAt(LocalDateTime.now())
                .build();

        when(qualityAssessmentRepository.findByResumeVersionId(1L)).thenReturn(Optional.empty());
        when(qualityAssessmentRepository.save(any())).thenReturn(savedEntity);

        ResumeQualityAssessmentProfileDto result = qualityService.assessQuality(candidatePrincipal, 50L);

        assertThat(result).isNotNull();
        assertThat(result.getOverallScore()).isEqualTo(85);
        assertThat(result.getStatus()).isEqualTo(AssessmentStatus.COMPLETE);
        verify(qualityAssessmentRepository).save(any());
    }
}
