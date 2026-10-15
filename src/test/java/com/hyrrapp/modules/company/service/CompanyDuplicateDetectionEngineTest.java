package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.DuplicateCheckStatus;
import com.hyrrapp.modules.company.entity.DuplicateMatchConfidence;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationDocument;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 21: Company Duplicate Detection Engine Unit Tests")
public class CompanyDuplicateDetectionEngineTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private VerificationDocumentRepository documentRepository;

    @InjectMocks
    private CompanyDuplicateDetectionEngine detectionEngine;

    private Company existingCompany;
    private CompanyVerificationCase activeCase;

    @BeforeEach
    void setUp() {
        existingCompany = new Company();
        existingCompany.setId(101L);
        existingCompany.setName("Acme Solutions Private Limited");
        existingCompany.setLegalRegisteredName("Acme Solutions Pvt Ltd");
        existingCompany.setBusinessRegistrationNo("U72200TG2020PTC123456");
        existingCompany.setTaxIdEin("29ABCDE1234F1Z5");
        existingCompany.setDomain("acmesolutions.com");
        existingCompany.setWebsite("https://www.acmesolutions.com");

        activeCase = CompanyVerificationCase.builder()
                .id(201L)
                .caseNumber("VER-2026-ACME01")
                .company(existingCompany)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build();
    }

    @Test
    @DisplayName("Normalization: strips legal suffixes, punctuation, and whitespace")
    void testNormalizationRoutines() {
        assertEquals("acmesolutions", detectionEngine.normalizeCompanyName("Acme Solutions Pvt Ltd"));
        assertEquals("acmesolutions", detectionEngine.normalizeCompanyName("Acme Solutions, Inc."));
        assertEquals("acmesolutions", detectionEngine.normalizeCompanyName("Acme Solutions LLC"));
        assertEquals("acmesolutions", detectionEngine.normalizeCompanyName("  Acme Solutions Limited  "));

        assertEquals("U72200TG2020PTC123456", detectionEngine.normalizeIdentifier("u72200tg-2020-ptc-123456"));
        assertEquals("29ABCDE1234F1Z5", detectionEngine.normalizeIdentifier(" 29abcde1234f1z5 "));

        assertEquals("acmesolutions.com", detectionEngine.normalizeDomain("https://www.acmesolutions.com/careers/"));
        assertEquals("acmesolutions.com", detectionEngine.normalizeDomain("www.acmesolutions.com"));
    }

    @Test
    @DisplayName("Exact match on Business Registration Number -> EXACT_IDENTIFIER_MATCH, blocking")
    void testExactRegistrationNumberMatch() {
        when(companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(eq("U72200TG2020PTC123456")))
                .thenReturn(Optional.of(existingCompany));
        when(caseRepository.findFirstByCompanyIdAndStatusIn(eq(101L), anySet()))
                .thenReturn(Optional.empty());

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Different Name Corp",
                "different.com",
                "https://different.com",
                "U72200TG2020PTC123456",
                "99XYZ99999",
                "India",
                "Tech Park",
                null,
                null
        );

        assertNotNull(result);
        assertEquals(DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH, result.getConfidence());
        assertEquals(DuplicateCheckStatus.CONFIRMED_MATCH, result.getLegacyStatus());
        assertFalse(result.isCanProceed());
        assertEquals("business_registration_no", result.getMatchedField());
        assertEquals(101L, result.getMatchedCompany().getId());
        assertTrue(result.getMatchScore() >= 50.0);
        assertNotNull(result.getSafeWarningMessage());
    }

    @Test
    @DisplayName("Exact match on Tax ID / EIN -> EXACT_IDENTIFIER_MATCH, blocking")
    void testExactTaxIdMatch() {
        when(companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(eq("29ABCDE1234F1Z5")))
                .thenReturn(Optional.of(existingCompany));
        when(caseRepository.findFirstByCompanyIdAndStatusIn(eq(101L), anySet()))
                .thenReturn(Optional.empty());

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Fresh Start LLC",
                "freshstart.com",
                "https://freshstart.com",
                "NEWREG999",
                "29ABCDE1234F1Z5",
                "India",
                "Whitefield",
                null,
                null
        );

        assertNotNull(result);
        assertEquals(DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH, result.getConfidence());
        assertFalse(result.isCanProceed());
        assertEquals("tax_id", result.getMatchedField());
    }

    @Test
    @DisplayName("Active verification case already open -> EXACT_ACTIVE_CASE_MATCH, blocking")
    void testActiveCaseMatch() {
        when(companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(eq("U72200TG2020PTC123456")))
                .thenReturn(Optional.of(existingCompany));
        when(caseRepository.findFirstByCompanyIdAndStatusIn(eq(101L), anySet()))
                .thenReturn(Optional.of(activeCase));

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Acme Solutions",
                "acmesolutions.com",
                "https://acmesolutions.com",
                "U72200TG2020PTC123456",
                null,
                "India",
                "HiTech City",
                null,
                null
        );

        assertNotNull(result);
        assertEquals(DuplicateMatchConfidence.EXACT_ACTIVE_CASE_MATCH, result.getConfidence());
        assertFalse(result.isCanProceed());
        assertNotNull(result.getMatchedCase());
        assertEquals("VER-2026-ACME01", result.getMatchedCase().getCaseNumber());
        assertTrue(result.getSafeWarningMessage().contains("active verification application is already in progress"));
    }

    @Test
    @DisplayName("Exact document cryptographic hash match -> EXACT_DOCUMENT_MATCH, blocking")
    void testCryptographicDocumentHashMatch() {
        String testChecksum = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        CompanyVerificationCase closedCase = CompanyVerificationCase.builder()
                .id(202L)
                .caseNumber("VER-2025-CLOSED")
                .company(existingCompany)
                .status(VerificationCaseStatus.APPROVED)
                .build();
        VerificationDocument doc = VerificationDocument.builder()
                .id(501L)
                .checksum(testChecksum)
                .verificationCase(closedCase)
                .build();

        when(companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(documentRepository.findByChecksumInAndVerificationCaseCompanyIdNot(eq(List.of(testChecksum)), anyLong()))
                .thenReturn(List.of(doc));

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Brand New Co",
                "brandnew.org",
                "https://brandnew.org",
                "UNIQUE-REG",
                "UNIQUE-TAX",
                "US",
                "100 Broadway",
                null,
                List.of(testChecksum)
        );

        assertNotNull(result);
        assertEquals(DuplicateMatchConfidence.EXACT_DOCUMENT_MATCH, result.getConfidence());
        assertFalse(result.isCanProceed());
        assertNotNull(result.getMatchedDocument());
        assertEquals(501L, result.getMatchedDocument().getId());
    }

    @Test
    @DisplayName("Similar name + domain match -> STRONG_MATCH, non-blocking warning")
    void testStrongMatchNonBlocking() {
        when(companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findFirstByDomainIgnoreCaseAndDeletedFalse(eq("acmesolutions.com")))
                .thenReturn(Optional.of(existingCompany));
        when(companyRepository.findAllByNameIgnoreCase(eq("Acme Solutions")))
                .thenReturn(List.of(existingCompany));

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Acme Solutions",
                "acmesolutions.com",
                "https://acmesolutions.com",
                "DIFF-REG",
                "DIFF-TAX",
                "US",
                "Main Street",
                null,
                null
        );

        assertNotNull(result);
        assertEquals(DuplicateMatchConfidence.STRONG_MATCH, result.getConfidence());
        assertTrue(result.isCanProceed(), "Strong match should not block submission outright; reviewer will investigate");
        assertTrue(result.getMatchScore() >= 45.0);
    }

    @Test
    @DisplayName("Clean candidate with no matching identifiers -> NO_MATCH, canProceed = true")
    void testCleanCandidateNoMatch() {
        when(companyRepository.findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findFirstByDomainIgnoreCaseAndDeletedFalse(anyString()))
                .thenReturn(Optional.empty());
        when(companyRepository.findAllByNameIgnoreCase(anyString()))
                .thenReturn(List.of());

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Quantum Robotics Inc",
                "quantumrobotics.io",
                "https://quantumrobotics.io",
                "REG-NEW-001",
                "TAX-NEW-001",
                "Germany",
                "Berlin Tech Hub",
                null,
                null
        );

        assertNotNull(result);
        assertEquals(DuplicateMatchConfidence.NO_MATCH, result.getConfidence());
        assertEquals(DuplicateCheckStatus.NO_MATCH, result.getLegacyStatus());
        assertTrue(result.isCanProceed());
        assertEquals(0.0, result.getMatchScore());
        assertNull(result.getSafeWarningMessage());
    }

    @Test
    @DisplayName("Exclude company ID: updating company does not conflict with its own existing record")
    void testExcludeCompanyId() {
        when(companyRepository.findConflictingRegistrationNo(eq(101L), eq("U72200TG2020PTC123456")))
                .thenReturn(List.of());
        when(companyRepository.findConflictingTaxId(eq(101L), eq("29ABCDE1234F1Z5")))
                .thenReturn(List.of());
        when(companyRepository.findFirstByDomainIgnoreCaseAndDeletedFalse(eq("acmesolutions.com")))
                .thenReturn(Optional.of(existingCompany));

        CompanyDuplicateDetectionEngine.DetectionResult result = detectionEngine.evaluateCandidate(
                "Acme Solutions Private Limited",
                "acmesolutions.com",
                "https://acmesolutions.com",
                "U72200TG2020PTC123456",
                "29ABCDE1234F1Z5",
                "India",
                "Tech Park",
                101L, // excluding self
                null
        );

        assertNotNull(result);
        assertTrue(result.isCanProceed());
    }
}
