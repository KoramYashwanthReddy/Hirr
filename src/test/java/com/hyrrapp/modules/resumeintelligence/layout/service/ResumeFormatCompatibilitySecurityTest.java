package com.hyrrapp.modules.resumeintelligence.layout.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.service.DocumentTextExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.engine.ResumeLayoutAdaptationEngine;
import com.hyrrapp.modules.resumeintelligence.layout.entity.ResumeLayoutAdaptationEntity;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.layout.repository.ResumeLayoutAdaptationRepository;
import com.hyrrapp.modules.resumeintelligence.layout.service.impl.ResumeFormatCompatibilityServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 05: Resume Format Compatibility Security and Service Tests")
class ResumeFormatCompatibilitySecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeExtractionResultRepository extractionResultRepository;

    @Mock
    private ResumeLayoutAdaptationRepository layoutAdaptationRepository;

    @Mock
    private ResumeLayoutAdaptationEngine layoutEngine;

    @Mock
    private DocumentTextExtractionService extractionService;

    @Mock
    private ResumeVersionService resumeVersionService;

    private ResumeFormatCompatibilityServiceImpl service;

    private User candidateUser;
    private User unauthorizedUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal unauthorizedPrincipal;
    private UserDocument cleanDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        service = new ResumeFormatCompatibilityServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                extractionResultRepository,
                layoutAdaptationRepository,
                layoutEngine,
                extractionService,
                resumeVersionService
        );

        candidateUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .build();

        unauthorizedUser = User.builder()
                .id(200L)
                .email("attacker@example.com")
                .build();

        candidatePrincipal = UserPrincipal.builder().id(100L).email("candidate@example.com").build();
        unauthorizedPrincipal = UserPrincipal.builder().id(200L).email("attacker@example.com").build();

        cleanDocument = UserDocument.builder()
                .id(10L)
                .user(candidateUser)
                .originalFilename("alice_resume.pdf")
                .storageReference("doc/uuid-1.pdf")
                .category("RESUME")
                .mimeType("application/pdf")
                .fileSize(1024L)
                .active(true)
                .scanStatus("CLEAN")
                .version(1)
                .build();

        resumeVersion = ResumeVersion.builder()
                .id(50L)
                .candidate(candidateUser)
                .document(cleanDocument)
                .rootDocumentId(10L)
                .versionNumber(1)
                .current(true)
                .fileName("alice_resume.pdf")
                .fileSize(1024L)
                .mimeType("application/pdf")
                .build();
    }

    @Test
    @DisplayName("Unauthenticated principal access is strictly denied")
    void testUnauthenticatedAccessRejected() {
        assertThrows(AccessDeniedException.class, () -> service.adaptLayout(null, 10L));
        assertThrows(AccessDeniedException.class, () -> service.getLayoutForDocument(null, 10L));
        assertThrows(AccessDeniedException.class, () -> service.getLayoutForVersion(null, 10L, 1));
    }

    @Test
    @DisplayName("Candidate cannot access or adapt layout of another candidate's document (IDOR defense)")
    void testCrossCandidateAccessRejected() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(10L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () -> service.adaptLayout(unauthorizedPrincipal, 10L));
        assertThrows(AccessDeniedException.class, () -> service.getLayoutForDocument(unauthorizedPrincipal, 10L));
        assertThrows(AccessDeniedException.class, () -> service.getLayoutForVersion(unauthorizedPrincipal, 10L, 1));
    }

    @Test
    @DisplayName("Quarantined or infected document is blocked from layout adaptation (fail-closed)")
    void testQuarantinedDocumentBlocked() {
        UserDocument quarantinedDoc = UserDocument.builder()
                .id(11L)
                .user(candidateUser)
                .originalFilename("infected_resume.pdf")
                .storageReference("doc/quarantine-1.pdf")
                .category("RESUME")
                .mimeType("application/pdf")
                .fileSize(2048L)
                .active(true)
                .scanStatus("QUARANTINED")
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(11L)).thenReturn(Optional.of(quarantinedDoc));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> service.adaptLayout(candidatePrincipal, 11L));
        assertTrue(ex.getMessage().contains("quarantined") || ex.getMessage().contains("security"));
    }

    @Test
    @DisplayName("Inactive or marked-for-deletion document is rejected")
    void testInactiveDocumentRejected() {
        UserDocument inactiveDoc = UserDocument.builder()
                .id(12L)
                .user(candidateUser)
                .originalFilename("deleted_resume.pdf")
                .storageReference("doc/deleted-1.pdf")
                .category("RESUME")
                .mimeType("application/pdf")
                .fileSize(1024L)
                .active(false)
                .scanStatus("CLEAN")
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(12L)).thenReturn(Optional.of(inactiveDoc));

        assertThrows(BadRequestException.class, () -> service.adaptLayout(candidatePrincipal, 12L));
    }

    @Test
    @DisplayName("Successful layout adaptation persists result and returns DTO")
    void testAdaptLayoutSuccessAndPersistence() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(10L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        ResumeExtractionResultEntity extEntity = ResumeExtractionResultEntity.builder()
                .id(1L)
                .resumeVersion(resumeVersion)
                .document(cleanDocument)
                .candidate(candidateUser)
                .status("COMPLETED")
                .detectedFormat("PDF")
                .extractionEngine("Apache PDFBox")
                .normalizedText("ALICE JOHNSON\nSenior Java 21 Engineer")
                .pageCount(1)
                .build();

        when(extractionResultRepository.findByResumeVersionId(resumeVersion.getId())).thenReturn(Optional.of(extEntity));

        LayoutAdaptationResult adaptation = LayoutAdaptationResult.builder()
                .resumeVersionId(resumeVersion.getId())
                .documentId(cleanDocument.getId())
                .candidateId(candidateUser.getId())
                .layoutProfile(LayoutProfile.SINGLE_COLUMN)
                .compatibilityStatus(LayoutCompatibilityStatus.COMPATIBLE)
                .adaptedText("ALICE JOHNSON\nSenior Java 21 Engineer")
                .structuralBlocks(List.of())
                .strippedHeadersCount(0)
                .strippedFootersCount(0)
                .warnings(List.of())
                .durationMs(42L)
                .adaptedAt(Instant.now())
                .build();

        when(layoutEngine.adaptLayoutFromEntity(extEntity)).thenReturn(adaptation);
        when(layoutAdaptationRepository.findByResumeVersionId(resumeVersion.getId())).thenReturn(Optional.empty());

        when(layoutAdaptationRepository.save(any(ResumeLayoutAdaptationEntity.class)))
                .thenAnswer(inv -> {
                    ResumeLayoutAdaptationEntity saved = inv.getArgument(0);
                    saved.setId(99L);
                    saved.setAdaptedAt(LocalDateTime.now());
                    return saved;
                });

        LayoutAdaptationResultDto result = service.adaptLayout(candidatePrincipal, 10L);

        assertNotNull(result);
        assertEquals(LayoutProfile.SINGLE_COLUMN, result.getLayoutProfile());
        assertEquals(LayoutCompatibilityStatus.COMPATIBLE, result.getCompatibilityStatus());
        assertEquals("ALICE JOHNSON\nSenior Java 21 Engineer", result.getAdaptedText());

        verify(layoutAdaptationRepository, times(1)).save(any(ResumeLayoutAdaptationEntity.class));
    }

    @Test
    @DisplayName("getLayoutForVersion returns persisted layout adaptation for valid version")
    void testGetLayoutForVersionSuccess() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(10L)).thenReturn(Optional.of(cleanDocument));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(10L, 1)).thenReturn(Optional.of(resumeVersion));

        ResumeLayoutAdaptationEntity savedEntity = ResumeLayoutAdaptationEntity.builder()
                .id(99L)
                .resumeVersion(resumeVersion)
                .document(cleanDocument)
                .candidate(candidateUser)
                .layoutProfile(LayoutProfile.MULTI_COLUMN_LEFT_RAIL)
                .compatibilityStatus(LayoutCompatibilityStatus.MULTI_COLUMN_ADAPTED)
                .adaptedText("Linearized Column Text")
                .structuralBlocksJson("[]")
                .strippedHeadersCount(1)
                .strippedFootersCount(1)
                .durationMs(35L)
                .adaptedAt(LocalDateTime.now())
                .build();

        when(layoutAdaptationRepository.findByResumeVersionId(resumeVersion.getId())).thenReturn(Optional.of(savedEntity));

        LayoutAdaptationResultDto dto = service.getLayoutForVersion(candidatePrincipal, 10L, 1);

        assertNotNull(dto);
        assertEquals(LayoutProfile.MULTI_COLUMN_LEFT_RAIL, dto.getLayoutProfile());
        assertEquals(LayoutCompatibilityStatus.MULTI_COLUMN_ADAPTED, dto.getCompatibilityStatus());
        assertEquals(1, dto.getStrippedHeadersCount());
        assertEquals(1, dto.getStrippedFootersCount());
    }
}

