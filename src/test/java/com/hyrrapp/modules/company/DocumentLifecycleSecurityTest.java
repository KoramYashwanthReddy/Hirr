package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.VerificationDocumentResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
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

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class DocumentLifecycleSecurityTest {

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
    private VerificationAuditEventRepository auditEventRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerA;
    private User adminA;
    private User memberA;
    private User ownerB;
    private User complianceReviewer;
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder().firstName("OwnerA").lastName("User").name("Owner A")
                .email("owner-a-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder().firstName("AdminA").lastName("User").name("Admin A")
                .email("admin-a-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        memberA = userRepository.save(User.builder().firstName("MemberA").lastName("User").name("Member A")
                .email("member-a-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.RECRUITER).active(true).build());

        ownerB = userRepository.save(User.builder().firstName("OwnerB").lastName("User").name("Owner B")
                .email("owner-b-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder().firstName("Reviewer").lastName("Staff").name("Compliance Officer")
                .email("reviewer-" + UUID.randomUUID() + "@hyrr.internal").password("hash").role(Role.ADMIN).active(true).build());

        companyA = companyRepository.save(Company.builder().name("Apex Tech Corp").legalRegisteredName("Apex Tech Corporation")
                .domain("apextech.io").status("UNDER_VERIFICATION").build());

        companyB = companyRepository.save(Company.builder().name("Beta Global").legalRegisteredName("Beta Global Ltd")
                .domain("betaglobal.com").status("UNDER_VERIFICATION").build());

        companyMemberRepository.save(CompanyMember.builder().company(companyA).user(ownerA)
                .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder().company(companyA).user(adminA)
                .role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder().company(companyA).user(memberA)
                .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder().company(companyB).user(ownerB)
                .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-VER-" + UUID.randomUUID().toString().substring(0, 8))
                .company(companyA).ownerUser(ownerA).status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_INFORMATION).build());

        workflowEngine.initializeDefaultStages(caseA);
    }

    // =========================================================================
    // SECTION A: UPLOAD SECURITY & AUTHORIZATION
    // =========================================================================

    @Test
    @DisplayName("A1. Authorized upload: Company Owner and Company Admin can upload evidence")
    public void testA1_authorizedUpload() {
        VerificationDocumentResponse ownerDoc = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("incorp_owner.pdf"), ownerA.getEmail());
        assertNotNull(ownerDoc);
        assertEquals("incorp_owner.pdf", ownerDoc.getOriginalFileName());
        assertEquals("VALID", ownerDoc.getValidationStatus());
        assertNotNull(ownerDoc.getPreviewUrl());
        assertNotNull(ownerDoc.getDownloadUrl());

        VerificationDocumentResponse adminDoc = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.BUSINESS_LICENSE, validPdf("license_admin.pdf"), adminA.getEmail());
        assertNotNull(adminDoc);
        assertEquals("license_admin.pdf", adminDoc.getOriginalFileName());
    }

    @Test
    @DisplayName("A2. Unauthorized upload: Ordinary members and non-members cannot upload evidence")
    public void testA2_unauthorizedUpload() {
        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("member_fail.pdf"), memberA.getEmail()));

        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("cross_fail.pdf"), ownerB.getEmail()));
    }

    @Test
    @DisplayName("A3. Inactive account or suspended company cannot upload")
    public void testA3_inactiveOrSuspendedCannotUpload() {
        ownerA.setActive(false);
        userRepository.save(ownerA);
        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("inactive.pdf"), ownerA.getEmail()));

        ownerA.setActive(true);
        userRepository.save(ownerA);

        companyA.setStatus("SUSPENDED");
        companyRepository.save(companyA);
        assertThrows(UnauthorizedException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION,
                        validPdf("suspended.pdf"), ownerA.getEmail()));
    }

    @Test
    @DisplayName("A4. File signature validation rejects forged PDF, PNG, and JPEG documents")
    public void testA4_fileSignatureValidation() {
        MockMultipartFile forgedPdf = new MockMultipartFile("file", "fake.pdf", "application/pdf", "NOT_A_PDF_STREAM".getBytes());
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, forgedPdf, ownerA.getEmail()));

        MockMultipartFile forgedPng = new MockMultipartFile("file", "fake.png", "image/png", "NOT_PNG_BYTES".getBytes());
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BUSINESS_LICENSE, forgedPng, ownerA.getEmail()));

        MockMultipartFile forgedJpg = new MockMultipartFile("file", "fake.jpg", "image/jpeg", "NOT_JPEG".getBytes());
        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BUSINESS_LICENSE, forgedJpg, ownerA.getEmail()));
    }

    @Test
    @DisplayName("A5. Valid PNG and JPEG uploads succeed with clean validation status")
    public void testA5_validImageUploads() {
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0x00, 0x00, 0x00, 0x0d};
        MockMultipartFile validPng = new MockMultipartFile("file", "license.png", "image/png", pngHeader);
        VerificationDocumentResponse pngDoc = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.BUSINESS_LICENSE, validPng, ownerA.getEmail());
        assertNotNull(pngDoc);
        assertEquals("license.png", pngDoc.getOriginalFileName());
        assertEquals("VALID", pngDoc.getValidationStatus());

        byte[] jpegHeader = new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe0, 0x00, 0x10, 0x4a, 0x46};
        MockMultipartFile validJpg = new MockMultipartFile("file", "tax_reg.jpg", "image/jpeg", jpegHeader);
        VerificationDocumentResponse jpgDoc = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.TAX_REGISTRATION, validJpg, ownerA.getEmail());
        assertNotNull(jpgDoc);
        assertEquals("tax_reg.jpg", jpgDoc.getOriginalFileName());
        assertEquals("VALID", jpgDoc.getValidationStatus());
    }

    // =========================================================================
    // SECTION B: MALWARE SCANNING & FAIL-CLOSED ENFORCEMENT
    // =========================================================================

    @Test
    @DisplayName("B1. EICAR malware test string is detected and immediately rejected")
    public void testB1_eicarMalwareDetection() {
        byte[] eicarBytes = ("%PDF-1.7\nEICAR-STANDARD-ANTIVIRUS-TEST-FILE\n%%EOF").getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile infectedFile = new MockMultipartFile("file", "eicar_test.pdf", "application/pdf", eicarBytes);

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, infectedFile, ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("Malicious content detected"));

        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "MALICIOUS_CONTENT_DETECTED".equals(a.getAction())));
    }

    @Test
    @DisplayName("B2. Embedded Windows PE executable masquerading as PDF is rejected")
    public void testB2_windowsPEMasqueradeDetection() {
        byte[] peMasquerade = new byte[]{'M', 'Z', 0x00, 0x00, 0x50, 0x45};
        MockMultipartFile fakePdf = new MockMultipartFile("file", "trojan.pdf", "application/pdf", peMasquerade);

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, fakePdf, ownerA.getEmail()));
    }

    @Test
    @DisplayName("B3. Embedded Linux ELF binary injection is rejected")
    public void testB3_elfBinaryInjectionDetection() {
        byte[] elfBytes = new byte[]{0x7F, 'E', 'L', 'F', 0x02, 0x01};
        MockMultipartFile fakePdf = new MockMultipartFile("file", "exploit.pdf", "application/pdf", elfBytes);

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, fakePdf, ownerA.getEmail()));
    }

    @Test
    @DisplayName("B4. Malicious script shell injection embedded in PDF is rejected")
    public void testB4_scriptInjectionDetection() {
        byte[] scriptInjection = ("%PDF-1.7\n<script>eval(wscript.shell)</script>\n%%EOF").getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile fakePdf = new MockMultipartFile("file", "script_injection.pdf", "application/pdf", scriptInjection);

        assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, fakePdf, ownerA.getEmail()));
    }

    @Test
    @DisplayName("B5. Scanner timeout triggers fail-closed security rejection and audit")
    public void testB5_scannerTimeoutFailClosed() {
        MockMultipartFile timeoutFile = validPdf("scanner_timeout_sample.pdf");
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, timeoutFile, ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("timed out"));

        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_SCAN_FAILED".equals(a.getAction())));
    }

    @Test
    @DisplayName("B6. Scanner unavailable triggers fail-closed rejection and audit")
    public void testB6_scannerUnavailableFailClosed() {
        MockMultipartFile unavailableFile = validPdf("scanner_unavailable_sample.pdf");
        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, unavailableFile, ownerA.getEmail()));
        assertTrue(ex.getMessage().contains("unavailable"));
    }

    @Test
    @DisplayName("B7. Pending-scan policy: document awaiting scan cannot be downloaded or previewed")
    public void testB7_pendingScanAccessPolicy() {
        MockMultipartFile pendingFile = validPdf("scanner_pending_sample.pdf");
        VerificationDocumentResponse pendingDoc = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, pendingFile, ownerA.getEmail());
        assertEquals("SCAN_PENDING", pendingDoc.getValidationStatus());

        assertThrows(BadRequestException.class, () ->
                documentService.getDocumentForDownload(pendingDoc.getId(), ownerA.getEmail()));

        assertThrows(BadRequestException.class, () ->
                documentService.getDocumentForPreview(pendingDoc.getId(), ownerA.getEmail()));
    }

    // =========================================================================
    // SECTION C: PREVIEW, DOWNLOAD & SECURITY HEADERS
    // =========================================================================

    @Test
    @DisplayName("C1. Authorized preview and download by owner with audit events")
    public void testC1_authorizedPreviewAndDownload() {
        VerificationDocumentResponse uploaded = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("corp_evidence.pdf"), ownerA.getEmail());

        VerificationDocument previewDoc = documentService.getDocumentForPreview(uploaded.getId(), ownerA.getEmail());
        assertNotNull(previewDoc);
        assertEquals("application/pdf", previewDoc.getMimeType());

        VerificationDocument downloadDoc = documentService.getDocumentForDownload(uploaded.getId(), ownerA.getEmail());
        assertNotNull(downloadDoc);
        assertEquals("corp_evidence.pdf", downloadDoc.getOriginalFileName());

        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_PREVIEWED".equals(a.getAction())));
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_DOWNLOADED".equals(a.getAction())));
    }

    @Test
    @DisplayName("C2. Tenant isolation: cross-company preview and download attempts rejected")
    public void testC2_crossCompanyRejection() {
        VerificationDocumentResponse uploaded = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("company_a_secret.pdf"), ownerA.getEmail());

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForPreview(uploaded.getId(), ownerB.getEmail()));

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(uploaded.getId(), ownerB.getEmail()));
    }

    @Test
    @DisplayName("C3. Archived document access policy: applicants rejected, compliance reviewer allowed")
    public void testC3_archivedDocumentAccessPolicy() {
        VerificationDocumentResponse uploaded = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("archived_doc.pdf"), ownerA.getEmail());

        documentService.deleteDocument(uploaded.getId(), ownerA.getEmail());

        // Applicant attempt to preview/download archived evidence
        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForPreview(uploaded.getId(), ownerA.getEmail()));

        assertThrows(UnauthorizedException.class, () ->
                documentService.getDocumentForDownload(uploaded.getId(), ownerA.getEmail()));

        // Compliance reviewer can inspect archived historical evidence
        VerificationDocument reviewerDoc = documentService.getDocumentForPreview(uploaded.getId(), complianceReviewer.getEmail());
        assertNotNull(reviewerDoc);
        assertTrue(reviewerDoc.isArchived());
    }

    @Test
    @DisplayName("C4. Content-Disposition filename sanitization prevents header injection")
    public void testC4_headerInjectionSanitization() {
        String maliciousHeader = "evidence\r\nSet-Cookie: evil=true; filename=\"injected.txt\"";
        String sanitized = VerificationDocumentService.sanitizeFilenameForHeader(maliciousHeader);

        assertFalse(sanitized.contains("\r"));
        assertFalse(sanitized.contains("\n"));
        assertFalse(sanitized.contains("\""));
        assertFalse(sanitized.contains(";"));
        assertTrue(sanitized.matches("^[a-zA-Z0-9._-]+$"));
    }

    // =========================================================================
    // SECTION D: VERSIONING, REPLACEMENT & ARCHIVAL
    // =========================================================================

    @Test
    @DisplayName("D1. Document replacement creates version 2 and soft-archives previous version")
    public void testD1_documentReplacementVersioning() {
        VerificationDocumentResponse v1 = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("corp_v1.pdf"), ownerA.getEmail());
        assertEquals(1, v1.getVersionNumber());

        VerificationDocumentResponse v2 = documentService.replaceDocument(v1.getId(), validPdf("corp_v2.pdf"), ownerA.getEmail());
        assertEquals(2, v2.getVersionNumber());
        assertEquals(v1.getId(), v2.getParentDocumentId());

        VerificationDocument v1Persisted = documentRepository.findById(v1.getId()).orElseThrow();
        assertTrue(v1Persisted.isArchived());
        assertNotNull(v1Persisted.getDeletedAt());

        List<VerificationDocumentResponse> versions = documentService.getDocumentVersions(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, ownerA.getEmail());
        assertEquals(2, versions.size());
        assertEquals(2, versions.get(0).getVersionNumber());
        assertEquals(1, versions.get(1).getVersionNumber());
    }

    @Test
    @DisplayName("D2. Document restoration unarchives document safely and records audit")
    public void testD2_documentRestoration() {
        VerificationDocumentResponse uploaded = documentService.uploadDocument(caseA.getId(),
                VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf("corp_restore.pdf"), ownerA.getEmail());

        documentService.deleteDocument(uploaded.getId(), ownerA.getEmail());
        assertTrue(documentRepository.findById(uploaded.getId()).orElseThrow().isArchived());

        VerificationDocumentResponse restored = documentService.restoreDocument(uploaded.getId(), ownerA.getEmail());
        assertFalse(restored.isArchived());
        assertFalse(documentRepository.findById(uploaded.getId()).orElseThrow().isArchived());

        List<VerificationAuditEvent> audits = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        assertTrue(audits.stream().anyMatch(a -> "DOCUMENT_RESTORED".equals(a.getAction())));
    }

    private MockMultipartFile validPdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", pdfBytes());
    }

    private byte[] pdfBytes() {
        return "%PDF-1.7\nValid enterprise verification test document stream.\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    }
}
