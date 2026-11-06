package com.hyrrapp.modules.resumeintelligence.provenance;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.provenance.dto.ResumeProvenanceProfileDto;
import com.hyrrapp.modules.resumeintelligence.provenance.engine.ResumeExtractionProvenanceEngine;
import com.hyrrapp.modules.resumeintelligence.provenance.entity.ResumeExtractionProvenanceEntity;
import com.hyrrapp.modules.resumeintelligence.provenance.enums.ProvenanceProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.provenance.model.ResumeProvenanceProfile;
import com.hyrrapp.modules.resumeintelligence.provenance.repository.ResumeExtractionProvenanceRepository;
import com.hyrrapp.modules.resumeintelligence.provenance.service.ResumeExtractionProvenanceService;
import com.hyrrapp.modules.resumeintelligence.provenance.service.impl.ResumeExtractionProvenanceServiceImpl;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 13: Resume Extraction Provenance Security & Authorization Tests")
class ResumeExtractionProvenanceSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeVersionService resumeVersionService;

    @Mock
    private ResumeExtractionProvenanceRepository provenanceRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeExtractionProvenanceEngine provenanceEngine;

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
    @Mock
    private ObjectProvider qualityServiceProvider;

    private ResumeExtractionProvenanceService provenanceService;

    private User candidateUser;
    private User attackerUser;
    private UserDocument candidateDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        provenanceService = new ResumeExtractionProvenanceServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                resumeVersionService,
                provenanceRepository,
                parsingResultRepository,
                provenanceEngine,
                textExtractionServiceProvider,
                formatCompatibilityServiceProvider,
                sectionRecognitionServiceProvider,
                contactExtractionServiceProvider,
                experienceExtractionServiceProvider,
                qualificationsExtractionServiceProvider,
                skillCanonicalizationServiceProvider,
                timelineServiceProvider,
                qualityServiceProvider
        );

        candidateUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .firstName("Candidate")
                .lastName("One")
                .build();

        attackerUser = User.builder()
                .id(200L)
                .email("attacker@example.com")
                .firstName("Attacker")
                .lastName("Two")
                .build();

        candidateDocument = UserDocument.builder()
                .id(1000L)
                .user(candidateUser)
                .active(true)
                .scanStatus("CLEAN")
                .build();

        resumeVersion = ResumeVersion.builder()
                .id(50L)
                .candidateId(candidateUser.getId())
                .documentId(candidateDocument.getId())
                .versionNumber(1)
                .build();
    }

    @Test
    @DisplayName("rejects unauthenticated access when principal is null")
    void rejectsUnauthenticatedAccess() {
        assertThrows(AccessDeniedException.class, () ->
                provenanceService.traceProvenance(null, 1000L));

        assertThrows(AccessDeniedException.class, () ->
                provenanceService.getProvenanceForDocument(null, 1000L));
    }

    @Test
    @DisplayName("rejects cross-candidate IDOR attempt when user does not own the resume document")
    void rejectsCrossCandidateIdorAttempt() {
        UserPrincipal attackerPrincipal = UserPrincipal.create(attackerUser);

        when(userRepository.findById(attackerUser.getId())).thenReturn(Optional.of(attackerUser));
        when(userDocumentRepository.findById(1000L)).thenReturn(Optional.of(candidateDocument));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                provenanceService.traceProvenance(attackerPrincipal, 1000L));

        assertThat(ex.getMessage()).contains("You do not have permission to access this resume");
        verifyNoInteractions(provenanceEngine);
    }

    @Test
    @DisplayName("blocks provenance evaluation on malware-infected resume document")
    void blocksMalwareInfectedDocument() {
        UserPrincipal principal = UserPrincipal.create(candidateUser);
        candidateDocument.setScanStatus("INFECTED");

        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(1000L)).thenReturn(Optional.of(candidateDocument));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                provenanceService.traceProvenance(principal, 1000L));

        assertThat(ex.getMessage()).contains("cannot be processed due to security scan status");
        verifyNoInteractions(provenanceEngine);
    }

    @Test
    @DisplayName("rejects access to inactive or deleted resume document")
    void rejectsInactiveDocument() {
        UserPrincipal principal = UserPrincipal.create(candidateUser);
        candidateDocument.setActive(false);

        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(1000L)).thenReturn(Optional.of(candidateDocument));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                provenanceService.traceProvenance(principal, 1000L));

        assertThat(ex.getMessage()).contains("inactive or marked for deletion");
    }

    @Test
    @DisplayName("allows authorized document owner to trace provenance and persist entity")
    void allowsAuthorizedOwner() {
        UserPrincipal principal = UserPrincipal.create(candidateUser);

        when(userRepository.findById(candidateUser.getId())).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(1000L)).thenReturn(Optional.of(candidateDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, candidateDocument)).thenReturn(resumeVersion);

        ResumeProvenanceProfile mockProfile = ResumeProvenanceProfile.builder()
                .resumeVersionId(resumeVersion.getId())
                .documentId(candidateDocument.getId())
                .candidateId(candidateUser.getId())
                .status(ProvenanceProcessingStatus.COMPLETED)
                .methodologyVersion("v1.0")
                .totalFieldsCount(10)
                .fieldsWithEvidenceCount(10)
                .highConfidenceCount(8)
                .moderateConfidenceCount(2)
                .lowConfidenceCount(0)
                .unassessedCount(0)
                .requiresReviewCount(0)
                .coveragePercentage(100.0)
                .averageConfidenceScore(91.0)
                .fieldRecords(Collections.emptyList())
                .build();

        when(provenanceEngine.evaluateProvenance(any())).thenReturn(mockProfile);

        ResumeExtractionProvenanceEntity mockEntity = ResumeExtractionProvenanceEntity.builder()
                .id(1L)
                .resumeVersion(resumeVersion)
                .document(candidateDocument)
                .candidate(candidateUser)
                .status(ProvenanceProcessingStatus.COMPLETED)
                .coveragePercentage(100.0)
                .averageConfidenceScore(91.0)
                .totalFieldsCount(10)
                .fieldsWithEvidenceCount(10)
                .extractedAt(LocalDateTime.now())
                .build();

        when(provenanceRepository.findByResumeVersionId(resumeVersion.getId())).thenReturn(Optional.empty());
        when(provenanceRepository.save(any())).thenReturn(mockEntity);
        when(parsingResultRepository.findByResumeVersionId(resumeVersion.getId())).thenReturn(Optional.empty());

        ResumeProvenanceProfileDto result = provenanceService.traceProvenance(principal, 1000L);

        assertThat(result).isNotNull();
        assertThat(result.getCoveragePercentage()).isEqualTo(100.0);
        assertThat(result.getAverageConfidenceScore()).isEqualTo(91.0);
        verify(provenanceRepository, times(1)).save(any(ResumeExtractionProvenanceEntity.class));
    }
}

