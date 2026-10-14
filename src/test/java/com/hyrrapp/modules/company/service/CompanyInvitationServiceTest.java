package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.company.dto.InvitationResponse;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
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

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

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
    private CompanyOnboardingRepository onboardingRepository;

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
    @DisplayName("Create Invitation — Non-admin member cannot invite")
    void testNonAdminCannotInvite() {
        User recruiterUser = User.builder().id(20L).email("recruiter@acme.com").build();
        CompanyMember recruiterMember = CompanyMember.builder().company(company).user(recruiterUser).role(CompanyRole.RECRUITER).build();
        when(memberRepository.findByCompanyIdAndUserId(100L, 20L)).thenReturn(Optional.of(recruiterMember));

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> {
            invitationService.createInvitation(100L, "another@acme.com", CompanyRole.INTERVIEWER, recruiterUser);
        });
    }
}
