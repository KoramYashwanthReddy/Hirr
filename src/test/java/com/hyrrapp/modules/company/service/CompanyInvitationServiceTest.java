package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.InvitationResponse;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingJsonStore;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CompanyInvitationServiceTest {

    @Mock
    private CompanyInvitationRepository invitationRepository;

    @Mock
    private CompanyMemberRepository memberRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyOnboardingJsonStore onboardingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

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

    @Mock
    private com.hyrrapp.modules.email.repository.EmailMessageRepository emailMessageRepository;

    @InjectMocks
    private CompanyInvitationService invitationService;

    private User inviter;
    private Company company;

    @BeforeEach
    void setUp() {
        inviter = User.builder().id(10L).email("owner@acme.com").name("Owner").role(Role.COMPANY_OWNER).active(true).build();
        company = Company.builder().id(100L).name("Acme Corp").build();

        CompanyMember ownerMember = CompanyMember.builder().company(company).user(inviter).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build();

        lenient().when(memberRepository.findByCompanyIdAndUserId(100L, 10L)).thenReturn(Optional.of(ownerMember));
        lenient().when(companyRepository.findById(100L)).thenReturn(Optional.of(company));
        lenient().when(invitationRepository.save(any(CompanyInvitation.class))).thenAnswer(i -> {
            CompanyInvitation inv = i.getArgument(0);
            inv.setId(1L);
            return inv;
        });
    }

    @Test
    @DisplayName("Create Invitation — Successful creation for Recruiter role")
    void testCreateInvitationSuccess() {
        InvitationResponse response = invitationService.createInvitation(100L, "recruiter@acme.com", CompanyRole.RECRUITER, inviter);

        assertNotNull(response);
        assertEquals("recruiter@acme.com", response.getEmail());
        assertEquals(CompanyRole.RECRUITER, response.getRole());
        verify(invitationRepository).findByCompanyAndEmailAndStatusForUpdate(
                100L, "recruiter@acme.com", InvitationStatus.PENDING);
        verify(invitationRepository, atLeastOnce()).save(any());
    }

    @Test
    @DisplayName("Create Invitation — Attempting to assign COMPANY_OWNER role via invitation fails")
    void testCreateInvitationOwnerForbidden() {
        assertThrows(BadRequestException.class, () -> {
            invitationService.createInvitation(100L, "newowner@acme.com", CompanyRole.COMPANY_OWNER, inviter);
        });
    }

    @Test
    void directAcceptanceRejectsOwnerRoleEvenForLegacyInvitation() {
        CompanyInvitation invitation = pendingInvitation("owner2@acme.com");
        invitation.setRole(CompanyRole.COMPANY_OWNER);
        when(invitationRepository.findByTokenForUpdate("invite-token")).thenReturn(Optional.of(invitation));

        assertThrows(BadRequestException.class,
                () -> invitationService.acceptInvitation("invite-token", "new-password", "Owner", "Two"));
        verify(userRepository, never()).save(any());
        verify(memberRepository, never()).save(any());
    }

    @Test
    @DisplayName("Create Invitation — Non-admin member cannot invite")
    void testNonAdminCannotInvite() {
        User recruiterUser = User.builder().id(20L).email("recruiter@acme.com").build();
        CompanyMember recruiterMember = CompanyMember.builder().company(company).user(recruiterUser).role(CompanyRole.RECRUITER).build();
        when(memberRepository.findByCompanyIdAndUserId(100L, 20L)).thenReturn(Optional.of(recruiterMember));

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> {
            invitationService.createInvitation(100L, "another@acme.com", CompanyRole.INTERVIEWER, recruiterUser);
        });
    }

    @Test
    @DisplayName("Existing account cannot be taken over with an invitation token and password")
    void existingAccountRequiresAuthenticatedIdentity() {
        User invitee = User.builder().id(20L).email("recruiter@acme.com")
                .password("stored-hash").role(Role.USER).active(true).build();
        CompanyInvitation invitation = pendingInvitation(invitee.getEmail());
        when(invitationRepository.findByTokenForUpdate("invite-token")).thenReturn(Optional.of(invitation));
        when(userRepository.findByEmail(invitee.getEmail())).thenReturn(Optional.of(invitee));

        assertThrows(UnauthorizedException.class, () -> invitationService.acceptInvitation(
                "invite-token", "attacker-supplied-password", null, null));
        assertEquals(InvitationStatus.PENDING, invitation.getStatus());
        verify(memberRepository, never()).save(any());
        verify(tokenProvider, never()).generateToken(any());
    }

    @Test
    @DisplayName("Existing account acceptance keeps global role and grants scoped membership")
    void existingAccountUsesAuthenticatedIdentityAndCompanyRole() {
        User invitee = User.builder().id(20L).email("recruiter@acme.com")
                .password("stored-hash").role(Role.USER).active(true).build();
        CompanyInvitation invitation = pendingInvitation(invitee.getEmail());
        CompanyMember member = CompanyMember.builder().company(company).user(invitee)
                .role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build();
        when(invitationRepository.findByTokenForUpdate("invite-token")).thenReturn(Optional.of(invitation));
        when(userRepository.findByEmail(invitee.getEmail())).thenReturn(Optional.of(invitee));
        when(memberRepository.save(any(CompanyMember.class))).thenReturn(member);
        when(memberRepository.findByUserId(invitee.getId())).thenReturn(List.of(member));
        when(tokenProvider.generateToken(any(Authentication.class))).thenReturn("issued-token");

        var result = invitationService.acceptInvitation("invite-token", null, null, null,
                UserPrincipal.create(invitee));

        assertEquals("issued-token", result.get("token"));
        assertEquals(InvitationStatus.ACCEPTED, invitation.getStatus());
        assertEquals(Role.USER, invitee.getRole());
        verify(userRepository, never()).save(invitee);
        verify(memberRepository).save(any(CompanyMember.class));
        ArgumentCaptor<Authentication> authentication = ArgumentCaptor.forClass(Authentication.class);
        verify(tokenProvider).generateToken(authentication.capture());
        UserPrincipal issuedPrincipal = (UserPrincipal) authentication.getValue().getPrincipal();
        assertEquals(Role.USER, issuedPrincipal.getRole());
        assertTrue(issuedPrincipal.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_RECRUITER".equals(authority.getAuthority())));
    }

    @Test
    void newInvitedAccountKeepsPlatformUserRoleAndGetsCompanyAuthority() {
        CompanyInvitation invitation = pendingInvitation("newadmin@acme.com");
        invitation.setRole(CompanyRole.COMPANY_ADMIN);
        when(invitationRepository.findByTokenForUpdate("invite-token")).thenReturn(Optional.of(invitation));
        when(passwordEncoder.encode("new-password")).thenReturn("encoded-password");
        when(userRepository.save(any(User.class))).thenAnswer(call -> {
            User saved = call.getArgument(0);
            saved.setId(20L);
            return saved;
        });
        when(memberRepository.save(any(CompanyMember.class))).thenAnswer(call -> call.getArgument(0));
        when(memberRepository.findByUserId(20L)).thenAnswer(call -> List.of(
                CompanyMember.builder().user(User.builder().id(20L).build()).company(company)
                        .role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build()));
        when(tokenProvider.generateToken(any(Authentication.class))).thenReturn("issued-token");

        var result = invitationService.acceptInvitation("invite-token", "new-password", "New", "Admin");

        assertEquals("issued-token", result.get("token"));
        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(savedUser.capture());
        assertEquals(Role.USER, savedUser.getValue().getRole());
        ArgumentCaptor<Authentication> issuedAuthentication = ArgumentCaptor.forClass(Authentication.class);
        verify(tokenProvider).generateToken(issuedAuthentication.capture());
        UserPrincipal principal = (UserPrincipal) issuedAuthentication.getValue().getPrincipal();
        assertEquals(Role.USER, principal.getRole());
        assertTrue(principal.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_COMPANY_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    @DisplayName("Accepted invitation cannot be revived by resend or revoke")
    void terminalInvitationStateIsPreserved() {
        CompanyInvitation invitation = pendingInvitation("recruiter@acme.com");
        invitation.setStatus(InvitationStatus.ACCEPTED);
        when(invitationRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(invitation));

        assertThrows(BadRequestException.class,
                () -> invitationService.resendInvitation(100L, 1L, inviter));
        assertThrows(BadRequestException.class,
                () -> invitationService.revokeInvitation(100L, 1L, inviter));
        assertEquals(InvitationStatus.ACCEPTED, invitation.getStatus());
        verify(invitationRepository, never()).save(invitation);
    }

    private CompanyInvitation pendingInvitation(String email) {
        return CompanyInvitation.builder().id(1L).company(company).email(email)
                .role(CompanyRole.RECRUITER).invitedBy(inviter).status(InvitationStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(1)).build();
    }
}
