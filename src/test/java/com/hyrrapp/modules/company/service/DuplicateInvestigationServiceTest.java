package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.DuplicateInvestigationTransitionException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyDuplicateInvestigationRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationAuditEventRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 21: Duplicate Investigation Service Unit Tests")
public class DuplicateInvestigationServiceTest {

    @Mock
    private CompanyDuplicateInvestigationRepository investigationRepository;

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private VerificationAuditEventRepository auditEventRepository;

    @InjectMocks
    private DuplicateInvestigationService investigationService;

    private User adminUser;
    private User regularUser;
    private Company candidateCompany;
    private Company matchedCompany;
    private CompanyVerificationCase candidateCase;
    private CompanyDuplicateInvestigation investigation;

    @BeforeEach
    void setUp() {
        adminUser = User.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .role(Role.SUPER_ADMIN)
                .build();

        regularUser = User.builder()
                .id(2L)
                .email("jobseeker@hyrrapp.com")
                .role(Role.USER)
                .build();

        candidateCompany = new Company();
        candidateCompany.setId(10L);
        candidateCompany.setName("Acme Labs Inc");
        candidateCompany.setBusinessRegistrationNo("REG-12345");
        candidateCompany.setTaxIdEin("TAX-12345");
        candidateCompany.setDomain("acmelabs.io");

        matchedCompany = new Company();
        matchedCompany.setId(20L);
        matchedCompany.setName("Acme Labs Corporation");
        matchedCompany.setBusinessRegistrationNo("REG-12345");
        matchedCompany.setTaxIdEin("TAX-12345");
        matchedCompany.setDomain("acmelabs.com");

        candidateCase = CompanyVerificationCase.builder()
                .id(100L)
                .caseNumber("VER-2026-CASE100")
                .company(candidateCompany)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build();

        investigation = CompanyDuplicateInvestigation.builder()
                .id(1L)
                .investigationNumber("DUP-INV-000001")
                .verificationCase(candidateCase)
                .candidateCompany(candidateCompany)
                .matchedCompany(matchedCompany)
                .confidence(DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH)
                .status(DuplicateInvestigationStatus.DETECTED)
                .matchScore(85.0)
                .matchedIdentifiers("business_registration_no")
                .matchReasons("Exact match found on Business Registration Number")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .version(0L)
                .build();
    }

