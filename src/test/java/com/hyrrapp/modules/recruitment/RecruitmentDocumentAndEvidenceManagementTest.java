package com.hyrrapp.modules.recruitment;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.recruitment.dto.ApplicationDocumentDto;
import com.hyrrapp.modules.recruitment.dto.RejectDocumentRequest;
import com.hyrrapp.modules.recruitment.dto.VerifyDocumentRequest;
import com.hyrrapp.modules.recruitment.entity.ApplicationDocument;
import com.hyrrapp.modules.recruitment.enums.DocumentVerificationStatus;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import com.hyrrapp.modules.recruitment.repository.ApplicationDocumentRepository;
import com.hyrrapp.modules.recruitment.service.FileContentValidator;
import com.hyrrapp.modules.recruitment.service.impl.RecruitmentDocumentServiceImpl;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 19 — Recruitment Document, Resume & Evidence Management Tests")
class RecruitmentDocumentAndEvidenceManagementTest {

    @Mock
    private ApplicationDocumentRepository documentRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ProfileDocumentStorageService storageService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;

    @Mock
    private SuperAdminAuditLogRepository auditLogRepository;

    private FileContentValidator fileValidator;
    private RecruitmentDocumentServiceImpl documentService;

    private User candidate;
    private User recruiter;
    private JobApplication application;

