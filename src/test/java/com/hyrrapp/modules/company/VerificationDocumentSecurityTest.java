package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.VerificationDocumentResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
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
    private UserRepository userRepository;

    private User ownerA;
    private User ownerB;
    private CompanyVerificationCase caseA;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder().firstName("OwnerA").lastName("User").name("Owner A").email("ownera-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_OWNER).active(true).build());
        ownerB = userRepository.save(User.builder().firstName("OwnerB").lastName("User").name("Owner B").email("ownerb-" + UUID.randomUUID() + "@test.com").password("hash").role(Role.COMPANY_OWNER).active(true).build());

        Company companyA = companyRepository.save(Company.builder().name("Company A").legalRegisteredName("Company A").domain("comp-a.com").status("UNDER_VERIFICATION").build());
        caseA = caseRepository.save(CompanyVerificationCase.builder().caseNumber("HIRR-VER-A-" + UUID.randomUUID().toString().substring(0, 6)).company(companyA).ownerUser(ownerA).status(VerificationCaseStatus.SUBMITTED).currentStage(VerificationStageType.COMPANY_INFORMATION).build());
        workflowEngine.initializeDefaultStages(caseA);
    }

    @Test
    @DisplayName("Should successfully upload valid PDF document for owner")
    public void testUploadValidDocument() {
        MockMultipartFile validPdf = new MockMultipartFile("file", "certificate.pdf", "application/pdf", "PDF Dummy Content".getBytes());

        VerificationDocumentResponse doc = documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf, ownerA.getEmail());

        assertNotNull(doc);
        assertEquals("certificate.pdf", doc.getOriginalFileName());
        assertEquals(VerificationDocumentStatus.SUBMITTED, doc.getStatus());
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
        MockMultipartFile validPdf = new MockMultipartFile("file", "secret.pdf", "application/pdf", "Secret Content".getBytes());

        // Owner B attempting to upload document to Company A's case
        assertThrows(UnauthorizedException.class, () -> {
            documentService.uploadDocument(caseA.getId(), VerificationDocumentType.CERTIFICATE_OF_INCORPORATION, validPdf, ownerB.getEmail());
        });

        // Owner B attempting to view Company A's documents
        assertThrows(UnauthorizedException.class, () -> {
            documentService.getDocumentsForCase(caseA.getId(), ownerB.getEmail());
        });
    }
}
