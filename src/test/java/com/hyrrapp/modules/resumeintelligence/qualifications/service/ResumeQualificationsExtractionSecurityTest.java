package com.hyrrapp.modules.resumeintelligence.qualifications.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.qualifications.dto.ExtractedQualificationsProfileDto;
import com.hyrrapp.modules.resumeintelligence.qualifications.engine.ResumeQualificationsExtractionEngine;
import com.hyrrapp.modules.resumeintelligence.qualifications.entity.ResumeQualificationExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.DegreeType;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.LanguageProficiency;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.*;
import com.hyrrapp.modules.resumeintelligence.qualifications.repository.ResumeQualificationExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.impl.ResumeQualificationsExtractionServiceImpl;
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
@DisplayName("Module 09: Qualifications Extraction Security and Service Tests")
class ResumeQualificationsExtractionSecurityTest {

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeQualificationExtractionRepository qualificationExtractionRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeQualificationsExtractionEngine extractionEngine;

    @Mock
    private ResumeFormatCompatibilityService formatCompatibilityService;

    @Mock
    private ResumeSectionRecognitionService sectionRecognitionService;

    @Mock
    private ResumeVersionService resumeVersionService;

    private ResumeQualificationsExtractionServiceImpl service;

    private User candidateUser;
    private User unauthorizedUser;
    private UserPrincipal candidatePrincipal;
    private UserPrincipal unauthorizedPrincipal;
    private UserDocument cleanDocument;
    private ResumeVersion resumeVersion;