    @BeforeEach
    void setUp() {
        lenient().when(auditLogRepositoryProvider.getIfAvailable()).thenReturn(auditLogRepository);

        fileValidator = new FileContentValidator();
        documentService = new RecruitmentDocumentServiceImpl(
                documentRepository,
                jobApplicationRepository,
                userDocumentRepository,
                storageService,
                userRepository,
                companyAccessPolicyService,
                fileValidator,
                auditLogRepositoryProvider
        );

        candidate = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .name("Jane Candidate")
                .role(Role.USER)
                .build();

        recruiter = User.builder()
                .id(201L)
                .email("recruiter@company.com")
                .name("Bob Recruiter")
                .role(Role.RECRUITER)
                .build();

        application = JobApplication.builder()
                .id(501L)
                .jobId(301L)
                .companyId(10L)
                .userId(101L)
                .build();

        lenient().when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidate));
        lenient().when(userRepository.findByEmail("recruiter@company.com")).thenReturn(Optional.of(recruiter));
    }

    @Nested
    @DisplayName("1. Upload Validation & File Security Tests")
    class UploadValidationTests {

        @Test
        @DisplayName("Should successfully upload a valid PDF document with magic-byte verification")
        void shouldUploadValidPdf() {
            byte[] validPdfBytes = "%PDF-1.4 sample content".getBytes(StandardCharsets.ISO_8859_1);
            MockMultipartFile file = new MockMultipartFile(
                    "file", "degree_certificate.pdf", "application/pdf", validPdfBytes);

            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(storageService.storeDocument(eq(101L), anyString(), any())).thenReturn("users/101/2026/10/degree_certificate.pdf");
            when(documentRepository.save(any(ApplicationDocument.class))).thenAnswer(i -> {
                ApplicationDocument d = i.getArgument(0);
                d.setId(901L);
                return d;
            });

            ApplicationDocumentDto dto = documentService.uploadApplicationDocument(
                    501L, file, RecruitmentDocumentCategory.EDUCATION_EVIDENCE, "Bachelor of Science in CS", "candidate@example.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getId()).isEqualTo(901L);
            assertThat(dto.getDocumentCategory()).isEqualTo(RecruitmentDocumentCategory.EDUCATION_EVIDENCE);
            assertThat(dto.getVerificationStatus()).isEqualTo(DocumentVerificationStatus.UNVERIFIED);
            assertThat(dto.getFileChecksum()).isNotBlank();
            assertThat(dto.getOriginalFilename()).isEqualTo("degree_certificate.pdf");

            verify(storageService).storeDocument(eq(101L), anyString(), eq(validPdfBytes));
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Should reject oversized files (> 10MB)")
        void shouldRejectOversizedFile() {
            byte[] largeBytes = new byte[(int) (FileContentValidator.MAX_FILE_SIZE_BYTES + 1024)];
            MockMultipartFile file = new MockMultipartFile("file", "large.pdf", "application/pdf", largeBytes);

            assertThatThrownBy(() -> fileValidator.validateAndRead(file))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("exceeds maximum permitted limit");
        }

        @Test
        @DisplayName("Should reject empty files")
        void shouldRejectEmptyFile() {
            MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

            assertThatThrownBy(() -> fileValidator.validateAndRead(file))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("cannot be empty");
        }

        @Test
        @DisplayName("Should reject path traversal attempts in filename")
        void shouldRejectPathTraversal() {
            byte[] bytes = "%PDF-1.4 test".getBytes(StandardCharsets.ISO_8859_1);
            MockMultipartFile file = new MockMultipartFile(
                    "file", "../../etc/passwd.pdf", "application/pdf", bytes);

            assertThatThrownBy(() -> fileValidator.validateAndRead(file))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("dangerous path traversal");
        }

        @Test
        @DisplayName("Should reject unsupported extensions (e.g. .exe, .sh)")
        void shouldRejectUnsupportedExtension() {
            byte[] bytes = "echo malicious".getBytes(StandardCharsets.UTF_8);
            MockMultipartFile file = new MockMultipartFile("file", "script.sh", "text/x-sh", bytes);

            assertThatThrownBy(() -> fileValidator.validateAndRead(file))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("File extension not permitted");
        }

        @Test
        @DisplayName("Should reject file when magic bytes do not match expected format")
        void shouldRejectMismatchedMagicBytes() {
            byte[] fakePdfBytes = "Plain text pretending to be PDF".getBytes(StandardCharsets.UTF_8);
            MockMultipartFile file = new MockMultipartFile("file", "fake.pdf", "application/pdf", fakePdfBytes);

            assertThatThrownBy(() -> fileValidator.validateAndRead(file))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("missing standard %PDF signature");
        }

        @Test
        @DisplayName("Should reject active HTML and script tags inside documents")
        void shouldRejectScriptInjectionInFile() {
            byte[] xssBytes = "<script>alert('xss')</script>".getBytes(StandardCharsets.UTF_8);
            MockMultipartFile file = new MockMultipartFile("file", "exploit.pdf", "application/pdf", xssBytes);

            assertThatThrownBy(() -> fileValidator.validateAndRead(file))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Active HTML/Script content is strictly prohibited");
        }
    }

    @Nested
    @DisplayName("2. Authorization and Multi-Tenant Isolation Tests")
    class AuthorizationAndTenantTests {

        @Test
        @DisplayName("Authorized recruiter should successfully list documents for application")
        void shouldAllowRecruiterToRetrieveApplicationDocuments() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            ApplicationDocument doc = ApplicationDocument.builder()
                    .id(902L)
                    .applicationId(501L)
                    .companyId(10L)
                    .candidateId(101L)
                    .documentCategory(RecruitmentDocumentCategory.QUALIFICATION_CERTIFICATE)
                    .originalFilename("aws_cert.pdf")
                    .verificationStatus(DocumentVerificationStatus.UNVERIFIED)
                    .isActive(true)
                    .build();

            when(documentRepository.findByApplicationIdAndIsActiveTrue(501L)).thenReturn(List.of(doc));

            List<ApplicationDocumentDto> list = documentService.getApplicationDocuments(501L, 10L, "recruiter@company.com");

            assertThat(list).hasSize(1);
            assertThat(list.get(0).getId()).isEqualTo(902L);
            verify(companyAccessPolicyService).enforceRecruitmentAccess(10L, "recruiter@company.com", "VIEW_JOBS");
        }

        @Test
        @DisplayName("Cross-tenant document retrieval must be rejected with UnauthorizedException")
        void shouldBlockCrossTenantAccess() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));

            assertThatThrownBy(() -> documentService.getApplicationDocuments(501L, 999L, "recruiter@company.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }

        @Test
        @DisplayName("Candidate can download their own application document bytes")
        void shouldAllowCandidateToDownloadOwnDocument() {
            ApplicationDocument doc = ApplicationDocument.builder()
                    .id(903L)
                    .applicationId(501L)
                    .companyId(10L)
                    .candidateId(101L)
                    .storageReference("users/101/doc.pdf")
                    .isActive(true)
                    .build();

            when(documentRepository.findByIdAndCandidateId(903L, 101L)).thenReturn(Optional.of(doc));
            when(storageService.retrieveDocument("users/101/doc.pdf")).thenReturn(new byte[]{1, 2, 3});

            byte[] bytes = documentService.downloadCandidateDocument(903L, "candidate@example.com");

            assertThat(bytes).containsExactly(1, 2, 3);
        }

        @Test
        @DisplayName("Candidate attempting to download another candidate's document is rejected")
        void shouldBlockCandidateAccessingAnotherCandidateDoc() {
            when(documentRepository.findByIdAndCandidateId(904L, 101L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> documentService.downloadCandidateDocument(904L, "candidate@example.com"))
                    .isInstanceOf(ResourceNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("3. Resume Versioning & Application Snapshot Integrity Tests")
    class ResumeVersioningAndSnapshotTests {

        @Test
        @DisplayName("Attaching existing candidate document snapshot preserves reference")
        void shouldAttachExistingCandidateDocumentSnapshot() {
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            UserDocument userDoc = UserDocument.builder()
                    .id(777L)
                    .user(candidate)
                    .originalFilename("master_resume.pdf")
                    .storageReference("users/101/master_resume.pdf")
                    .mimeType("application/pdf")
                    .fileSize(2048L)
                    .fileChecksum("hash777")
                    .version(1)
                    .active(true)
                    .build();

            when(userDocumentRepository.findByIdAndUserIdAndActiveTrue(777L, 101L)).thenReturn(Optional.of(userDoc));
            when(documentRepository.save(any(ApplicationDocument.class))).thenAnswer(i -> {
                ApplicationDocument d = i.getArgument(0);
                d.setId(905L);
                return d;
            });

            ApplicationDocumentDto dto = documentService.attachExistingCandidateDocument(
                    501L, 777L, RecruitmentDocumentCategory.RESUME, "candidate@example.com");

            assertThat(dto).isNotNull();
            assertThat(dto.getUserDocumentId()).isEqualTo(777L);
            assertThat(dto.getDocumentCategory()).isEqualTo(RecruitmentDocumentCategory.RESUME);
            assertThat(application.getResumeDocumentId()).isEqualTo(777L);

            verify(jobApplicationRepository).save(application);
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Deactivating application document marks isActive=false without deleting underlying file")
        void shouldDeactivateDocumentSafely() {
            ApplicationDocument doc = ApplicationDocument.builder()
                    .id(906L)
                    .companyId(10L)
                    .storageReference("users/101/keep_alive.pdf")
                    .isActive(true)
                    .build();

            when(documentRepository.findByIdAndCompanyId(906L, 10L)).thenReturn(Optional.of(doc));

            documentService.deactivateDocument(906L, 10L, "recruiter@company.com");

            assertThat(doc.getIsActive()).isFalse();
            verify(documentRepository).save(doc);
            verify(storageService, never()).deleteDocument(anyString()); // Never delete underlying bytes!
        }
    }

    @Nested
    @DisplayName("4. Controlled Evidence Verification Workflow Tests")
    class EvidenceVerificationWorkflowTests {

        @Test
        @DisplayName("Newly uploaded qualification evidence must be UNVERIFIED")
        void newEvidenceMustBeUnverified() {
            byte[] bytes = "%PDF-1.4 cert".getBytes(StandardCharsets.ISO_8859_1);
            MockMultipartFile file = new MockMultipartFile("file", "cert.pdf", "application/pdf", bytes);

            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(storageService.storeDocument(anyLong(), anyString(), any())).thenReturn("ref");
            when(documentRepository.save(any(ApplicationDocument.class))).thenAnswer(i -> i.getArgument(0));

            ApplicationDocumentDto dto = documentService.uploadApplicationDocument(
                    501L, file, RecruitmentDocumentCategory.QUALIFICATION_CERTIFICATE, "Cert", "candidate@example.com");

            assertThat(dto.getVerificationStatus()).isEqualTo(DocumentVerificationStatus.UNVERIFIED);
            assertThat(dto.getVerifiedByUserId()).isNull();
            assertThat(dto.getVerifiedAt()).isNull();
        }

        @Test
        @DisplayName("Authorized recruiter can verify evidence document with reviewer attribution")
        void shouldVerifyEvidenceDocument() {
            ApplicationDocument doc = ApplicationDocument.builder()
                    .id(907L)
                    .companyId(10L)
                    .documentCategory(RecruitmentDocumentCategory.QUALIFICATION_CERTIFICATE)
                    .verificationStatus(DocumentVerificationStatus.UNVERIFIED)
                    .build();

            when(documentRepository.findByIdAndCompanyId(907L, 10L)).thenReturn(Optional.of(doc));
            when(documentRepository.save(any(ApplicationDocument.class))).thenAnswer(i -> i.getArgument(0));

            VerifyDocumentRequest request = VerifyDocumentRequest.builder()
                    .notes("Verified with university registrar")
                    .build();

            ApplicationDocumentDto updated = documentService.verifyDocument(
                    907L, 10L, request, "recruiter@company.com");

            assertThat(updated.getVerificationStatus()).isEqualTo(DocumentVerificationStatus.VERIFIED);
            assertThat(updated.getVerifiedByUserId()).isEqualTo(201L);
            assertThat(updated.getVerifiedAt()).isNotNull();
            assertThat(updated.getVerificationNotes()).isEqualTo("Verified with university registrar");

            verify(companyAccessPolicyService).enforceRecruitmentAccess(10L, "recruiter@company.com", "UPDATE_JOB");
            verify(auditLogRepository).save(any());
        }

        @Test
        @DisplayName("Authorized recruiter can reject evidence document with mandatory reason")
        void shouldRejectEvidenceDocument() {
            ApplicationDocument doc = ApplicationDocument.builder()
                    .id(908L)
                    .companyId(10L)
                    .documentCategory(RecruitmentDocumentCategory.EDUCATION_EVIDENCE)
                    .verificationStatus(DocumentVerificationStatus.UNVERIFIED)
                    .build();

            when(documentRepository.findByIdAndCompanyId(908L, 10L)).thenReturn(Optional.of(doc));
            when(documentRepository.save(any(ApplicationDocument.class))).thenAnswer(i -> i.getArgument(0));

            RejectDocumentRequest request = RejectDocumentRequest.builder()
                    .reason("Degree completion date does not match accredited records")
                    .build();

            ApplicationDocumentDto updated = documentService.rejectDocument(
                    908L, 10L, request, "recruiter@company.com");

            assertThat(updated.getVerificationStatus()).isEqualTo(DocumentVerificationStatus.REJECTED);
            assertThat(updated.getVerifiedByUserId()).isEqualTo(201L);
            assertThat(updated.getVerificationNotes()).contains("[REJECTED]: Degree completion date does not match");

            verify(auditLogRepository).save(any());
        }
    }

    @Nested
    @DisplayName("5. Document Download & Inactive Protection Tests")
    class DocumentDownloadTests {

        @Test
        @DisplayName("Should reject download if document is inactive")
        void shouldRejectDownloadingInactiveDocument() {
            ApplicationDocument doc = ApplicationDocument.builder()
                    .id(909L)
                    .companyId(10L)
                    .isActive(false)
                    .build();

            when(documentRepository.findByIdAndCompanyId(909L, 10L)).thenReturn(Optional.of(doc));

            assertThatThrownBy(() -> documentService.downloadDocument(909L, 10L, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("inactive or has been revoked");
        }
    }
}

