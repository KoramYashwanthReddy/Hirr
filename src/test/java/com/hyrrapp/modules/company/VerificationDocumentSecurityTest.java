package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.VerificationDocumentResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.company.repository.VerificationStageRepository;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationDocumentService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class VerificationDocumentSecurityTest {

    @Autowired
    private VerificationDocumentService documentService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private VerificationDocumentRepository documentRepository;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerA;
    private User ownerB;
    private CompanyVerificationCase caseA;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder().firstName("OwnerA").lastName("User").name("Owner A").email("ownera-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_OWNER).active(true).build());
        ownerB = userRepository.save(User.builder().firstName("OwnerB").lastName("User").name("Owner B").email("ownerb-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_OWNER).active(true).build());

        Company companyA = companyRepository.save(Company.builder().name("Company A").legalRegisteredName("Company A").domain("comp-a.com").status("UNDER_VERIFICATION").build());
        companyMemberRepository.save(CompanyMember.builder().company(companyA).user(ownerA)
                .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());
        caseA = caseRepository.save(CompanyVerificationCase.builder().caseNumber("HIRR-VER-A-" + UUID.randomUUID().toString().substring(0, 6)).company(companyA).ownerUser(ownerA).status(VerificationCaseStatus.SUBMITTED).currentStage(VerificationStageType.COMPANY_INFORMATION).build());
        workflowEngine.initializeDefaultStages(caseA);
    }

    @Test
    @DisplayName("Should successfully upload valid PDF document for owner")
    public void testUploadValidDocument() {
        MockMultipartFile validPdf = validPdf("certificate.pdf");

        VerificationDocumentResponse doc = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf, ownerA.getEmail());

        assertNotNull(doc);
        assertEquals("certificate.pdf", doc.getOriginalFileName());
        assertEquals(VerificationDocumentStatus.SUBMITTED, doc.getStatus());
    }

    @Test
    @DisplayName("Rejects content that only claims to be a PDF")
    public void testRejectsForgedPdfContent() {
        MockMultipartFile fakePdf = new MockMultipartFile("file", "certificate.pdf", "application/pdf", "not a PDF".getBytes(StandardCharsets.US_ASCII));
        assertThrows(BadRequestException.class, () -> documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, fakePdf, ownerA.getEmail()));
    }

    @Test
    @DisplayName("Rejects path traversal filenames and uploads over the 10 MB limit")
    public void testRejectsMaliciousFilenameAndOversizedFile() {
        MockMultipartFile traversal = new MockMultipartFile("file", "../certificate.pdf", "application/pdf", pdfBytes());
        assertThrows(BadRequestException.class, () -> documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, traversal, ownerA.getEmail()));

        byte[] oversized = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(pdfBytes(), 0, oversized, 0, pdfBytes().length);
        MockMultipartFile large = new MockMultipartFile("file", "large.pdf", "application/pdf", oversized);
        assertThrows(BadRequestException.class, () -> documentService.uploadDocument(
                caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, large, ownerA.getEmail()));
    }

    @Test
    @DisplayName("Archiving preserves the evidence row and is idempotent")
    public void testArchiveIsSoftAndIdempotent() {
        VerificationDocumentResponse uploaded = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("certificate.pdf"), ownerA.getEmail());

        documentService.deleteDocument(uploaded.getId(), ownerA.getEmail());
        documentService.deleteDocument(uploaded.getId(), ownerA.getEmail());

        VerificationDocument archived = documentRepository.findById(uploaded.getId()).orElseThrow();
        assertTrue(archived.isArchived());
        assertNotNull(archived.getDeletedAt());
        assertNotNull(archived.getFileData());
    }

    @Test
    @DisplayName("Rejects uploads when the company is suspended")
    public void testSuspendedCompanyCannotUpload() {
        caseA.getCompany().setStatus("SUSPENDED");
        companyRepository.save(caseA.getCompany());
        assertThrows(UnauthorizedException.class, () -> documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("certificate.pdf"), ownerA.getEmail()));
    }

    @Test
    @DisplayName("Stage-scoped replacement preserves correction history and rejects unsupported stage keys")
    public void testStageScopedReplacementPreservesReviewHistory() {
        VerificationStage registration = stageRepository.findByVerificationCaseIdAndStageKey(
                caseA.getId(), "BUSINESS_REGISTRATION").orElseThrow();
        registration.setApplicable(true);
        registration.setStatus(VerificationStageStatus.IN_PROGRESS);
        stageRepository.save(registration);

        VerificationDocumentResponse first = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("registration.pdf"),
                registration.getStageKey(), ownerA.getEmail());
        VerificationDocument oldVersion = documentRepository.findById(first.getId()).orElseThrow();
        oldVersion.setStatus(VerificationDocumentStatus.CHANGES_REQUESTED);
        oldVersion.setReviewNotes("Please provide a legible registration record.");
        documentRepository.save(oldVersion);
        registration.setStatus(VerificationStageStatus.CHANGES_REQUESTED);
        stageRepository.save(registration);
        caseA.setStatus(VerificationCaseStatus.CHANGES_REQUESTED);
        caseRepository.save(caseA);

        VerificationDocumentResponse second = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("registration-revised.pdf"),
                registration.getStageKey(), ownerA.getEmail());
        VerificationDocument preserved = documentRepository.findById(first.getId()).orElseThrow();

        assertEquals(2, second.getVersionNumber());
        assertEquals(first.getId(), second.getParentDocumentId());
        assertEquals(VerificationStageStatus.CHANGES_REQUESTED,
                stageRepository.findById(registration.getId()).orElseThrow().getStatus());
        assertEquals(VerificationCaseStatus.CHANGES_REQUESTED,
                caseRepository.findById(caseA.getId()).orElseThrow().getStatus());
        assertEquals(VerificationDocumentStatus.CHANGES_REQUESTED, preserved.getStatus());
        assertEquals("Please provide a legible registration record.", preserved.getReviewNotes());

        assertThrows(BadRequestException.class, () -> documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("custom.pdf"),
                "CUSTOM_LEGAL_STAGE", ownerA.getEmail()));
    }

    @Test
    @DisplayName("Should reject invalid file extensions like .exe script files")
    public void testRejectExecutableFiles() {
        MockMultipartFile exeFile = new MockMultipartFile("file", "malicious.exe", "application/pdf", "malicious".getBytes());

        assertThrows(BadRequestException.class, () -> {
            documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BUSINESS_LICENSE, exeFile, ownerA.getEmail());
        });
    }

    @Test
    @DisplayName("Enforce Multi-Tenant Isolation: Owner B cannot upload or view Owner A's company documents")
    public void testMultiTenantIdorIsolation() {
        MockMultipartFile validPdf = validPdf("secret.pdf");

        // Owner B attempting to upload document to Company A's case
        assertThrows(UnauthorizedException.class, () -> {
            documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf, ownerB.getEmail());
        });

        // Owner B attempting to view Company A's documents
        assertThrows(UnauthorizedException.class, () -> {
            documentService.getDocumentsForCase(caseA.getId(), ownerB.getEmail());
        });
    }

    private MockMultipartFile validPdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", pdfBytes());
    }

    private byte[] pdfBytes() {
        return "%PDF-1.7\nfixture content\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    }
}
