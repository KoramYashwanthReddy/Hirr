package com.hyrrapp.modules.resumeintelligence.contact.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.engine.ResumeContactExtractionEngine;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactProfile;
import com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.contact.service.impl.ResumeContactExtractionServiceImpl;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.section.dto.RecognizedSectionDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 07: Candidate Contact Extraction Security and Service Tests")
class ResumeContactExtractionSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeContactExtractionRepository contactExtractionRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeContactExtractionEngine extractionEngine;

    @Mock
    private ResumeFormatCompatibilityService formatCompatibilityService;

    @Mock
    private ResumeSectionRecognitionService sectionRecognitionService;

    @Mock
    private ResumeVersionService resumeVersionService;

    private ResumeContactExtractionServiceImpl service;

    private User candidateUser;
    private User unauthorizedUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal unauthorizedPrincipal;
    private UserDocument cleanDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        service = new ResumeContactExtractionServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                contactExtractionRepository,
                parsingResultRepository,
                extractionEngine,
                formatCompatibilityService,
                sectionRecognitionService,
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
                service.extractContact(null, 500L));

        assertThrows(AccessDeniedException.class, () ->
                service.getContactForDocument(null, 500L));

        assertThrows(AccessDeniedException.class, () ->
                service.getContactForVersion(null, 500L, 1));
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR attacks on extractContact")
    void preventsCrossCandidateIdorOnExtract() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.extractContact(unauthorizedPrincipal, 500L));

        verify(extractionEngine, never()).extractContactInfo(any(), any(), any(), any(), any());
        verify(contactExtractionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR attacks on getContactForDocument")
    void preventsCrossCandidateIdorOnGetContact() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.getContactForDocument(unauthorizedPrincipal, 500L));
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR on getContactForVersion")
    void preventsCrossCandidateIdorOnGetVersionContact() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.getContactForVersion(unauthorizedPrincipal, 500L, 1));
    }

    @Test
    @DisplayName("Security: Fail-closed policy blocks INFECTED, QUARANTINED, and SCAN_FAILED documents")
    void blocksInfectedAndQuarantinedDocumentsFailClosed() {
        for (String maliciousStatus : List.of("INFECTED", "QUARANTINED", "SCAN_FAILED")) {
            UserDocument dangerousDoc = UserDocument.builder()
                    .id(600L)
                    .user(candidateUser)
                    .originalFilename("suspicious.pdf")
                    .scanStatus(maliciousStatus)
                    .active(true)
                    .build();

            when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
            when(userDocumentRepository.findById(600L)).thenReturn(Optional.of(dangerousDoc));

            assertThrows(AccessDeniedException.class, () ->
                    service.extractContact(candidatePrincipal, 600L));

            verify(extractionEngine, never()).extractContactInfo(any(), any(), any(), any(), any());
        }
    }

    @Test
    @DisplayName("Security: Rejects inactive or soft-deleted resume document")
    void rejectsInactiveDocument() {
        UserDocument inactiveDoc = UserDocument.builder()
                .id(700L)
                .user(candidateUser)
                .originalFilename("deleted.pdf")
                .scanStatus("CLEAN")
                .active(false)
                .build();

        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(700L)).thenReturn(Optional.of(inactiveDoc));

        assertThrows(BadRequestException.class, () ->
                service.extractContact(candidatePrincipal, 700L));
    }

    @Test
    @DisplayName("Service: Rejects non-existent document ID with ResourceNotFoundException")
    void rejectsNonExistentDocument() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.extractContact(candidatePrincipal, 999L));
    }

    @Test
    @DisplayName("Service: Successfully extracts, persists contact information, and syncs parsing result")
    void successfullyExtractsAndPersistsContact() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        LayoutAdaptationResultDto layoutDto = LayoutAdaptationResultDto.builder()
                .documentId(500L)
                .adaptedText("Jane Doe\njane@example.com | (555) 0199\nSan Francisco, CA")
                .build();
        when(formatCompatibilityService.getLayoutForDocument(candidatePrincipal, 500L)).thenReturn(layoutDto);

        SectionRecognitionResultDto sectionDto = SectionRecognitionResultDto.builder()
                .documentId(500L)
                .sections(List.of(
                        RecognizedSectionDto.builder()
                                .orderIndex(0)
                                .sectionType(SectionType.CONTACT)
                                .originalHeading("Contact")
                                .normalizedHeading("contact")
                                .content("Jane Doe\njane@example.com | (555) 0199\nSan Francisco, CA")
                                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                                .startLine(1)
                                .endLine(3)
                                .lineCount(3)
                                .build()
                ))
                .build();
        when(sectionRecognitionService.getSectionsForDocument(candidatePrincipal, 500L)).thenReturn(sectionDto);

        ExtractedContactProfile mockProfile = ExtractedContactProfile.builder()
                .resumeVersionId(10L)
                .documentId(500L)
                .candidateId(100L)
                .fullName("Jane Doe")
                .firstName("Jane")
                .lastName("Doe")
                .primaryEmail("jane@example.com")
                .primaryPhone("+15550199")
                .formattedLocation("San Francisco, CA")
                .status(ContactExtractionStatus.COMPLETED)
                .fieldsExtractedCount(4)
                .build();

        when(extractionEngine.extractContactInfo(eq(10L), eq(500L), eq(100L), any(), any()))
                .thenReturn(mockProfile);

        when(contactExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());

        when(contactExtractionRepository.save(any(ResumeContactExtractionEntity.class)))
                .thenAnswer(invocation -> {
                    ResumeContactExtractionEntity entity = invocation.getArgument(0);
                    entity.setId(1L);
                    return entity;
                });

        when(parsingResultRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());

        ExtractedContactProfileDto result = service.extractContact(candidatePrincipal, 500L);

        assertNotNull(result);
        assertEquals("Jane Doe", result.getFullName());
        assertEquals("jane@example.com", result.getPrimaryEmail());
        assertEquals("+15550199", result.getPrimaryPhone());
        assertEquals(ContactExtractionStatus.COMPLETED, result.getStatus());

        verify(contactExtractionRepository, times(1)).save(any(ResumeContactExtractionEntity.class));
        verify(parsingResultRepository, times(1)).save(any(ResumeParsingResultEntity.class));
    }

    @Test
    @DisplayName("Service: Returns cached contact profile if already extracted without re-executing engine")
    void returnsExistingContactIfAlreadyExtracted() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        ResumeContactExtractionEntity existing = ResumeContactExtractionEntity.builder()
                .id(1L)
                .resumeVersion(resumeVersion)
                .candidate(candidateUser)
                .document(cleanDocument)
                .fullName("Alex Chen")
                .primaryEmail("alex@chen.com")
                .primaryPhone("+14155551234")
                .status(ContactExtractionStatus.COMPLETED)
                .fieldsExtractedCount(3)
                .extractedAt(LocalDateTime.now())
                .build();

        when(contactExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.of(existing));

        ExtractedContactProfileDto result = service.getContactForDocument(candidatePrincipal, 500L);

        assertNotNull(result);
        assertEquals("Alex Chen", result.getFullName());
        assertEquals("alex@chen.com", result.getPrimaryEmail());
        verify(extractionEngine, never()).extractContactInfo(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Service: Retrieves contact extraction for specific version number")
    void retrievesContactForSpecificVersion() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 1)).thenReturn(Optional.of(resumeVersion));

        ResumeContactExtractionEntity versionEntity = ResumeContactExtractionEntity.builder()
                .id(2L)
                .resumeVersion(resumeVersion)
                .candidate(candidateUser)
                .document(cleanDocument)
                .fullName("Sarah Connor")
                .primaryEmail("sarah@resistance.org")
                .status(ContactExtractionStatus.COMPLETED)
                .fieldsExtractedCount(2)
                .extractedAt(LocalDateTime.now())
                .build();

        when(contactExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.of(versionEntity));

        ExtractedContactProfileDto result = service.getContactForVersion(candidatePrincipal, 500L, 1);

        assertNotNull(result);
        assertEquals("Sarah Connor", result.getFullName());
        assertEquals("sarah@resistance.org", result.getPrimaryEmail());
    }

    @Test
    @DisplayName("Service: Throws ResourceNotFoundException when requested version does not exist")
    void throwsResourceNotFoundWhenVersionDoesNotExist() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.getContactForVersion(candidatePrincipal, 500L, 99));
    }
}

