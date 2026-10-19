package com.hyrrapp.modules.profile;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.OwnershipTransferResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.security.VerificationPermissionRegistry;
import com.hyrrapp.modules.company.security.VerificationSecurityService;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 18: Company Verification, Business Identity Governance and Ownership Controls Tests")
class CompanyVerificationAndOwnershipGovernanceTest {

    @Mock
    private CompanyVerificationRepository verificationRepository;

    @Mock
    private VerificationEventRepository eventRepository;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository memberRepository;

    @Mock
    private CompanyOwnershipTransferRepository transferRepository;

    @Mock
    private EmailCommunicationService emailService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyOnboardingRepository onboardingRepository;

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private VerificationDocumentRepository documentRepository;

    @Mock
    private VerificationPermissionRegistry permissionRegistry;

    private CompanyVerificationEngine verificationEngine;
    private CompanyApprovalService approvalService;
    private CompanyOwnershipTransferService ownershipTransferService;
    private VerificationSecurityService verificationSecurity;

    private Company testCompany;
    private User ownerUser;
    private User proposedUser;
    private User adminUser;
    private CompanyMember ownerMember;
    private CompanyMember proposedMember;

    @BeforeEach
    void setUp() {
        verificationEngine = new CompanyVerificationEngine(verificationRepository, eventRepository, auditLogService);
        approvalService = new CompanyApprovalService(
                verificationRepository,
                eventRepository,
                companyRepository,
                onboardingRepository,
                userRepository,
                verificationEngine,
                auditLogService,
                emailService,
                memberRepository
        );
        ownershipTransferService = new CompanyOwnershipTransferService(
                transferRepository,
                memberRepository,
                companyRepository,
                emailService,
                auditLogService
        );
        verificationSecurity = new VerificationSecurityService(
                userRepository,
                companyRepository,
                memberRepository,
                caseRepository,
                documentRepository,
                null,
                null,
                null,
                permissionRegistry
        );

        testCompany = Company.builder()
                .id(100L)
                .name("Acme Corporation")
                .legalRegisteredName("Acme Global Inc.")
                .domain("acme.com")
                .email("contact@acme.com")
                .status("ACTIVE")
                .verification("UNVERIFIED")
                .verificationStatus("DRAFT")
                .build();

        ownerUser = User.builder()
                .id(1L)
                .email("owner@acme.com")
                .name("Alice Owner")
                .role(Role.USER)
                .enabled(true)
                .build();

        proposedUser = User.builder()
                .id(2L)
                .email("proposed@acme.com")
                .name("Bob Recipient")
                .role(Role.USER)
                .enabled(true)
                .build();

        adminUser = User.builder()
                .id(99L)
                .email("admin@hirrapp.com")
                .name("Admin Reviewer")
                .role(Role.ADMIN)
                .enabled(true)
                .build();

        ownerMember = CompanyMember.builder()
                .id(10L)
                .company(testCompany)
                .user(ownerUser)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        proposedMember = CompanyMember.builder()
                .id(11L)
                .company(testCompany)
                .user(proposedUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
    }

    // =========================================================================
    // 1. VERIFICATION STATE MACHINE TESTS
    // =========================================================================

    @Test
    @DisplayName("Verification State Machine: Valid transition from DRAFT to SUBMITTED")
    void testStateTransition_DraftToSubmitted_Success() {
        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.DRAFT)
                .build();

        when(verificationRepository.save(any(CompanyVerification.class))).thenAnswer(inv -> inv.getArgument(0));

        CompanyVerification result = verificationEngine.transitionState(verification, VerificationStatus.SUBMITTED, "owner@acme.com", "Initial submission");

        assertEquals(VerificationStatus.SUBMITTED, result.getStatus());
        verify(eventRepository, times(1)).save(any(VerificationEvent.class));
        verify(auditLogService, times(1)).logAction(isNull(), eq("owner@acme.com"), eq(100L), eq("contact@acme.com"), eq("VERIFICATION_STATUS_CHANGED"), anyString());
    }

