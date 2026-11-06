package com.hyrrapp.modules.resumeintelligence.experience.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.engine.ResumeExperienceExtractionEngine;
import com.hyrrapp.modules.resumeintelligence.experience.entity.ResumeExperienceExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.experience.enums.EmploymentType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.ExperienceExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.experience.enums.LocationType;
import com.hyrrapp.modules.resumeintelligence.experience.enums.RecordCompleteness;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceProfile;
import com.hyrrapp.modules.resumeintelligence.experience.model.ExtractedExperienceRecord;
import com.hyrrapp.modules.resumeintelligence.experience.repository.ResumeExperienceExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.experience.service.impl.ResumeExperienceExtractionServiceImpl;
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
@DisplayName("Module 08: Employment History Extraction Security and Service Tests")
class ResumeExperienceExtractionSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeExperienceExtractionRepository experienceExtractionRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeExperienceExtractionEngine extractionEngine;

    @Mock
    private ResumeFormatCompatibilityService formatCompatibilityService;

    @Mock
    private ResumeSectionRecognitionService sectionRecognitionService;

    @Mock
    private ResumeVersionService resumeVersionService;

    private ResumeExperienceExtractionServiceImpl service;

    private User candidateUser;
    private User unauthorizedUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal unauthorizedPrincipal;
    private UserDocument cleanDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        service = new ResumeExperienceExtractionServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                experienceExtractionRepository,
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
                service.extractExperience(null, 500L));

        assertThrows(AccessDeniedException.class, () ->
                service.getExperienceForDocument(null, 500L));

        assertThrows(AccessDeniedException.class, () ->
                service.getExperienceForVersion(null, 500L, 1));
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR attacks on extractExperience")
    void preventsCrossCandidateIdorOnExtract() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.extractExperience(unauthorizedPrincipal, 500L));

        verify(extractionEngine, never()).extractExperience(any(), any(), any(), any(), any());
        verify(experienceExtractionRepository, never()).save(any());
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR attacks on getExperienceForDocument")
    void preventsCrossCandidateIdorOnGetExperience() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.getExperienceForDocument(unauthorizedPrincipal, 500L));
    }

    @Test
    @DisplayName("Security: Prevents cross-candidate IDOR on getExperienceForVersion")
    void preventsCrossCandidateIdorOnGetVersionExperience() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.getExperienceForVersion(unauthorizedPrincipal, 500L, 1));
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
                    service.extractExperience(candidatePrincipal, 600L));

            verify(extractionEngine, never()).extractExperience(any(), any(), any(), any(), any());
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
                service.extractExperience(candidatePrincipal, 700L));
    }

    @Test
    @DisplayName("Service: Rejects non-existent document ID with ResourceNotFoundException")
    void rejectsNonExistentDocument() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.extractExperience(candidatePrincipal, 999L));
    }

    @Test
    @DisplayName("Service: Successfully extracts, persists employment history, and syncs parsing result")
    void successfullyExtractsAndPersistsExperience() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        LayoutAdaptationResultDto layoutDto = LayoutAdaptationResultDto.builder()
                .documentId(500L)
                .adaptedText("Acme Technologies\nSenior Software Engineer\nJan 2021 - Present\n- Led microservices transition.")
                .build();
        when(formatCompatibilityService.getLayoutForDocument(candidatePrincipal, 500L)).thenReturn(layoutDto);

        SectionRecognitionResultDto sectionDto = SectionRecognitionResultDto.builder()
                .documentId(500L)
                .sections(List.of(
                        RecognizedSectionDto.builder()
                                .orderIndex(0)
                                .sectionType(SectionType.EXPERIENCE)
                                .originalHeading("Work Experience")
                                .normalizedHeading("work experience")
                                .content("Acme Technologies\nSenior Software Engineer\nJan 2021 - Present\n- Led microservices transition.")
                                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                                .startLine(1)
                                .endLine(4)
                                .lineCount(4)
                                .build()
                ))
                .build();
        when(sectionRecognitionService.getSectionsForDocument(candidatePrincipal, 500L)).thenReturn(sectionDto);

        ExtractedExperienceRecord record = ExtractedExperienceRecord.builder()
                .companyName("Acme Technologies")
                .jobTitle("Senior Software Engineer")
                .startDate("2021-01")
                .endDate(null)
                .isCurrent(true)
                .rawDateRange("Jan 2021 - Present")
                .location("San Francisco, CA")
                .locationType(LocationType.ON_SITE)
                .employmentType(EmploymentType.FULL_TIME)
                .responsibilities(List.of("Led microservices transition."))
                .achievements(List.of("Reduced latency by 45%"))
                .completeness(RecordCompleteness.COMPLETE)
                .build();

        ExtractedExperienceProfile mockProfile = ExtractedExperienceProfile.builder()
                .resumeVersionId(10L)
                .documentId(500L)
                .candidateId(100L)
                .records(List.of(record))
                .recordsCount(1)
                .completeRecordsCount(1)
                .status(ExperienceExtractionStatus.COMPLETED)
                .warnings(List.of())
                .durationMs(42L)
                .build();

        when(extractionEngine.extractExperience(eq(10L), eq(500L), eq(100L), any(), any()))
                .thenReturn(mockProfile);

        when(experienceExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());

        when(experienceExtractionRepository.save(any(ResumeExperienceExtractionEntity.class)))
                .thenAnswer(invocation -> {
                    ResumeExperienceExtractionEntity entity = invocation.getArgument(0);
                    entity.setId(1L);
                    return entity;
                });

        when(parsingResultRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());

        ExtractedExperienceProfileDto result = service.extractExperience(candidatePrincipal, 500L);

        assertNotNull(result);
        assertEquals(ExperienceExtractionStatus.COMPLETED, result.getStatus());
        assertEquals(1, result.getRecordsCount());
        assertEquals("Acme Technologies", result.getRecords().get(0).getCompanyName());
        assertEquals("Senior Software Engineer", result.getRecords().get(0).getJobTitle());
        assertTrue(result.getRecords().get(0).isCurrent());

        verify(experienceExtractionRepository, times(1)).save(any(ResumeExperienceExtractionEntity.class));
        verify(parsingResultRepository, times(1)).save(any(ResumeParsingResultEntity.class));
    }

    @Test
    @DisplayName("Service: Returns cached experience profile if already extracted without re-executing engine")
    void returnsExistingExperienceIfAlreadyExtracted() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        ResumeExperienceExtractionEntity existing = ResumeExperienceExtractionEntity.builder()
                .id(1L)
                .resumeVersion(resumeVersion)
                .candidate(candidateUser)
                .document(cleanDocument)
                .status(ExperienceExtractionStatus.COMPLETED)
                .recordsCount(2)
                .completeRecordsCount(2)
                .recordsJson("[]")
                .warnings(null)
                .extractedAt(LocalDateTime.now())
                .build();

        when(experienceExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.of(existing));

        ExtractedExperienceProfileDto result = service.getExperienceForDocument(candidatePrincipal, 500L);

        assertNotNull(result);
        assertEquals(ExperienceExtractionStatus.COMPLETED, result.getStatus());
        assertEquals(2, result.getRecordsCount());
        verify(extractionEngine, never()).extractExperience(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Service: Retrieves experience extraction for specific version number")
    void retrievesExperienceForSpecificVersion() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 1)).thenReturn(Optional.of(resumeVersion));

        ResumeExperienceExtractionEntity versionEntity = ResumeExperienceExtractionEntity.builder()
                .id(2L)
                .resumeVersion(resumeVersion)
                .candidate(candidateUser)
                .document(cleanDocument)
                .status(ExperienceExtractionStatus.COMPLETED)
                .recordsCount(1)
                .recordsJson("[]")
                .extractedAt(LocalDateTime.now())
                .build();

        when(experienceExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.of(versionEntity));

        ExtractedExperienceProfileDto result = service.getExperienceForVersion(candidatePrincipal, 500L, 1);

        assertNotNull(result);
        assertEquals(ExperienceExtractionStatus.COMPLETED, result.getStatus());
        assertEquals(1, result.getRecordsCount());
    }

    @Test
    @DisplayName("Service: Throws ResourceNotFoundException when requested version does not exist")
    void throwsResourceNotFoundWhenVersionDoesNotExist() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.getExperienceForVersion(candidatePrincipal, 500L, 99));
    }
}
