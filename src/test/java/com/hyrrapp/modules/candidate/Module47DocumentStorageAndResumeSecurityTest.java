package com.hyrrapp.modules.candidate;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.candidate.controller.CandidateResumeController;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.dto.CandidateResumeUpdateRequest;
import com.hyrrapp.modules.candidate.service.impl.CandidateResumeServiceImpl;
import com.hyrrapp.modules.company.scanner.DocumentMalwareScanner;
import com.hyrrapp.modules.company.scanner.ScanResult;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Verification Suite for Module 47:
 * Document Storage, Resume Management & Secure File Access.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 47: Document Storage, Resume Management & Secure File Access Verification")
public class Module47DocumentStorageAndResumeSecurityTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserDocumentRepository userDocumentRepository;
    @Mock
    private ProfileDocumentStorageService documentStorageService;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private TransactionalOutboxService outboxService;
    @Mock
    private CacheManager cacheManager;
    @Mock
    private DocumentMalwareScanner malwareScanner;

    private CandidateResumeServiceImpl resumeService;
    private CandidateResumeController resumeController;

    private User candidateUser;
    private User otherCandidateUser;
    private User recruiterUser;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal otherCandidatePrincipal;
    private UserPrincipal recruiterPrincipal;

    private static final byte[] VALID_PDF_BYTES = "%PDF-1.5 test document stream content".getBytes(StandardCharsets.UTF_8);
    private static final byte[] VALID_DOCX_BYTES = new byte[] {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x06, 0x00};

    @BeforeEach
    void setUp() {
        ObjectProvider<TransactionalOutboxService> outboxProvider = mock(ObjectProvider.class);
        when(outboxProvider.getIfAvailable()).thenReturn(outboxService);

        ObjectProvider<CacheManager> cacheProvider = mock(ObjectProvider.class);
        when(cacheProvider.getIfAvailable()).thenReturn(cacheManager);

        ObjectProvider<DocumentMalwareScanner> scannerProvider = mock(ObjectProvider.class);
        when(scannerProvider.getIfAvailable()).thenReturn(malwareScanner);
        when(malwareScanner.isAvailable()).thenReturn(true);
        when(malwareScanner.scan(any(), any(), any())).thenReturn(ScanResult.clean());

        resumeService = new CandidateResumeServiceImpl(
                userRepository,
                userDocumentRepository,
                documentStorageService,
                jobApplicationRepository,
                outboxProvider,
                cacheProvider,
                scannerProvider
        );
        org.springframework.test.util.ReflectionTestUtils.setField(resumeService, "applicationRecruiterAuthorization",
                mock(com.hyrrapp.modules.application.security.ApplicationRecruiterAuthorization.class));
        org.springframework.test.util.ReflectionTestUtils.setField(resumeService, "fairHiringService",
                mock(com.hyrrapp.modules.recruitment.fairhiring.service.FairHiringService.class,
                        invocation -> "isResumeDownloadAllowed".equals(invocation.getMethod().getName())
                                ? true : org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation)));

        resumeController = new CandidateResumeController(resumeService);

        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Yashwanth")
                .lastName("Reddy")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        otherCandidateUser = User.builder()
                .id(102L)
                .email("other@example.com")
                .firstName("John")
                .lastName("Doe")
                .role(Role.USER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        recruiterUser = User.builder()
                .id(201L)
                .email("recruiter@techcorp.com")
                .firstName("Sarah")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        candidatePrincipal = UserPrincipal.create(candidateUser);
        otherCandidatePrincipal = UserPrincipal.create(otherCandidateUser);
        recruiterPrincipal = UserPrincipal.create(recruiterUser);

        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherCandidateUser));
        when(userRepository.findByEmail("recruiter@techcorp.com")).thenReturn(Optional.of(recruiterUser));
    }

    @Nested
    @DisplayName("1. Upload Validation & Magic-Byte Inspection")
    class UploadValidationTests {

        @Test
        @DisplayName("Should accept genuine PDF resume with %PDF header")
        void shouldAcceptGenuinePdf() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "my_resume.pdf", "application/pdf", VALID_PDF_BYTES);

            when(userDocumentRepository.countByUserIdAndActiveTrueAndCategory(101L, "RESUME")).thenReturn(0L);
            when(documentStorageService.storeDocument(eq(101L), eq("my_resume.pdf"), any())).thenReturn("users/101/2026/10/uuid-my_resume.pdf");
            when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(invocation -> {
                UserDocument doc = invocation.getArgument(0);
                doc.setId(501L);
                return doc;
            });

            CandidateResumeDto result = resumeService.uploadResume(candidatePrincipal, file, "Standard Resume", true);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(501L);
            assertThat(result.getPrimary()).isTrue();
            assertThat(result.getScanStatus()).isEqualTo("CLEAN");
            assertThat(result.getPreviewUri()).isEqualTo("/api/v1/candidates/me/resumes/501/preview");
            assertThat(result.getDownloadUri()).isEqualTo("/api/v1/candidates/me/resumes/501/download");
        }

        @Test
        @DisplayName("Should accept genuine DOCX resume with PK ZIP header")
        void shouldAcceptGenuineDocx() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "my_resume.docx",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    VALID_DOCX_BYTES);

            when(userDocumentRepository.countByUserIdAndActiveTrueAndCategory(101L, "RESUME")).thenReturn(0L);
            when(documentStorageService.storeDocument(eq(101L), eq("my_resume.docx"), any())).thenReturn("users/101/2026/10/uuid-my_resume.docx");
            when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(invocation -> {
                UserDocument doc = invocation.getArgument(0);
                doc.setId(502L);
                return doc;
            });

            CandidateResumeDto result = resumeService.uploadResume(candidatePrincipal, file, "Word Resume", false);

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(502L);
            assertThat(result.getScanStatus()).isEqualTo("CLEAN");
        }

        @Test
        @DisplayName("Should reject spoofed PDF containing plain text or executable header")
        void shouldRejectSpoofedPdf() {
            byte[] fakePdfBytes = "This is not a real PDF file".getBytes(StandardCharsets.UTF_8);
            MockMultipartFile file = new MockMultipartFile("file", "fake.pdf", "application/pdf", fakePdfBytes);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("File content does not match genuine PDF magic-byte header (%PDF)");
        }

        @Test
        @DisplayName("Should reject spoofed DOCX without PK header")
        void shouldRejectSpoofedDocx() {
            byte[] fakeDocxBytes = new byte[] {0x00, 0x01, 0x02, 0x03};
            MockMultipartFile file = new MockMultipartFile("file", "fake.docx", "application/octet-stream", fakeDocxBytes);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("File content does not match genuine DOCX document format");
        }

        @Test
        @DisplayName("Should reject empty or zero-byte file")
        void shouldRejectEmptyFile() {
            MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Resume file cannot be empty");
        }

        @Test
        @DisplayName("Should reject file exceeding 10MB limit")
        void shouldRejectOversizedFile() {
            byte[] largeBytes = new byte[11 * 1024 * 1024];
            MockMultipartFile file = new MockMultipartFile("file", "huge.pdf", "application/pdf", largeBytes);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("exceeds maximum permitted limit of 10MB");
        }

        @Test
        @DisplayName("Should reject dangerous path traversal in filename")
        void shouldRejectPathTraversalFilename() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "../../etc/passwd.pdf", "application/pdf", VALID_PDF_BYTES);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid or unsafe filename");
        }

        @Test
        @DisplayName("Should reject null-byte injection in filename")
        void shouldRejectNullByteFilename() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume\0.pdf", "application/pdf", VALID_PDF_BYTES);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid or unsafe filename");
        }
    }

    @Nested
    @DisplayName("2. Inline Malware Scanning & Fail-Closed Protection")
    class MalwareScanningTests {

        @Test
        @DisplayName("Should reject file when scanner detects malware or active exploit")
        void shouldRejectInfectedFile() {
            when(malwareScanner.scan(any(), any(), any())).thenReturn(ScanResult.infected("Win.Test.EICAR_HVAL-1"));

            MockMultipartFile file = new MockMultipartFile(
                    "file", "eicar_resume.pdf", "application/pdf", VALID_PDF_BYTES);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Malware or malicious active payload detected in uploaded document: Win.Test.EICAR_HVAL-1");

            verify(documentStorageService, never()).storeDocument(any(), any(), any());
        }

        @Test
        @DisplayName("Should deny download and preview of quarantined document")
        void shouldDenyQuarantinedDocumentAccess() {
            UserDocument quarantinedDoc = UserDocument.builder()
                    .id(999L)
                    .user(candidateUser)
                    .originalFilename("suspicious.pdf")
                    .storageReference("users/101/2026/10/uuid-suspicious.pdf")
                    .scanStatus("QUARANTINED")
                    .active(true)
                    .build();

            when(userDocumentRepository.findById(999L)).thenReturn(Optional.of(quarantinedDoc));
            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(999L, 101L)).thenReturn(Optional.of(quarantinedDoc));

            assertThatThrownBy(() -> resumeService.downloadResume(candidatePrincipal, 999L))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("quarantined due to detected security risks");

            assertThatThrownBy(() -> resumeService.previewResume(candidatePrincipal, 999L))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("quarantined due to detected security risks");
        }
    }

    @Nested
    @DisplayName("3. Storage Quota Enforcement")
    class StorageQuotaTests {

        @Test
        @DisplayName("Should block upload when user reaches maximum active resume limit (10)")
        void shouldEnforceActiveResumeQuota() {
            when(userDocumentRepository.countByUserIdAndActiveTrueAndCategory(101L, "RESUME")).thenReturn(10L);

            MockMultipartFile file = new MockMultipartFile(
                    "file", "eleventh_resume.pdf", "application/pdf", VALID_PDF_BYTES);

            assertThatThrownBy(() -> resumeService.uploadResume(candidatePrincipal, file, null, false))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Maximum active resume quota (10) reached");

            verify(documentStorageService, never()).storeDocument(any(), any(), any());
        }
    }

    @Nested
    @DisplayName("4. Default Resume & Soft-Deactivation Lineage")
    class DefaultResumeAndLineageTests {

        @Test
        @DisplayName("Should automatically promote most recent resume when current default is soft-deactivated")
        void shouldPromoteNextResumeOnDefaultDeactivation() {
            UserDocument primaryDoc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .primary(true)
                    .active(true)
                    .category("RESUME")
                    .build();

            UserDocument olderDoc = UserDocument.builder()
                    .id(500L)
                    .user(candidateUser)
                    .primary(false)
                    .active(true)
                    .category("RESUME")
                    .build();

            when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(primaryDoc));
            when(userDocumentRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(101L)).thenReturn(List.of(olderDoc));

            resumeService.deactivateOrDeleteResume(candidatePrincipal, 501L);

            assertThat(primaryDoc.getActive()).isFalse();
            assertThat(primaryDoc.getPrimary()).isFalse();
            assertThat(olderDoc.getPrimary()).isTrue();
            verify(userDocumentRepository).save(primaryDoc);
            verify(userDocumentRepository).save(olderDoc);
        }

        @Test
        @DisplayName("Should upload new version and maintain lineage parent link")
        void shouldMaintainVersionLineage() {
            UserDocument parentDoc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .version(1)
                    .primary(true)
                    .active(true)
                    .originalFilename("resume_v1.pdf")
                    .build();

            MockMultipartFile file = new MockMultipartFile(
                    "file", "resume_v2.pdf", "application/pdf", VALID_PDF_BYTES);

            when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(parentDoc));
            when(documentStorageService.storeDocument(eq(101L), eq("resume_v2.pdf"), any())).thenReturn("users/101/2026/10/uuid-resume_v2.pdf");
            when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(invocation -> {
                UserDocument doc = invocation.getArgument(0);
                if (doc.getId() == null) doc.setId(502L);
                return doc;
            });

            CandidateResumeDto v2Dto = resumeService.uploadResumeVersion(candidatePrincipal, 501L, file, "Updated Version");

            assertThat(v2Dto).isNotNull();
            assertThat(v2Dto.getId()).isEqualTo(502L);
            assertThat(v2Dto.getVersion()).isEqualTo(2);
            assertThat(v2Dto.getParentDocumentId()).isEqualTo(501L);
            assertThat(v2Dto.getPrimary()).isTrue();
            assertThat(parentDoc.getPrimary()).isFalse();
        }
    }

    @Nested
    @DisplayName("5. Application Document Integrity & Recruiter Access")
    class ApplicationDocumentIntegrityTests {

        @Test
        @DisplayName("Should preserve recruiter access to submitted resume even after candidate deactivates it")
        void shouldPreserveSubmittedResumeAccess() {
            UserDocument submittedDoc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .active(false) // Soft-deactivated by candidate after application!
                    .originalFilename("submitted_resume.pdf")
                    .storageReference("users/101/2026/10/uuid-submitted.pdf")
                    .scanStatus("CLEAN")
                    .build();

            JobApplication application = JobApplication.builder()
                    .id(777L)
                    .user(candidateUser)
                    .resumeDocumentId(501L)
                    .build();

            when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(application));
            when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(submittedDoc));
            when(documentStorageService.retrieveDocument("users/101/2026/10/uuid-submitted.pdf")).thenReturn(VALID_PDF_BYTES);

            byte[] retrieved = resumeService.downloadApplicationResume(recruiterPrincipal, 777L, 501L);

            assertThat(retrieved).isEqualTo(VALID_PDF_BYTES);
        }

        @Test
        @DisplayName("Recruiter access fails closed when application authorization is unavailable")
        void shouldDenyWithoutApplicationAuthorization() {
            JobApplication application = JobApplication.builder()
                    .id(777L).user(candidateUser).resumeDocumentId(501L).build();
            when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(application));
            org.springframework.test.util.ReflectionTestUtils.setField(resumeService, "applicationRecruiterAuthorization", null);

            assertThatThrownBy(() -> resumeService.downloadApplicationResume(recruiterPrincipal, 777L, 501L))
                    .isInstanceOf(AccessDeniedException.class);
            verify(userDocumentRepository, never()).findById(501L);
        }

        @Test
        @DisplayName("Recruiter access fails closed when blind-screening policy is unavailable")
        void shouldDenyWithoutFairHiringPolicy() {
            JobApplication application = JobApplication.builder()
                    .id(777L).user(candidateUser).resumeDocumentId(501L).build();
            when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(application));
            org.springframework.test.util.ReflectionTestUtils.setField(resumeService, "fairHiringService", null);

            assertThatThrownBy(() -> resumeService.downloadApplicationResume(recruiterPrincipal, 777L, 501L))
                    .isInstanceOf(AccessDeniedException.class);
            verify(userDocumentRepository, never()).findById(501L);
        }

        @Test
        @DisplayName("Application resume cannot be substituted with another candidate's document")
        void shouldDenyDocumentOwnedByAnotherCandidate() {
            JobApplication application = JobApplication.builder()
                    .id(777L).user(candidateUser).resumeDocumentId(501L).build();
            UserDocument otherDocument = UserDocument.builder()
                    .id(501L).user(otherCandidateUser).category("RESUME")
                    .storageReference("users/102/resume.pdf").build();
            when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(application));
            when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(otherDocument));

            assertThatThrownBy(() -> resumeService.downloadApplicationResume(recruiterPrincipal, 777L, 501L))
                    .isInstanceOf(AccessDeniedException.class);
            verify(documentStorageService, never()).retrieveDocument(any());
        }

        @Test
        @DisplayName("Should reject recruiter access if requested resume ID does not match application snapshot")
        void shouldRejectMismatchedApplicationResume() {
            JobApplication application = JobApplication.builder()
                    .id(777L)
                    .user(candidateUser)
                    .resumeDocumentId(501L)
                    .build();

            when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(application));

            assertThatThrownBy(() -> resumeService.downloadApplicationResume(recruiterPrincipal, 777L, 999L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Requested resume ID is not bound to application ID");
        }

        @Test
        @DisplayName("Should reject candidate access to other candidates' application resumes")
        void shouldRejectUnauthorizedApplicationResumeAccess() {
            JobApplication application = JobApplication.builder()
                    .id(777L)
                    .user(candidateUser)
                    .resumeDocumentId(501L)
                    .build();

            when(jobApplicationRepository.findById(777L)).thenReturn(Optional.of(application));

            assertThatThrownBy(() -> resumeService.downloadApplicationResume(otherCandidatePrincipal, 777L, 501L))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("Only authorized recruiters, hiring managers, and assigned interviewers can access candidate application resumes");
        }
    }

    @Nested
    @DisplayName("6. Inline Preview Security & Controller Headers")
    class InlinePreviewSecurityHeadersTests {

        @Test
        @DisplayName("Should enforce nosniff, Content-Security-Policy, and private cache-control on preview")
        void shouldEnforceSecurityHeadersOnPreview() {
            UserDocument doc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .originalFilename("my_resume.pdf")
                    .storageReference("users/101/2026/10/uuid-my_resume.pdf")
                    .mimeType("application/pdf")
                    .scanStatus("CLEAN")
                    .active(true)
                    .build();

            when(userDocumentRepository.findById(501L)).thenReturn(Optional.of(doc));
            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(501L, 101L)).thenReturn(Optional.of(doc));
            when(documentStorageService.retrieveDocument(any())).thenReturn(VALID_PDF_BYTES);

            ResponseEntity<byte[]> response = resumeController.previewMyResume(candidatePrincipal, 501L);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("inline; filename=\"my_resume.pdf\"");
            assertThat(response.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
            assertThat(response.getHeaders().getFirst("Content-Security-Policy")).isEqualTo("default-src 'none'; frame-ancestors 'none'; sandbox");
            assertThat(response.getHeaders().getFirst("Cache-Control")).isEqualTo("private, no-cache, no-store, must-revalidate");
            assertThat(response.getHeaders().getFirst("X-Frame-Options")).isEqualTo("DENY");
            assertThat(response.getBody()).isEqualTo(VALID_PDF_BYTES);
        }
    }

    @Nested
    @DisplayName("7. Metadata Renaming & Temporary Tokenized Sharing")
    class RenamingAndSharingTests {

        @Test
        @DisplayName("Should rename display name and description safely")
        void shouldUpdateResumeMetadata() {
            UserDocument doc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .originalFilename("old_name.pdf")
                    .description("Old description")
                    .active(true)
                    .build();

            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(501L, 101L)).thenReturn(Optional.of(doc));
            when(userDocumentRepository.save(any(UserDocument.class))).thenAnswer(invocation -> invocation.getArgument(0));

            CandidateResumeUpdateRequest request = CandidateResumeUpdateRequest.builder()
                    .originalFilename("Staff_Engineer_Resume.pdf")
                    .description("Tailored for Platform roles")
                    .build();

            CandidateResumeDto updated = resumeService.updateResumeMetadata(
                    candidatePrincipal, 501L, request.getOriginalFilename(), request.getDescription());

            assertThat(updated.getOriginalFilename()).isEqualTo("Staff_Engineer_Resume.pdf");
            assertThat(updated.getDescription()).isEqualTo("Tailored for Platform roles");
        }

        @Test
        @DisplayName("Should reject unsafe path traversal characters in rename request")
        void shouldRejectUnsafeNameInRename() {
            UserDocument doc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .active(true)
                    .build();

            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(501L, 101L)).thenReturn(Optional.of(doc));

            assertThatThrownBy(() -> resumeService.updateResumeMetadata(candidatePrincipal, 501L, "../../../etc/shadow", null))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid or unsafe filename characters");
        }

        @Test
        @DisplayName("Should generate revocable temporary token and allow download before expiration")
        void shouldGenerateAndRetrieveSharedResume() {
            UserDocument doc = UserDocument.builder()
                    .id(501L)
                    .user(candidateUser)
                    .storageReference("users/101/2026/10/uuid-my_resume.pdf")
                    .scanStatus("CLEAN")
                    .active(true)
                    .build();

            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(501L, 101L)).thenReturn(Optional.of(doc));
            when(documentStorageService.retrieveDocument(any())).thenReturn(VALID_PDF_BYTES);

            String token = resumeService.generateShareToken(candidatePrincipal, 501L, 30);
            assertThat(token).isNotBlank();

            byte[] content = resumeService.getSharedResumeContent(token);
            assertThat(content).isEqualTo(VALID_PDF_BYTES);

            // Revoke token
            resumeService.revokeShareToken(candidatePrincipal, 501L, token);

            assertThatThrownBy(() -> resumeService.getSharedResumeContent(token))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Share link not found or has been revoked");
        }
    }
}