    @Test
    @DisplayName("Verification State Machine: Valid transition from UNDER_REVIEW to APPROVED")
    void testStateTransition_UnderReviewToApproved_Success() {
        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.UNDER_REVIEW)
                .build();

        when(verificationRepository.save(any(CompanyVerification.class))).thenAnswer(inv -> inv.getArgument(0));

        CompanyVerification result = verificationEngine.transitionState(verification, VerificationStatus.APPROVED, "admin@hirrapp.com", "Reviewed and verified");

        assertEquals(VerificationStatus.APPROVED, result.getStatus());
    }

    @Test
    @DisplayName("Verification State Machine: Illegal transition directly from REJECTED to APPROVED throws BadRequestException")
    void testStateTransition_RejectedToApproved_ThrowsBadRequestException() {
        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.REJECTED)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                verificationEngine.transitionState(verification, VerificationStatus.APPROVED, "admin@hirrapp.com", "Attempted bypass")
        );

        assertTrue(ex.getMessage().contains("Illegal verification state transition"));
        verify(verificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Verification State Machine: Illegal transition from APPROVED to DRAFT throws BadRequestException")
    void testStateTransition_ApprovedToDraft_ThrowsBadRequestException() {
        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.APPROVED)
                .build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                verificationEngine.transitionState(verification, VerificationStatus.DRAFT, "admin@hirrapp.com", "Invalid rollback")
        );

        assertTrue(ex.getMessage().contains("Illegal verification state transition"));
    }

    // =========================================================================
    // 2. SEPARATION OF DUTIES IN VERIFICATION REVIEWS
    // =========================================================================

    @Test
    @DisplayName("Separation of Duties: Company owner/member attempting to approve own company throws BadRequestException")
    void testSeparationOfDuties_CompanyOwnerApprovingOwnCompany_ThrowsBadRequestException() {
        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.UNDER_REVIEW)
                .build();

        when(verificationRepository.findByCompanyId(100L)).thenReturn(Optional.of(verification));
        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(memberRepository.findByCompanyIdAndUserId(100L, ownerUser.getId()))
                .thenReturn(Optional.of(ownerMember));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                approvalService.approveCompany(100L, "owner@acme.com", "Self-approval attempt")
        );

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
        verify(verificationRepository, never()).save(any());
    }

    @Test
    @DisplayName("Separation of Duties: Independent admin can approve company verification")
    void testSeparationOfDuties_IndependentAdminApprovingCompany_Success() {
        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(testCompany)
                .status(VerificationStatus.UNDER_REVIEW)
                .build();

        when(verificationRepository.findByCompanyId(100L)).thenReturn(Optional.of(verification));
        when(userRepository.findByEmail("admin@hirrapp.com")).thenReturn(Optional.of(adminUser));
        when(memberRepository.findByCompanyIdAndUserId(100L, adminUser.getId())).thenReturn(Optional.empty());
        when(verificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(companyRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(onboardingRepository.findByCompanyId(100L)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> approvalService.approveCompany(100L, "admin@hirrapp.com", "Official approval"));

        assertEquals("ACTIVE", testCompany.getStatus());
        assertEquals("VERIFIED", testCompany.getVerification());
        assertEquals("APPROVED", testCompany.getVerificationStatus());
    }

    @Test
    @DisplayName("VerificationSecurityService: Member of company cannot execute review or decisions on own case")
    void testVerificationSecurityService_MemberBlockedFromCaseDecisions() {
        CompanyVerificationCase vCase = CompanyVerificationCase.builder()
                .id(50L)
                .company(testCompany)
                .ownerUser(ownerUser)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("owner@acme.com", "credentials", Collections.emptyList())
        );

        when(userRepository.findByEmail("owner@acme.com")).thenReturn(Optional.of(ownerUser));
        when(caseRepository.findById(50L)).thenReturn(Optional.of(vCase));
        when(memberRepository.findByCompanyIdAndUserId(100L, ownerUser.getId())).thenReturn(Optional.of(ownerMember));

        boolean canApprove = verificationSecurity.canApproveCase(50L);
        boolean canReview = verificationSecurity.canReviewCase(50L);
        boolean canMakeDecision = verificationSecurity.canMakeDecision(50L, "APPROVE");

        assertFalse(canApprove, "Owner must not be permitted to approve own case");
        assertFalse(canReview, "Owner must not be permitted to review own case");
        assertFalse(canMakeDecision, "Owner must not be permitted to make decision on own case");

        SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // 3. OWNERSHIP TRANSFER CONTROLS
    // =========================================================================

    @Test
    @DisplayName("Ownership Transfer: Current owner successfully initiates transfer to active member")
    void testInitiateTransfer_Success() {
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        when(memberRepository.findByCompanyIdAndUserId(100L, ownerUser.getId())).thenReturn(Optional.of(ownerMember));
        when(memberRepository.findByCompanyIdAndUserId(100L, proposedUser.getId())).thenReturn(Optional.of(proposedMember));
        when(transferRepository.findByCompanyIdAndStatus(100L, OwnershipTransferStatus.PENDING)).thenReturn(Collections.emptyList());
        when(transferRepository.save(any(CompanyOwnershipTransfer.class))).thenAnswer(inv -> {
            CompanyOwnershipTransfer t = inv.getArgument(0);
            t.setId(500L);
            return t;
        });

        OwnershipTransferResponse response = ownershipTransferService.initiateTransfer(100L, proposedUser.getId(), ownerUser);

        assertNotNull(response);
        assertEquals(500L, response.getId());
        assertEquals(OwnershipTransferStatus.PENDING, response.getStatus());
        assertEquals("owner@acme.com", response.getCurrentOwnerEmail());
        assertEquals("proposed@acme.com", response.getProposedOwnerEmail());
        verify(auditLogService, times(1)).logAction(eq(1L), eq("owner@acme.com"), eq(100L), any(), eq("OWNERSHIP_TRANSFER_STARTED"), anyString());
    }

    @Test
    @DisplayName("Ownership Transfer: Non-owner cannot initiate ownership transfer")
    void testInitiateTransfer_NonOwner_ThrowsUnauthorizedException() {
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        when(memberRepository.findByCompanyIdAndUserId(100L, proposedUser.getId())).thenReturn(Optional.of(proposedMember));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () ->
                ownershipTransferService.initiateTransfer(100L, ownerUser.getId(), proposedUser)
        );

        assertTrue(ex.getMessage().contains("Only the current COMPANY_OWNER can initiate"));
    }

    @Test
    @DisplayName("Ownership Transfer: Proposed owner successfully accepts transfer")
    void testAcceptTransfer_Success() {
        String token = UUID.randomUUID().toString();
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .id(500L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(proposedUser)
                .token(token)
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(5))
                .build();

        when(transferRepository.findByToken(token)).thenReturn(Optional.of(transfer));
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        when(transferRepository.findByTokenForUpdate(token)).thenReturn(Optional.of(transfer));
        when(memberRepository.findByCompanyIdAndUserId(100L, ownerUser.getId())).thenReturn(Optional.of(ownerMember));
        when(memberRepository.findByCompanyIdAndUserId(100L, proposedUser.getId())).thenReturn(Optional.of(proposedMember));
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        OwnershipTransferResponse response = ownershipTransferService.acceptTransfer(token, proposedUser);

        assertNotNull(response);
        assertEquals(OwnershipTransferStatus.ACCEPTED, response.getStatus());
        assertEquals(CompanyRole.COMPANY_ADMIN, ownerMember.getRole(), "Old owner must be demoted to COMPANY_ADMIN");
        assertEquals(CompanyRole.COMPANY_OWNER, proposedMember.getRole(), "Proposed owner must be promoted to COMPANY_OWNER");
        verify(auditLogService, times(1)).logAction(eq(2L), eq("proposed@acme.com"), eq(100L), any(), eq("OWNERSHIP_TRANSFER_COMPLETED"), anyString());
    }

    @Test
    @DisplayName("Ownership Transfer: Unauthorized third party cannot accept transfer")
    void testAcceptTransfer_UnauthorizedUser_ThrowsUnauthorizedException() {
        String token = UUID.randomUUID().toString();
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .id(500L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(proposedUser)
                .token(token)
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(5))
                .build();

        User thirdParty = User.builder().id(999L).email("intruder@evil.com").enabled(true).build();

        when(transferRepository.findByToken(token)).thenReturn(Optional.of(transfer));
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        when(transferRepository.findByTokenForUpdate(token)).thenReturn(Optional.of(transfer));

        UnauthorizedException ex = assertThrows(UnauthorizedException.class, () ->
                ownershipTransferService.acceptTransfer(token, thirdParty)
        );

        assertTrue(ex.getMessage().contains("Only the designated proposed owner can accept"));
    }

    @Test
    @DisplayName("Ownership Transfer: Expired transfer cannot be accepted and transitions to EXPIRED")
    void testAcceptTransfer_ExpiredToken_ThrowsBadRequestException() {
        String token = UUID.randomUUID().toString();
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .id(500L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(proposedUser)
                .token(token)
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().minusDays(1)) // Expired
                .build();

        when(transferRepository.findByToken(token)).thenReturn(Optional.of(transfer));
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        when(transferRepository.findByTokenForUpdate(token)).thenReturn(Optional.of(transfer));

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                ownershipTransferService.acceptTransfer(token, proposedUser)
        );

        assertTrue(ex.getMessage().contains("expired"));
        assertEquals(OwnershipTransferStatus.EXPIRED, transfer.getStatus());
        verify(transferRepository, times(1)).save(transfer);
    }

    @Test
    @DisplayName("Ownership Transfer: Current owner can cancel active pending transfer")
    void testCancelTransfer_Success() {
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .id(500L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(proposedUser)
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(5))
                .build();

        when(memberRepository.findByCompanyIdAndUserId(100L, ownerUser.getId())).thenReturn(Optional.of(ownerMember));
        when(transferRepository.findFirstByCompanyIdAndStatusOrderByCreatedAtDesc(100L, OwnershipTransferStatus.PENDING))
                .thenReturn(Optional.of(transfer));
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        OwnershipTransferResponse response = ownershipTransferService.cancelTransfer(100L, ownerUser);

        assertNotNull(response);
        assertEquals(OwnershipTransferStatus.CANCELLED, response.getStatus());
        verify(auditLogService, times(1)).logAction(eq(1L), eq("owner@acme.com"), eq(100L), any(), eq("OWNERSHIP_TRANSFER_CANCELLED"), anyString());
    }

    @Test
    @DisplayName("Ownership Transfer: Proposed recipient can decline transfer")
    void testRejectTransfer_Success() {
        String token = UUID.randomUUID().toString();
        CompanyOwnershipTransfer transfer = CompanyOwnershipTransfer.builder()
                .id(500L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(proposedUser)
                .token(token)
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(5))
                .build();

        when(transferRepository.findByTokenForUpdate(token)).thenReturn(Optional.of(transfer));
        when(transferRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        OwnershipTransferResponse response = ownershipTransferService.rejectTransfer(token, proposedUser);

        assertNotNull(response);
        assertEquals(OwnershipTransferStatus.REJECTED, response.getStatus());
        verify(auditLogService, times(1)).logAction(eq(2L), eq("proposed@acme.com"), eq(100L), any(), eq("OWNERSHIP_TRANSFER_REJECTED"), anyString());
    }

    // =========================================================================
    // 4. BUSINESS IDENTITY GOVERNANCE & VERIFICATION INTEGRITY
    // =========================================================================

    @Test
    @DisplayName("Business Identity: Company entity default verification is UNVERIFIED")
    void testCompanyEntity_DefaultVerification_IsUnverified() {
        Company newCompany = Company.builder()
                .name("Test Inc")
                .domain("test.com")
                .build();

        assertEquals("UNVERIFIED", newCompany.getVerification(), "Company verification must default to UNVERIFIED");
        assertEquals("DRAFT", newCompany.getVerificationStatus(), "Company verificationStatus must default to DRAFT");
    }
}