    @Test
    @DisplayName("Record investigation: persists investigation and records audit event")
    void testRecordInvestigationIfApplicable() {
        CompanyDuplicateDetectionEngine.DetectionResult detectionResult = CompanyDuplicateDetectionEngine.DetectionResult.builder()
                .confidence(DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH)
                .matchedCompany(matchedCompany)
                .matchScore(85.0)
                .matchedField("business_registration_no")
                .matchReasons(List.of("Exact match found on Business Registration Number: 'REG-12345'"))
                .canProceed(false)
                .build();

        when(investigationRepository.save(any(CompanyDuplicateInvestigation.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CompanyDuplicateInvestigation saved = investigationService.recordInvestigationIfApplicable(
                candidateCase, candidateCompany, detectionResult);

        assertNotNull(saved);
        assertEquals(DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH, saved.getConfidence());
        assertEquals(DuplicateInvestigationStatus.DETECTED, saved.getStatus());
        assertEquals(85.0, saved.getMatchScore());

        verify(auditEventRepository).save(argThat(event ->
                "POTENTIAL_DUPLICATE_DETECTED".equals(event.getAction()) &&
                "DUPLICATE_DETECTION".equals(event.getStage())
        ));
    }

    @Test
    @DisplayName("Record investigation returns null for NO_MATCH")
    void testRecordInvestigationNoMatch() {
        CompanyDuplicateDetectionEngine.DetectionResult noMatch = CompanyDuplicateDetectionEngine.DetectionResult.builder()
                .confidence(DuplicateMatchConfidence.NO_MATCH)
                .matchedCompany(null)
                .build();

        CompanyDuplicateInvestigation result = investigationService.recordInvestigationIfApplicable(
                candidateCase, candidateCompany, noMatch);

        assertNull(result);
        verify(investigationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Reviewer access control: non-admin throws UnauthorizedException")
    void testNonAdminAccessDenied() {
        when(userRepository.findByEmail(eq("jobseeker@hyrrapp.com")))
                .thenReturn(Optional.of(regularUser));

        assertThrows(UnauthorizedException.class, () ->
                investigationService.getInvestigationDetails(1L, "jobseeker@hyrrapp.com"));
    }

    @Test
    @DisplayName("Resolve investigation: DETECTED -> CONFIRMED_DUPLICATE updates status and audits")
    void testResolveConfirmedDuplicate() {
        when(userRepository.findByEmail(eq("admin@hyrrapp.com")))
                .thenReturn(Optional.of(adminUser));
        when(investigationRepository.findById(eq(1L)))
                .thenReturn(Optional.of(investigation));
        when(investigationRepository.save(any(CompanyDuplicateInvestigation.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        DuplicateResolutionRequest request = DuplicateResolutionRequest.builder()
                .action(DuplicateResolutionAction.MARK_CONFIRMED_DUPLICATE)
                .notes("Confirmed legal duplicate through MCA portal verification.")
                .build();

        DuplicateResolutionResponse response = investigationService.resolveInvestigation(1L, request, "admin@hyrrapp.com");

        assertNotNull(response);
        assertTrue(response.isSuccess());
        assertEquals(DuplicateInvestigationStatus.DETECTED, response.getPreviousStatus());
        assertEquals(DuplicateInvestigationStatus.CONFIRMED_DUPLICATE, response.getNewStatus());
        assertEquals(DuplicateResolutionAction.MARK_CONFIRMED_DUPLICATE, response.getActionTaken());

        verify(auditEventRepository).save(argThat(event ->
                "DUPLICATE_INVESTIGATION_RESOLVED".equals(event.getAction()) &&
                "CONFIRMED_DUPLICATE".equals(event.getNewStatus())
        ));
    }

    @Test
    @DisplayName("Resolve investigation: DETECTED -> NOT_A_DUPLICATE (False Positive)")
    void testResolveFalsePositive() {
        when(userRepository.findByEmail(eq("admin@hyrrapp.com")))
                .thenReturn(Optional.of(adminUser));
        when(investigationRepository.findById(eq(1L)))
                .thenReturn(Optional.of(investigation));
        when(investigationRepository.save(any(CompanyDuplicateInvestigation.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        DuplicateResolutionRequest request = DuplicateResolutionRequest.builder()
                .action(DuplicateResolutionAction.MARK_FALSE_POSITIVE)
                .notes("Distinct business entities with coincidentally similar brand names.")
                .build();

        DuplicateResolutionResponse response = investigationService.resolveInvestigation(1L, request, "admin@hyrrapp.com");

        assertNotNull(response);
        assertEquals(DuplicateInvestigationStatus.NOT_A_DUPLICATE, response.getNewStatus());
    }

    @Test
    @DisplayName("Invalid state transition throws DuplicateInvestigationTransitionException")
    void testInvalidTransitionThrowsException() {
        investigation.setStatus(DuplicateInvestigationStatus.CONFIRMED_DUPLICATE); // Terminal status

        when(userRepository.findByEmail(eq("admin@hyrrapp.com")))
                .thenReturn(Optional.of(adminUser));
        when(investigationRepository.findById(eq(1L)))
                .thenReturn(Optional.of(investigation));

        DuplicateResolutionRequest request = DuplicateResolutionRequest.builder()
                .action(DuplicateResolutionAction.MARK_FALSE_POSITIVE)
                .notes("Attempting to flip confirmed duplicate")
                .build();

        DuplicateInvestigationTransitionException ex = assertThrows(
                DuplicateInvestigationTransitionException.class,
                () -> investigationService.resolveInvestigation(1L, request, "admin@hyrrapp.com")
        );

        assertTrue(ex.getMessage().contains("not permitted from status CONFIRMED_DUPLICATE"));
    }

    @Test
    @DisplayName("Search investigations: returns paged summaries")
    void testSearchInvestigations() {
        Pageable pageable = PageRequest.of(0, 10);
        when(investigationRepository.searchInvestigations(eq(DuplicateInvestigationStatus.DETECTED), isNull(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(investigation)));

        Page<DuplicateInvestigationSummaryDto> result = investigationService.getInvestigations(
                DuplicateInvestigationStatus.DETECTED, null, pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("DUP-INV-000001", result.getContent().get(0).getInvestigationNumber());
    }
}
