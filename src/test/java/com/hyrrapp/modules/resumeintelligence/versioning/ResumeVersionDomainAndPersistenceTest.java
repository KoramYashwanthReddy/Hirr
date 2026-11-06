package com.hyrrapp.modules.resumeintelligence.versioning;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionDiagnostics;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeParsingResultDto;
import com.hyrrapp.modules.resumeintelligence.versioning.dto.ResumeVersionDto;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersionAuditEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.AuditAction;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProcessingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ProvenanceType;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionAuditRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.resumeintelligence.versioning.service.impl.ResumeVersionServiceImpl;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResumeVersion Domain and Persistence Unit Tests — Module 04")
class ResumeVersionDomainAndPersistenceTest {

    @Mock
    private ResumeVersionRepository versionRepository;

    @Mock
    private ResumeExtractionResultRepository extractionResultRepository;

    @Mock
    private ResumeParsingResultRepository parsingResultRepository;

    @Mock
    private ResumeVersionAuditRepository auditRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.candidate.service.CandidateResumeService> candidateResumeServiceProvider;

    @Mock
    private ObjectProvider<com.hyrrapp.modules.automation.service.TransactionalOutboxService> outboxServiceProvider;

    private ResumeVersionServiceImpl versionService;

    private User testCandidate;
    private UserDocument rootDoc;

    @BeforeEach
    void setUp() {
        versionService = new ResumeVersionServiceImpl(
                versionRepository,
                extractionResultRepository,
                parsingResultRepository,
                auditRepository,
                userDocumentRepository,
                userRepository,
                candidateResumeServiceProvider,
                outboxServiceProvider
        );

        testCandidate = User.builder()
                .id(100L)
                .email("candidate@example.com")
                .build();

        rootDoc = UserDocument.builder()
                .id(501L)
                .user(testCandidate)
                .originalFilename("alex_resume_v1.pdf")
                .fileSize(102400L)
                .fileChecksum("sha256-hash-v1")
                .mimeType("application/pdf")
                .storageReference("storage/candidates/100/resumes/501.pdf")
                .version(1)
                .active(true)
                .build();
    }

    @Test
    @DisplayName("Should create initial resume version with version number 1 and current active flag")
    void testCreateInitialVersion() {
        when(versionRepository.save(any(ResumeVersion.class))).thenAnswer(inv -> {
            ResumeVersion rv = inv.getArgument(0);
            rv.setId(1L);
            return rv;
        });
        when(userRepository.findById(100L)).thenReturn(Optional.of(testCandidate));

        ResumeVersion created = versionService.createInitialVersion(testCandidate, rootDoc, "sha256-hash-v1", "Initial upload");

        assertNotNull(created);
        assertEquals(1, created.getVersionNumber());
        assertEquals(501L, created.getRootDocumentId());
        assertTrue(created.getCurrent());
        assertEquals("sha256-hash-v1", created.getFileChecksum());
        assertEquals(ProcessingStatus.PENDING, created.getProcessingStatus());
        assertEquals(ProvenanceType.INITIAL_UPLOAD, created.getProvenanceType());

        verify(versionRepository).unsetCurrentForRootDocument(501L);
        verify(versionRepository).save(any(ResumeVersion.class));
        verify(auditRepository).save(any(ResumeVersionAuditEntity.class));
    }

    @Test
    @DisplayName("Should create next immutable replacement version and unset current flag on parent version")
    void testCreateNextReplacementVersion() {
        UserDocument replacementDoc = UserDocument.builder()
                .id(502L)
                .user(testCandidate)
                .originalFilename("alex_resume_v2.pdf")
                .fileSize(108000L)
                .fileChecksum("sha256-hash-v2")
                .mimeType("application/pdf")
                .storageReference("storage/candidates/100/resumes/502.pdf")
                .parentDocumentId(501L)
                .version(2)
                .active(true)
                .build();

        ResumeVersion existingV1 = ResumeVersion.builder()
                .id(1L)
                .candidate(testCandidate)
                .document(rootDoc)
                .rootDocumentId(501L)
                .versionNumber(1)
                .current(true)
                .fileChecksum("sha256-hash-v1")
                .build();

        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(rootDoc));
        when(versionRepository.findByDocumentId(501L)).thenReturn(Optional.of(existingV1));
        when(versionRepository.findMaxVersionNumberByRootDocumentId(501L)).thenReturn(1);
        when(versionRepository.save(any(ResumeVersion.class))).thenAnswer(inv -> {
            ResumeVersion rv = inv.getArgument(0);
            rv.setId(2L);
            return rv;
        });
        when(userRepository.findById(100L)).thenReturn(Optional.of(testCandidate));

        ResumeVersion v2 = versionService.createNextVersion(testCandidate, 501L, replacementDoc,
                "sha256-hash-v2", "Added certifications", ProvenanceType.REPLACEMENT_UPLOAD);

        assertNotNull(v2);
        assertEquals(2, v2.getVersionNumber());
        assertEquals(501L, v2.getRootDocumentId());
        assertEquals(502L, v2.getDocument().getId());
        assertTrue(v2.getCurrent());
        assertEquals(ProvenanceType.REPLACEMENT_UPLOAD, v2.getProvenanceType());
        assertEquals(existingV1, v2.getParentVersion());

