package com.hyrrapp.modules.candidate.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ServiceUnavailableException;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.config.ResumeIngestionProperties;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.dto.ResumeIngestionConfigDto;
import com.hyrrapp.modules.candidate.service.impl.CandidateResumeServiceImpl;
import com.hyrrapp.modules.company.scanner.DocumentMalwareScanner;
import com.hyrrapp.modules.company.scanner.ScanResult;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CandidateResumeIngestionSecurityTest — Module 02 Security Controls")
class CandidateResumeIngestionSecurityTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ProfileDocumentStorageService documentStorageService;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ObjectProvider<DocumentMalwareScanner> malwareScannerProvider;

    @Mock
    private DocumentMalwareScanner malwareScanner;

    private CandidateResumeServiceImpl resumeService;
    private User testUser;
    private UserPrincipal testPrincipal;
    private ResumeIngestionProperties properties;
    private ResumeDocumentValidator validator;

    @BeforeEach
    void setUp() {
        properties = new ResumeIngestionProperties();
        validator = new ResumeDocumentValidator(properties);

        resumeService = new CandidateResumeServiceImpl(
                userRepository,
                userDocumentRepository,
                documentStorageService,
                jobApplicationRepository,
                null,
                null,
                malwareScannerProvider
        );
        resumeService.setResumeDocumentValidator(validator);
        resumeService.setIngestionProperties(properties);

        testUser = new User();
        testUser.setId(100L);
        testUser.setEmail("candidate@example.com");

        testPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("candidate@example.com")
                .password("password")
                .enabled(true)
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        lenient().when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(testUser));
    }

    @Test
    @DisplayName("Should return accurate ingestion config DTO with supported formats and limits")
    void testGetIngestionConfig() {
        when(malwareScannerProvider.getIfAvailable()).thenReturn(malwareScanner);
        when(malwareScanner.isAvailable()).thenReturn(true);

        ResumeIngestionConfigDto config = resumeService.getIngestionConfig();

        assertNotNull(config);
        assertEquals(10 * 1024 * 1024L, config.getMaxFileSizeBytes());
        assertTrue(config.getAllowedExtensions().contains(".pdf"));
        assertTrue(config.getAllowedExtensions().contains(".docx"));
        assertTrue(config.getAllowedExtensions().contains(".txt"));
        assertTrue(config.isMalwareScanningEnabled());
        assertTrue(config.isFailClosedPolicy());
        assertTrue(config.isDuplicateDetectionEnabled());
    }

    @Test
    @DisplayName("Should detect duplicate upload by SHA-256 and reuse existing active record")
    void testDuplicateUploadDetection() {
        byte[] pdfBytes = "%PDF-1.7\nSample content".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "resume.pdf", "application/pdf", pdfBytes);

        UserDocument existingDoc = UserDocument.builder()
                .id(42L)
                .user(testUser)
                .originalFilename("resume_existing.pdf")
                .storageReference("storage/ref/42")
                .category("RESUME")
                .mimeType("application/pdf")
                .fileSize((long) pdfBytes.length)
                .fileChecksum("sample_checksum")
                .active(true)
                .primary(true)
                .version(1)
                .scanStatus("CLEAN")
                .build();

        when(userDocumentRepository.countByUserIdAndActiveTrueAndCategory(100L, "RESUME")).thenReturn(1L);
        when(userDocumentRepository.findByUserIdAndCategoryAndFileChecksumAndActiveTrue(eq(100L), eq("RESUME"), anyString()))
                .thenReturn(Optional.of(existingDoc));

        CandidateResumeDto response = resumeService.uploadResume(testPrincipal, file, "duplicate test", false);

        assertNotNull(response);
        assertEquals(42L, response.getId());
        assertEquals("resume_existing.pdf", response.getOriginalFilename());

        // Verify no storage write or save was invoked for duplicate
        verify(documentStorageService, never()).storeDocument(anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("Should enforce fail-closed policy and throw ServiceUnavailableException on scanner timeout")
    void testFailClosedOnScannerTimeout() {
        byte[] pdfBytes = "%PDF-1.7\nSample content".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "fresh_resume.pdf", "application/pdf", pdfBytes);

        when(userDocumentRepository.countByUserIdAndActiveTrueAndCategory(100L, "RESUME")).thenReturn(0L);
        when(userDocumentRepository.findByUserIdAndCategoryAndFileChecksumAndActiveTrue(anyLong(), anyString(), anyString()))
                .thenReturn(Optional.empty());

        when(malwareScannerProvider.getIfAvailable()).thenReturn(malwareScanner);
        when(malwareScanner.isAvailable()).thenReturn(true);
        when(malwareScanner.scan(any(), anyString(), anyString()))
                .thenReturn(ScanResult.timeout("Scanner gateway timed out after 5000ms"));

        ServiceUnavailableException ex = assertThrows(ServiceUnavailableException.class, () ->
                resumeService.uploadResume(testPrincipal, file, "test", false)
        );

        assertTrue(ex.getMessage().contains("timed out") || ex.getMessage().contains("failed"));
        verify(documentStorageService, never()).storeDocument(anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("Should reject upload when scanner detects infected payload")
    void testInfectedUploadRejected() {
        byte[] pdfBytes = "%PDF-1.7\nEICAR_STANDARD_ANTIVIRUS_TEST_FILE".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "infected.pdf", "application/pdf", pdfBytes);

        when(userDocumentRepository.countByUserIdAndActiveTrueAndCategory(100L, "RESUME")).thenReturn(0L);
        when(malwareScannerProvider.getIfAvailable()).thenReturn(malwareScanner);
        when(malwareScanner.isAvailable()).thenReturn(true);
        when(malwareScanner.scan(any(), anyString(), anyString()))
                .thenReturn(ScanResult.infected("Trojan.EICAR.Test"));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                resumeService.uploadResume(testPrincipal, file, "test", false)
        );

        assertTrue(ex.getMessage().contains("Malware or malicious active payload detected"));
        verify(documentStorageService, never()).storeDocument(anyLong(), anyString(), any());
    }

    @Test
    @DisplayName("Should block download of quarantined or scan-failed document")
    void testDownloadBlockedOnQuarantineOrFailure() {
        UserDocument infectedDoc = UserDocument.builder()
                .id(99L)
                .user(testUser)
                .originalFilename("bad.pdf")
                .scanStatus("SCAN_FAILED")
                .active(true)
                .build();

        when(userDocumentRepository.findById(99L)).thenReturn(Optional.of(infectedDoc));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                resumeService.downloadResume(testPrincipal, 99L)
        );

        assertTrue(ex.getMessage().contains("cannot be accessed"));
        verify(documentStorageService, never()).retrieveDocument(any());
    }

    @Test
    @DisplayName("Should block share link generation for quarantined or scan-failed document")
    void testShareBlockedOnQuarantineOrFailure() {
        UserDocument failedDoc = UserDocument.builder()
                .id(88L)
                .user(testUser)
                .originalFilename("unverified.pdf")
                .scanStatus("INFECTED")
                .active(true)
                .build();

        when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(88L, 100L)).thenReturn(Optional.of(failedDoc));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                resumeService.generateShareToken(testPrincipal, 88L, 60)
        );

        assertTrue(ex.getMessage().contains("cannot be shared"));
    }
}

