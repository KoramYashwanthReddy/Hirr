package com.hyrrapp.modules.company;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.CompanyRegistrationRequest;
import com.hyrrapp.modules.company.dto.CompanyRegistrationResponse;
import com.hyrrapp.modules.company.entity.CompanyDocument;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.repository.CompanyDocumentRepository;
import com.hyrrapp.modules.company.service.CompanyRegistrationService;
import com.hyrrapp.modules.company.service.CompanyRegistrationOtpService;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyRegistrationFileUploadTest {

    @Autowired
    private CompanyRegistrationService registrationService;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyDocumentRepository documentRepository;

    @MockitoBean
    private CompanyRegistrationOtpService registrationOtpService;

    @MockitoBean
    private EmailCommunicationService emailService;

    @Test
    @DisplayName("Registration rejects missing and invalid pre-registration OTP sessions")
    void testRegistrationRejectsMissingOrInvalidOtpSession() {
        org.mockito.Mockito.doThrow(new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Pre-registration email OTP verification token is missing."))
                .when(registrationOtpService).validateVerifiedSessionOrThrow(
                        org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.anyString());
        org.mockito.Mockito.doThrow(new BadRequestException("EMAIL_VERIFICATION_REQUIRED: Invalid verification session."))
                .when(registrationOtpService).validateVerifiedSessionOrThrow(
                        org.mockito.ArgumentMatchers.eq("not-a-valid-session"), org.mockito.ArgumentMatchers.anyString());

        CompanyRegistrationRequest request = CompanyRegistrationRequest.builder()
                .workEmail("owner@secure-corp.com")
                .build();

        BadRequestException missingToken = assertThrows(BadRequestException.class,
                () -> registrationService.registerCompany(request));
        assertTrue(missingToken.getMessage().contains("EMAIL_VERIFICATION_REQUIRED"));

        request.setVerificationSessionToken("not-a-valid-session");
        BadRequestException invalidToken = assertThrows(BadRequestException.class,
                () -> registrationService.registerCompany(request));
        assertTrue(invalidToken.getMessage().contains("EMAIL_VERIFICATION_REQUIRED"));
    }

    @Test
    @DisplayName("End-to-end registration with verification document uploads")
    void testCompanyRegistrationWithUploadedFiles() {
        CompanyRegistrationRequest request = CompanyRegistrationRequest.builder()
                .firstName("John")
                .lastName("Doe")
                .workEmail("john@acme-corp.com")
                .phone("+1-555-0144")
                .password("SecurePassword123!")
                .termsAccepted(true)
                .legalName("Acme Corporation Global LLC")
                .displayName("Acme Corp")
                .website("https://acme-corp.com")
                .industry("Technology & Software")
                .companySize("51-200 employees")
                .country("United States")
                .state("California")
                .city("San Francisco")
                .description("Global software innovations enterprise.")
                .annualHiringVolume("51-200 hires/year")
                .expectedRecruiters(3)
                .expectedInterviewers(10)
                .verificationSessionToken(verifyRegistrationEmail("john@acme-corp.com"))
                .build();

        MockMultipartFile incDoc = new MockMultipartFile(
                "files",
                "incorporation_certificate.pdf",
                "application/pdf",
                "Mock PDF Certificate Data".getBytes()
        );

        MockMultipartFile taxDoc = new MockMultipartFile(
                "files",
                "tax_id_ein_document.pdf",
                "application/pdf",
                "Mock Tax W-9 Data".getBytes()
        );

        MockMultipartFile addressDoc = new MockMultipartFile(
                "files",
                "utility_bill_address.pdf",
                "application/pdf",
                "Mock Proof of Address Data".getBytes()
        );

        MockMultipartFile logoDoc = new MockMultipartFile(
                "files",
                "company_logo.png",
                "image/png",
                "Mock PNG Image Data".getBytes()
        );

        MultipartFile[] files = new MultipartFile[]{ incDoc, taxDoc, addressDoc, logoDoc };
        String[] docTypes = new String[]{ "incorporationDoc", "taxDoc", "addressDoc", "logoDoc" };

        CompanyRegistrationResponse response = registrationService.registerCompany(request, files, docTypes);

        assertNotNull(response);
        assertNotNull(response.getCompanyId());
        assertEquals("Acme Corporation Global LLC", response.getCompanyName());
        assertNotNull(response.getToken());
        assertEquals(4, response.getUploadedDocumentsCount());

        // Verify CompanyDocument records were persisted
        Long companyId = response.getCompanyId();
        List<CompanyDocument> storedDocs = documentRepository.findByCompanyIdOrderByUploadedAtDesc(companyId);
        assertEquals(4, storedDocs.size());

        // Verify document attributes
        boolean foundInc = storedDocs.stream().anyMatch(d -> "incorporationDoc".equals(d.getDocType()) && "incorporation_certificate.pdf".equals(d.getFileName()));
        boolean foundTax = storedDocs.stream().anyMatch(d -> "taxDoc".equals(d.getDocType()) && "tax_id_ein_document.pdf".equals(d.getFileName()));
        boolean foundAddress = storedDocs.stream().anyMatch(d -> "addressDoc".equals(d.getDocType()) && "utility_bill_address.pdf".equals(d.getFileName()));
        boolean foundLogo = storedDocs.stream().anyMatch(d -> "logoDoc".equals(d.getDocType()) && "company_logo.png".equals(d.getFileName()));

        assertTrue(foundInc, "Certificate of incorporation should be stored");
        assertTrue(foundTax, "Tax ID / EIN document should be stored");
        assertTrue(foundAddress, "Address proof document should be stored");
        assertTrue(foundLogo, "Company logo document should be stored");

        // Verify company logoUrl was automatically set
        Company company = companyRepository.findById(companyId).orElseThrow();
        assertNotNull(company.getLogoUrl());
        assertTrue(company.getLogoUrl().contains("/download"), "Logo URL should point to download endpoint");
    }

    @Test
    @DisplayName("Backward compatibility: registration without files succeeds")
    void testCompanyRegistrationWithoutFiles() {
        CompanyRegistrationRequest request = CompanyRegistrationRequest.builder()
                .firstName("Bob")
                .lastName("Taylor")
                .workEmail("bob@beta-corp.com")
                .phone("+1-555-0155")
                .password("SecurePassword123!")
                .termsAccepted(true)
                .legalName("Beta Corp")
                .displayName("Beta Corp")
                .website("https://beta-corp.com")
                .industry("Financial Services")
                .companySize("11-50 employees")
                .country("United States")
                .city("New York")
                .description("Financial services provider.")
                .verificationSessionToken(verifyRegistrationEmail("bob@beta-corp.com"))
                .build();

        CompanyRegistrationResponse response = registrationService.registerCompany(request);

        assertNotNull(response);
        assertNotNull(response.getCompanyId());
        assertEquals("Beta Corp", response.getCompanyName());
        assertEquals(0, response.getUploadedDocumentsCount());

        List<CompanyDocument> storedDocs = documentRepository.findByCompanyIdOrderByUploadedAtDesc(response.getCompanyId());
        assertTrue(storedDocs.isEmpty());
    }

    private String verifyRegistrationEmail(String email) {
        String token = "verified-" + email;
        com.hyrrapp.modules.company.entity.CompanyRegistrationEmailVerificationSession session =
                com.hyrrapp.modules.company.entity.CompanyRegistrationEmailVerificationSession.builder()
                        .email(email)
                        .verificationSessionToken(token)
                        .status("VERIFIED")
                        .expiresAt(java.time.LocalDateTime.now().plusHours(1))
                        .build();
        org.mockito.Mockito.when(registrationOtpService.validateVerifiedSessionOrThrow(token, email))
                .thenReturn(session);
        return token;
    }
}