        verify(versionRepository).unsetCurrentForRootDocument(501L);
        verify(versionRepository).save(any(ResumeVersion.class));
        verify(auditRepository).save(argThat(audit ->
                audit.getAction() == AuditAction.REPLACEMENT_UPLOAD && audit.getResumeVersionId() == 2L));
    }

    @Test
    @DisplayName("Should associate extraction results with the specific resume version and update processing status")
    void testAssociateExtractionResult() {
        ResumeVersion version = ResumeVersion.builder()
                .id(10L)
                .candidate(testCandidate)
                .document(rootDoc)
                .rootDocumentId(501L)
                .versionNumber(1)
                .current(true)
                .processingStatus(ProcessingStatus.PENDING)
                .build();

        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(rootDoc));
        when(versionRepository.findByDocumentId(501L)).thenReturn(Optional.of(version));
        when(extractionResultRepository.findByResumeVersionId(10L)).thenReturn(Optional.empty());
        when(userRepository.findById(100L)).thenReturn(Optional.of(testCandidate));

        ExtractionDiagnostics diag = ExtractionDiagnostics.builder()
                .extractionEngine("Apache PDFBox 3.0.5")
                .pageCount(2)
                .lineCount(45)
                .wordCount(420)
                .normalizedCharacterCount(2600)
                .requiresOcr(false)
                .processingDurationMs(35)
                .warnings(List.of("Preserved position-based layout"))
                .build();

        ExtractionResult extractionResult = ExtractionResult.builder()
                .documentId(501L)
                .candidateId(100L)
                .detectedFormat("PDF")
                .status(ExtractionStatus.COMPLETED)
                .normalizedText("Alex Morgan\nSenior Engineer\n• Java & C#")
                .rawText("Alex Morgan\r\nSenior Engineer\r\n• Java & C#")
                .diagnostics(diag)
                .extractedAt(Instant.now())
                .build();

        versionService.associateExtractionResult(testCandidate, 501L, extractionResult);

        verify(extractionResultRepository).save(argThat(entity ->
                entity.getStatus().equals("COMPLETED")
                        && entity.getExtractionEngine().equals("Apache PDFBox 3.0.5")
                        && entity.getPageCount() == 2
                        && entity.getNormalizedText().contains("Java & C#")));

        assertEquals(ProcessingStatus.EXTRACTED, version.getProcessingStatus());
        verify(versionRepository).save(version);
        verify(auditRepository).save(argThat(audit -> audit.getAction() == AuditAction.EXTRACTION_ASSOCIATED));
    }

    @Test
    @DisplayName("Should associate structured parsing results with the specific resume version")
    void testAssociateParsingResult() {
        ResumeVersion version = ResumeVersion.builder()
                .id(20L)
                .candidate(testCandidate)
                .document(rootDoc)
                .rootDocumentId(501L)
                .versionNumber(2)
                .current(true)
                .processingStatus(ProcessingStatus.EXTRACTED)
                .build();

        when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(rootDoc));
        when(versionRepository.findByRootDocumentIdAndVersionNumber(501L, 2)).thenReturn(Optional.of(version));
        when(parsingResultRepository.findByResumeVersionId(20L)).thenReturn(Optional.empty());
        when(parsingResultRepository.save(any(ResumeParsingResultEntity.class))).thenAnswer(inv -> {
            ResumeParsingResultEntity e = inv.getArgument(0);
            e.setId(101L);
            return e;
        });
        when(userRepository.findById(100L)).thenReturn(Optional.of(testCandidate));

        String structuredJson = "{\"contact\":{\"name\":\"Alex Morgan\"},\"skills\":[\"Java\",\"PostgreSQL\"]}";
        List<String> sections = List.of("CONTACT", "EXPERIENCE", "SKILLS");

        ResumeParsingResultDto dto = versionService.associateParsingResult(
                testCandidate, 501L, 2, "1.0.0", "v1", ParsingStatus.PARSED,
                structuredJson, sections, new BigDecimal("0.95"), null
        );

        assertNotNull(dto);
        assertEquals("PARSED", dto.getStatus());
        assertEquals("1.0.0", dto.getParserVersion());
        assertEquals(structuredJson, dto.getStructuredPayload());
        assertEquals(3, dto.getSectionsDetected().size());

        assertEquals(ProcessingStatus.PARSED, version.getProcessingStatus());
        verify(versionRepository).save(version);
        verify(auditRepository).save(argThat(audit -> audit.getAction() == AuditAction.PARSING_ASSOCIATED));
    }

    @Test
    @DisplayName("Should record duplicate upload audit event without creating spurious version")
    void testRecordDuplicateUpload() {
        when(userRepository.findById(100L)).thenReturn(Optional.of(testCandidate));

        versionService.recordDuplicateUpload(testCandidate, 501L, "sha256-duplicate-checksum");

        verify(auditRepository).save(argThat(audit ->
                audit.getAction() == AuditAction.DUPLICATE_DETECTED
                        && audit.getDocumentId() == 501L
                        && audit.getDetails().contains("sha256-duplicate-checksum")));
    }
}

