package com.hyrrapp.modules.resumeintelligence.section.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.engine.ResumeSectionFsmEngine;
import com.hyrrapp.modules.resumeintelligence.section.entity.ResumeSectionRecognitionEntity;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.section.model.SectionRecognitionResult;
import com.hyrrapp.modules.resumeintelligence.section.repository.ResumeSectionRecognitionRepository;
import com.hyrrapp.modules.resumeintelligence.section.service.impl.ResumeSectionRecognitionServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 06: Resume Section Recognition Security and Service Tests")
class ResumeSectionRecognitionSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeSectionRecognitionRepository sectionRecognitionRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeSectionFsmEngine fsmEngine;

    @Mock
    private ResumeFormatCompatibilityService formatCompatibilityService;

    @Mock
    private ResumeVersionService resumeVersionService;

    private ResumeSectionRecognitionServiceImpl service;

    private User candidateUser;
    private User unauthorizedUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal unauthorizedPrincipal;
    private UserDocument cleanDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        service = new ResumeSectionRecognitionServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                sectionRecognitionRepository,
                parsingResultRepository,
                fsmEngine,
                formatCompatibilityService,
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

        candidatePrincipal = UserPrincipal.create(candidateUser);
        unauthorizedPrincipal = UserPrincipal.create(unauthorizedUser);

        cleanDocument = UserDocument.builder()
                .id(500L)
                .user(candidateUser)
                .originalFilename("resume.pdf")
                .scanStatus("CLEAN")
                .active(true)
                .build();

        resumeVersion = ResumeVersion.builder()
                .id(10L)
                .candidate(candidateUser)
                .rootDocumentId(500L)
                .document(cleanDocument)
                .versionNumber(1)
                .fileName("resume.pdf")
                .current(true)
                .build();
    }

    @Test
    @DisplayName("Security: Blocks unauthenticated access with AccessDeniedException")
    void blocksUnauthenticatedAccess() {
        assertThrows(AccessDeniedException.class, () ->
                service.recognizeSections(null, 500L));

        assertThrows(AccessDeniedException.class, () ->
                service.getSectionsForDocument(null, 500L));

        assertThrows(AccessDeniedException.class, () ->
                service.getSectionsForVersion(null, 500L, 1));
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR attacks on section recognition")
    void preventsCrossCandidateIdorOnRecognize() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.recognizeSections(unauthorizedPrincipal, 500L));

        verify(fsmEngine, never()).recognizeSectionsFromText(any(), any(), any(), any());
        verify(sectionRecognitionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR attacks on getSectionsForDocument")
    void preventsCrossCandidateIdorOnGetSections() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.getSectionsForDocument(unauthorizedPrincipal, 500L));
    }

    @Test
    @DisplayName("Security: Fail-closed policy blocks INFECTED documents")
    void blocksInfectedDocumentFailClosed() {
        UserDocument infectedDoc = UserDocument.builder()
                .id(501L)
                .user(candidateUser)
                .originalFilename("malware.pdf")
                .scanStatus("INFECTED")
                .active(true)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(infectedDoc));

        assertThrows(AccessDeniedException.class, () ->
                service.recognizeSections(candidatePrincipal, 501L));

        verify(fsmEngine, never()).recognizeSectionsFromText(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Security: Fail-closed policy blocks QUARANTINED and SCAN_FAILED documents")
    void blocksQuarantinedAndScanFailedDocuments() {
        UserDocument quarantinedDoc = UserDocument.builder()
                .id(502L)
                .user(candidateUser)
                .originalFilename("suspicious.pdf")
                .scanStatus("QUARANTINED")
                .active(true)
                .build();

        UserDocument scanFailedDoc = UserDocument.builder()
                .id(503L)
                .user(candidateUser)
                .originalFilename("broken.pdf")
                .scanStatus("SCAN_FAILED")
                .active(true)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(502L)).thenReturn(Optional.of(quarantinedDoc));
        when(userDocumentRepository.findById(503L)).thenReturn(Optional.of(scanFailedDoc));

        assertThrows(AccessDeniedException.class, () ->
                service.recognizeSections(candidatePrincipal, 502L));

        assertThrows(AccessDeniedException.class, () ->
                service.recognizeSections(candidatePrincipal, 503L));
    }

    @Test
    @DisplayName("Throws BadRequestException for inactive document and ResourceNotFoundException for missing document")
    void throwsNotFoundForInactiveOrMissingDocument() {
        UserDocument inactiveDoc = UserDocument.builder()
                .id(504L)
                .user(candidateUser)
                .scanStatus("CLEAN")
                .active(false)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(504L)).thenReturn(Optional.of(inactiveDoc));
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(com.hyrrapp.common.exception.BadRequestException.class, () ->
                service.recognizeSections(candidatePrincipal, 504L));

        assertThrows(ResourceNotFoundException.class, () ->
                service.recognizeSections(candidatePrincipal, 999L));
    }

    @Test
    @DisplayName("Service: Successfully recognizes sections, persists entity, and syncs parsing result")
    void successfullyRecognizesSectionsAndPersists() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        LayoutAdaptationResultDto layoutDto = LayoutAdaptationResultDto.builder()
                .adaptedText("Contact\njohn@example.com\n\nSKILLS\nJava, Spring Boot\n\nEXPERIENCE\nSenior Developer")
                .build();
        when(formatCompatibilityService.getLayoutForDocument(candidatePrincipal, 500L)).thenReturn(layoutDto);

        RecognizedSection contactSec = RecognizedSection.builder()
                .orderIndex(0)
                .sectionType(SectionType.CONTACT)
                .originalHeading("Contact")
                .normalizedHeading("contact")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .content("john@example.com")
                .lineCount(1)
                .startLine(1)
                .endLine(2)
                .build();

        RecognizedSection skillsSec = RecognizedSection.builder()
                .orderIndex(1)
                .sectionType(SectionType.SKILLS)
                .originalHeading("SKILLS")
                .normalizedHeading("skills")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .content("Java, Spring Boot")
                .lineCount(1)
                .startLine(4)
                .endLine(5)
                .build();

        SectionRecognitionResult fsmResult = SectionRecognitionResult.builder()
                .resumeVersionId(10L)
                .documentId(500L)
                .candidateId(100L)
                .status(RecognitionStatus.COMPLETED)
                .engineVersion("1.0.0")
                .sectionsCount(2)
                .sectionsDetected(List.of("CONTACT", "SKILLS"))
                .sections(List.of(contactSec, skillsSec))
                .warnings(List.of())
                .durationMs(42L)
                .recognizedAt(Instant.now())
                .build();

        when(fsmEngine.recognizeSectionsFromText(eq(10L), eq(500L), eq(100L), anyString())).thenReturn(fsmResult);
        when(sectionRecognitionRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());
        when(sectionRecognitionRepository.save(any(ResumeSectionRecognitionEntity.class))).thenAnswer(inv -> {
            ResumeSectionRecognitionEntity saved = inv.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        when(parsingResultRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());

        SectionRecognitionResultDto dto = service.recognizeSections(candidatePrincipal, 500L);

        assertNotNull(dto);
        assertEquals(RecognitionStatus.COMPLETED, dto.getStatus());
        assertEquals(2, dto.getSectionsCount());
        assertEquals(2, dto.getSections().size());
        assertEquals("1.0.0", dto.getEngineVersion());

        verify(sectionRecognitionRepository).save(any(ResumeSectionRecognitionEntity.class));
        verify(parsingResultRepository).save(any(ResumeParsingResultEntity.class));
    }

    @Test
    @DisplayName("Service: Retrieves existing sections for document and specific version")
    void retrievesExistingSectionsForDocumentAndVersion() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        ResumeSectionRecognitionEntity entity = ResumeSectionRecognitionEntity.builder()
                .id(1L)
                .resumeVersion(resumeVersion)
                .document(cleanDocument)
                .candidate(candidateUser)
                .status(RecognitionStatus.COMPLETED)
                .engineVersion("1.0.0")
                .sectionsCount(3)
                .sectionsDetected("CONTACT,EXPERIENCE,SKILLS")
                .sectionsJson("[{\"sectionType\":\"SKILLS\",\"originalHeading\":\"SKILLS\",\"lineCount\":3}]")
                .durationMs(30L)
                .recognizedAt(LocalDateTime.now())
                .build();

        when(sectionRecognitionRepository.findByResumeVersionId(10L)).thenReturn(Optional.of(entity));

        SectionRecognitionResultDto docSections = service.getSectionsForDocument(candidatePrincipal, 500L);
        assertNotNull(docSections);
        assertEquals(3, docSections.getSectionsCount());
        assertEquals(RecognitionStatus.COMPLETED, docSections.getStatus());

        // Test specific version retrieval
        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 1)).thenReturn(Optional.of(resumeVersion));

        SectionRecognitionResultDto verSections = service.getSectionsForVersion(candidatePrincipal, 500L, 1);
        assertNotNull(verSections);
        assertEquals(3, verSections.getSectionsCount());
        assertEquals(10L, verSections.getResumeVersionId());
    }
}