    @BeforeEach
    void setUp() {
        service = new ResumeQualificationsExtractionServiceImpl(
                userDocumentRepository,
                userRepository,
                versionRepository,
                qualificationExtractionRepository,
                parsingResultRepository,
                extractionEngine,
                formatCompatibilityService,
                sectionRecognitionService,
                resumeVersionService
        );

        candidateUser = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .name("Jane Candidate")
                .build();

        unauthorizedUser = User.builder()
                .id(200L)
                .email("attacker@example.com")
                .name("Eve Attacker")
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        unauthorizedPrincipal = UserPrincipal.create(unauthorizedUser);

        cleanDocument = UserDocument.builder()
                .id(500L)
                .user(candidateUser)
                .originalFilename("resume.pdf")
                .mimeType("application/pdf")
                .fileSize(10240L)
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
    @DisplayName("1. IDOR Prevention: unauthorized user cannot extract qualifications of another candidate")
    void testUnauthorizedExtractionRejected() {
        when(userRepository.findById(200L)).thenReturn(Optional.of(unauthorizedUser));
        when(userDocumentRepository.findById(cleanDocument.getId())).thenReturn(Optional.of(cleanDocument));

        assertThrows(AccessDeniedException.class, () ->
                service.extractQualifications(unauthorizedPrincipal, cleanDocument.getId())
        );

        verify(extractionEngine, never()).extractQualifications(any(), any(), any(), any(), any());
        verify(qualificationExtractionRepository, never()).save(any());
    }

    @Test
    @DisplayName("2. Unauthenticated Principal: access denied when user cannot be resolved")
    void testUnauthenticatedUserDenied() {
        assertThrows(AccessDeniedException.class, () ->
                service.extractQualifications(null, cleanDocument.getId())
        );
    }

    @Test
    @DisplayName("3. Non-existent document throws ResourceNotFoundException")
    void testNonExistentDocumentThrows() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.extractQualifications(candidatePrincipal, 999L)
        );
    }

    @Test
    @DisplayName("4. Happy path: extracts and persists qualifications for authorized document")
    void testHappyPathExtractionAndPersistence() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        LayoutAdaptationResultDto layoutDto = LayoutAdaptationResultDto.builder()
                .documentId(500L)
                .adaptedText("University of California, Berkeley\nBachelor of Science in CS\nGPA: 3.8\n\nAWS Solutions Architect Associate\n\nEvent Streaming Broker\nTech: Java, Kafka\n\nEnglish (Native)")
                .build();
        when(formatCompatibilityService.getLayoutForDocument(candidatePrincipal, 500L)).thenReturn(layoutDto);

        RecognizedSectionDto secDto = RecognizedSectionDto.builder()
                .sectionType(SectionType.EDUCATION)
                .content("University of California, Berkeley\nBachelor of Science in CS\nGPA: 3.8")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .build();
        SectionRecognitionResultDto secResultDto = SectionRecognitionResultDto.builder()
                .documentId(500L)
                .sections(List.of(secDto))
                .build();
        when(sectionRecognitionService.getSectionsForDocument(candidatePrincipal, 500L)).thenReturn(secResultDto);

        ExtractedQualificationsProfile mockProfile = ExtractedQualificationsProfile.builder()
                .status(QualificationsExtractionStatus.COMPLETED)
                .educationCount(1)
                .certificationsCount(1)
                .projectsCount(1)
                .languagesCount(1)
                .educationRecords(List.of(
                        ExtractedEducationRecord.builder()
                                .qualification("Bachelor of Science in Computer Science")
                                .degreeType(DegreeType.BACHELORS)
                                .institution("University of California, Berkeley")
                                .grade("3.8 / 4.0")
                                .build()
                ))
                .certifications(List.of(
                        ExtractedCertificationRecord.builder()
                                .name("AWS Solutions Architect Associate")
                                .issuingOrganization("Amazon Web Services")
                                .build()
                ))
                .projects(List.of(
                        ExtractedProjectRecord.builder()
                                .name("Event Streaming Broker")
                                .technologies(List.of("Java", "Kafka"))
                                .build()
                ))
                .languages(List.of(
                        ExtractedLanguageRecord.builder()
                                .language("English")
                                .proficiency(LanguageProficiency.NATIVE)
                                .isNative(true)
                                .build()
                ))
                .warnings(List.of())
                .durationMs(42L)
                .build();

        when(extractionEngine.extractQualifications(eq(resumeVersion.getId()), eq(cleanDocument.getId()), eq(candidateUser.getId()), any(), any()))
                .thenReturn(mockProfile);

        when(qualificationExtractionRepository.findByResumeVersionId(resumeVersion.getId()))
                .thenReturn(Optional.empty());

        ResumeQualificationExtractionEntity savedEntity = ResumeQualificationExtractionEntity.builder()
                .id(1L)
                .resumeVersion(resumeVersion)
                .document(cleanDocument)
                .candidate(candidateUser)
                .status(QualificationsExtractionStatus.COMPLETED)
                .educationCount(1)
                .certificationsCount(1)
                .projectsCount(1)
                .languagesCount(1)
                .educationJson("[{\"degree\":\"Bachelor of Science in Computer Science\"}]")
                .certificationsJson("[{\"name\":\"AWS Solutions Architect Associate\"}]")
                .projectsJson("[{\"name\":\"Event Streaming Broker\"}]")
                .languagesJson("[{\"language\":\"English\"}]")
                .durationMs(42L)
                .extractedAt(LocalDateTime.now())
                .build();

        when(qualificationExtractionRepository.save(any(ResumeQualificationExtractionEntity.class)))
                .thenReturn(savedEntity);

        ExtractedQualificationsProfileDto result = service.extractQualifications(candidatePrincipal, cleanDocument.getId());

        assertNotNull(result);
        assertEquals(QualificationsExtractionStatus.COMPLETED, result.getStatus());
        assertEquals(1, result.getEducationCount());
        assertEquals(1, result.getCertificationsCount());
        assertEquals(1, result.getProjectsCount());
        assertEquals(1, result.getLanguagesCount());

        verify(qualificationExtractionRepository, times(1)).save(any(ResumeQualificationExtractionEntity.class));
    }

    @Test
    @DisplayName("5. Cached Retrieval: getQualificationsForDocument returns existing entity without re-extraction")
    void testCachedRetrievalWithoutReextraction() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(resumeVersionService.getOrCreateVersionForDocument(candidateUser, cleanDocument)).thenReturn(resumeVersion);

        ResumeQualificationExtractionEntity cachedEntity = ResumeQualificationExtractionEntity.builder()
                .id(10L)
                .resumeVersion(resumeVersion)
                .document(cleanDocument)
                .candidate(candidateUser)
                .status(QualificationsExtractionStatus.COMPLETED)
                .educationCount(2)
                .certificationsCount(1)
                .projectsCount(3)
                .languagesCount(2)
                .build();

        when(qualificationExtractionRepository.findByResumeVersionId(10L)).thenReturn(Optional.of(cachedEntity));

        ExtractedQualificationsProfileDto result = service.getQualificationsForDocument(candidatePrincipal, 500L);

        assertNotNull(result);
        assertEquals(2, result.getEducationCount());
        assertEquals(1, result.getCertificationsCount());
        assertEquals(3, result.getProjectsCount());
        assertEquals(2, result.getLanguagesCount());

        verify(extractionEngine, never()).extractQualifications(any(), any(), any(), any(), any());
        verify(qualificationExtractionRepository, never()).save(any());
    }

    @Test
    @DisplayName("6. Version Scoped Retrieval: getQualificationsForVersion resolves correct historical version")
    void testVersionScopedRetrieval() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));

        ResumeVersion historicalVersion = ResumeVersion.builder()
                .id(25L)
                .candidate(candidateUser)
                .document(cleanDocument)
                .versionNumber(3)
                .build();

        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 3)).thenReturn(Optional.of(historicalVersion));

        ResumeQualificationExtractionEntity historicalEntity = ResumeQualificationExtractionEntity.builder()
                .id(77L)
                .resumeVersion(historicalVersion)
                .document(cleanDocument)
                .candidate(candidateUser)
                .status(QualificationsExtractionStatus.COMPLETED)
                .educationCount(1)
                .certificationsCount(2)
                .projectsCount(1)
                .languagesCount(1)
                .build();

        when(qualificationExtractionRepository.findByResumeVersionId(25L)).thenReturn(Optional.of(historicalEntity));

        ExtractedQualificationsProfileDto result = service.getQualificationsForVersion(candidatePrincipal, 500L, 3);

        assertNotNull(result);
        assertEquals(1, result.getEducationCount());
        assertEquals(2, result.getCertificationsCount());
    }

    @Test
    @DisplayName("7. Non-existent version throws ResourceNotFoundException")
    void testNonExistentVersionThrows() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(candidateUser));
        when(userDocumentRepository.findById(500L)).thenReturn(Optional.of(cleanDocument));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(500L, 99)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () ->
                service.getQualificationsForVersion(candidatePrincipal, 500L, 99)
        );
    }
}
