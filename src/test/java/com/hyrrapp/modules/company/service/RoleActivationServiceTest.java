package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.RoleActivationJsonStore;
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
import org.mockito.Spy;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RoleActivationServiceTest {

    @Mock
    private RoleActivationJsonStore activationRepository;
    @Mock
    private CompanyInvitationRepository invitationRepository;
    @Mock
    private CompanyMemberRepository memberRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @Mock
    private JwtTokenProvider tokenProvider;
    @Mock
    private EmailCommunicationService emailService;
    @Mock
    private com.hyrrapp.modules.notification.service.NotificationService notificationService;
    @Mock
    private SuperAdminAuditLogService auditLogService;
    @Mock
    private CompanyActivityLogService activityLogService;

    @InjectMocks
    private RoleActivationService roleActivationService;

    private User testUser;
    private Company testCompany;
    private CompanyInvitation testInvitation;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(100L)
                .email("sarah@example.com")
                .firstName("Sarah")
                .lastName("Williams")
                .name("Sarah Williams")
                .role(Role.USER)
                .active(true)
                .build();

        testCompany = Company.builder()
                .id(50L)
                .name("ABC Technologies")
                .email("info@abctech.com")
                .membersCount(5)
                .build();

        testInvitation = CompanyInvitation.builder()
                .id(1L)
                .token("SECURE_INVITE_TOKEN_123")
                .company(testCompany)
                .email("sarah@example.com")
                .fullName("Sarah Williams")
                .department("Engineering")
                .role(CompanyRole.RECRUITER)
                .status(InvitationStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();
    }

    @Test
    @DisplayName("Initiate Role Activation with Valid Token - Success")
    void initiateActivation_Success() {
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123")).thenReturn(Optional.of(testInvitation));
        when(activationRepository.findByInvitationId(1L)).thenReturn(Optional.empty());

        when(activationRepository.save(any(RoleActivationProfile.class))).thenAnswer(inv -> {
            RoleActivationProfile p = inv.getArgument(0);
            p.setId(200L);
            return p;
        });

        RoleActivationResponse response = roleActivationService.initiateActivation("SECURE_INVITE_TOKEN_123", testUser);

        assertNotNull(response);
        assertEquals(200L, response.getActivationId());
        assertEquals(CompanyRole.RECRUITER, response.getTargetRole());
        assertEquals("ABC Technologies", response.getCompanyName());
        assertEquals(ActivationStatus.IN_PROGRESS, response.getStatus());

        verify(activationRepository).save(any(RoleActivationProfile.class));
    }

    @Test
    @DisplayName("Initiate Role Activation with Email Mismatch - Fails")
    void initiateActivation_EmailMismatch() {
        User anotherUser = User.builder()
                .id(101L)
                .email("wrong@example.com")
                .active(true)
                .build();

        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123")).thenReturn(Optional.of(testInvitation));

        assertThrows(BadRequestException.class, () -> {
            roleActivationService.initiateActivation("SECURE_INVITE_TOKEN_123", anotherUser);
        });
    }

    @Test
    @DisplayName("Confirm and Activate Role - Success & Atomic Transaction")
    void confirmAndActivateRole_Success() {
        RoleActivationProfile profile = RoleActivationProfile.builder()
                .id(200L)
                .user(testUser)
                .company(testCompany)
                .invitation(testInvitation)
                .targetRole(CompanyRole.RECRUITER)
                .status(ActivationStatus.READY_FOR_REVIEW)
                .currentStep(4)
                .completionPercentage(100)
                .roleData("{\"jobTitle\":\"Senior Recruiter\",\"department\":\"Engineering\"}")
                .build();

        when(activationRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(profile));
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));
        when(memberRepository.findByCompanyIdAndUserId(50L, 100L)).thenReturn(Optional.of(
                CompanyMember.builder().id(300L).company(testCompany).user(testUser)
                        .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.PENDING)
                        .activationData(Map.of("invitationId", 1L)).build()));
        when(memberRepository.save(any(CompanyMember.class))).thenAnswer(i -> {
            CompanyMember m = i.getArgument(0);
            m.setId(300L);
            return m;
        });
        when(memberRepository.findByUserId(100L)).thenReturn(List.of(CompanyMember.builder()
                .company(testCompany).user(testUser).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build()));

        when(tokenProvider.generateToken(any())).thenReturn("MOCK_JWT_TOKEN");

        ConfirmActivationRequest req = new ConfirmActivationRequest(true);
        Map<String, Object> result = roleActivationService.confirmAndActivateRole(200L, req, testUser);

        assertNotNull(result);
        assertEquals("MOCK_JWT_TOKEN", result.get("token"));
        assertEquals("ABC Technologies", result.get("companyName"));
        assertEquals("RECRUITER", result.get("role"));
        assertEquals("/app/recruiter/index.html", result.get("redirectUrl"));

        assertEquals(InvitationStatus.ACCEPTED, testInvitation.getStatus());
        assertEquals(ActivationStatus.COMPLETED, profile.getStatus());
        assertTrue(profile.getVerified());
        assertEquals(Role.USER, testUser.getRole());
        verify(userRepository, never()).save(testUser);
        ArgumentCaptor<Authentication> authentication = ArgumentCaptor.forClass(Authentication.class);
        verify(tokenProvider).generateToken(authentication.capture());
        assertTrue(authentication.getValue().getAuthorities().stream()
                .anyMatch(authority -> "ROLE_RECRUITER".equals(authority.getAuthority())));

        verify(memberRepository).save(any(CompanyMember.class));
        verify(invitationRepository).save(testInvitation);
        verify(activationRepository).save(profile);
        verify(invitationRepository).findByTokenForUpdate("SECURE_INVITE_TOKEN_123");
    }

    @Test
    void existingOwnerCannotBeDemotedByRoleActivation() {
        RoleActivationProfile profile = readyProfile();
        when(activationRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(profile));
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));
        when(memberRepository.findByCompanyIdAndUserId(50L, 100L)).thenReturn(Optional.of(
                CompanyMember.builder().company(testCompany).user(testUser)
                        .role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build()));

        assertThrows(BadRequestException.class,
                () -> roleActivationService.confirmAndActivateRole(200L, new ConfirmActivationRequest(true), testUser));
        verify(memberRepository, never()).save(any());
        verify(invitationRepository, never()).save(any());
        verify(tokenProvider, never()).generateToken(any());
    }

    @Test
    void mismatchedProfileRoleCannotEscalateInvitation() {
        RoleActivationProfile profile = readyProfile();
        profile.setTargetRole(CompanyRole.COMPANY_ADMIN);
        when(activationRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(profile));
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));

        assertThrows(com.hyrrapp.common.exception.UnauthorizedException.class,
                () -> roleActivationService.confirmAndActivateRole(200L, new ConfirmActivationRequest(true), testUser));
        verifyNoInteractions(memberRepository, tokenProvider);
    }

    @Test
    void revokedInvitationCannotActivateAfterProfileWasPrepared() {
        RoleActivationProfile profile = readyProfile();
        testInvitation.setStatus(InvitationStatus.REVOKED);
        when(activationRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(profile));
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));

        assertThrows(BadRequestException.class,
                () -> roleActivationService.confirmAndActivateRole(200L, new ConfirmActivationRequest(true), testUser));
        verifyNoInteractions(memberRepository, tokenProvider);
    }

    @Test
    void revokedInvitationCannotContinueActivationSteps() {
        RoleActivationProfile profile = readyProfile();
        profile.setStatus(ActivationStatus.IN_PROGRESS);
        testInvitation.setStatus(InvitationStatus.REVOKED);
        when(activationRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(profile));

        assertThrows(BadRequestException.class,
                () -> roleActivationService.updateActivationStep(200L,
                        UpdateActivationStepRequest.builder().step(2).firstName("Changed").build(), testUser));
        verify(userRepository, never()).save(any());
        verify(activationRepository, never()).save(any());
    }

    @Test
    void initiationRejectsExistingMembershipAndOwnerInvitation() {
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));
        when(memberRepository.findByCompanyIdAndUserId(50L, 100L)).thenReturn(Optional.of(
                CompanyMember.builder().company(testCompany).user(testUser)
                        .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build()));
        assertThrows(BadRequestException.class,
                () -> roleActivationService.initiateActivation("SECURE_INVITE_TOKEN_123", testUser));
        verify(activationRepository, never()).save(any());

        testInvitation.setRole(CompanyRole.COMPANY_OWNER);
        assertThrows(BadRequestException.class,
                () -> roleActivationService.initiateActivation("SECURE_INVITE_TOKEN_123", testUser));
    }

    @Test
    void acceptedInvitationContinuesOnboardingWithoutSecondRoleGrant() {
        testInvitation.setStatus(InvitationStatus.ACCEPTED);
        CompanyMember existing = CompanyMember.builder().id(300L).company(testCompany).user(testUser)
                .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build();
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));
        when(memberRepository.findByCompanyIdAndUserId(50L, 100L)).thenReturn(Optional.of(existing));
        when(activationRepository.findByInvitationId(1L)).thenReturn(Optional.empty());
        when(activationRepository.save(any(RoleActivationProfile.class))).thenAnswer(call -> {
            RoleActivationProfile saved = call.getArgument(0);
            saved.setId(200L);
            return saved;
        });

        RoleActivationResponse started = roleActivationService.initiateActivation("SECURE_INVITE_TOKEN_123", testUser);
        assertEquals(200L, started.getActivationId());
        RoleActivationProfile profile = readyProfile();
        when(activationRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(profile));
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));
        when(memberRepository.findByUserId(100L)).thenReturn(List.of(existing));
        when(tokenProvider.generateToken(any())).thenReturn("issued-token");

        Map<String, Object> result = roleActivationService.confirmAndActivateRole(
                200L, new ConfirmActivationRequest(true), testUser);
        assertEquals("issued-token", result.get("token"));
        assertEquals(300L, result.get("membershipId"));
        verify(memberRepository, never()).save(any());
        verify(invitationRepository, never()).save(testInvitation);
        verify(companyRepository, never()).save(any());
    }

    @Test
    void acceptedInvitationCannotOnboardAfterMembershipRoleChanges() {
        testInvitation.setStatus(InvitationStatus.ACCEPTED);
        CompanyMember changed = CompanyMember.builder().company(testCompany).user(testUser)
                .role(CompanyRole.INTERVIEWER).status(CompanyMemberStatus.ACTIVE).build();
        when(invitationRepository.findByTokenForUpdate("SECURE_INVITE_TOKEN_123"))
                .thenReturn(Optional.of(testInvitation));
        when(memberRepository.findByCompanyIdAndUserId(50L, 100L)).thenReturn(Optional.of(changed));

        assertThrows(com.hyrrapp.common.exception.UnauthorizedException.class,
                () -> roleActivationService.initiateActivation("SECURE_INVITE_TOKEN_123", testUser));
        verify(activationRepository, never()).save(any());
    }

    private RoleActivationProfile readyProfile() {
        return RoleActivationProfile.builder()
                .id(200L).user(testUser).company(testCompany).invitation(testInvitation)
                .targetRole(CompanyRole.RECRUITER).status(ActivationStatus.READY_FOR_REVIEW)
                .currentStep(4).completionPercentage(100).roleData("{}")
                .build();
    }
}
