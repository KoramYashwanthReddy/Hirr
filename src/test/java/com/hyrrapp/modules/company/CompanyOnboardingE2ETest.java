package com.hyrrapp.modules.company;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyOnboardingE2ETest {

    @Autowired
    private CompanyRegistrationService registrationService;

    @Autowired
    private CompanyApprovalService approvalService;

    @Autowired
    private CompanyInvitationService invitationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository memberRepository;

    @Autowired
    private CompanyVerificationRepository verificationRepository;

    @Autowired
    private CompanyInvitationRepository invitationRepository;

    @MockitoBean
    private CompanyRegistrationOtpService registrationOtpService;

    @MockitoBean
    private EmailCommunicationService emailService;

    @Test
    @DisplayName("Complete E2E Onboarding Scenario: Register Company -> Verification Engine -> Super Admin Review -> Approve -> Active Dashboard -> Invite Recruiter -> Accept -> Tenant Isolation")
    void testCompleteCompanyOnboardingE2E() {
        // Step 1: Register Company & Owner Account
        CompanyRegistrationRequest request = CompanyRegistrationRequest.builder()
                .firstName("Alice")
                .lastName("Smith")
                .workEmail("alice@nexus-corp.com")
                .phone("+1-555-0199")
                .password("SuperSecurePass123!")
                .termsAccepted(true)
                .legalName("Nexus Corporate Solutions LLC")
                .displayName("Nexus Corp")
                .website("https://nexus-corp.com")
                .industry("Technology & Software")
                .companySize("51-200 employees")
                .country("United States")
                .state("California")
                .city("San Francisco")
                .description("Enterprise AI recruitment and HR automation software provider.")
                .annualHiringVolume("51-200 hires/year")
                .expectedRecruiters(5)
                .expectedInterviewers(20)
                .verificationSessionToken(verifyRegistrationEmail("alice@nexus-corp.com"))
                .build();

        CompanyRegistrationResponse regResponse = registrationService.registerCompany(request);
        assertNotNull(regResponse);
        assertNotNull(regResponse.getCompanyId());
        assertEquals("Nexus Corporate Solutions LLC", regResponse.getCompanyName());

        Long companyId = regResponse.getCompanyId();

        // Step 2: Verify owner user and membership
        User owner = userRepository.findByEmail("alice@nexus-corp.com").orElse(null);
        assertNotNull(owner);
        assertEquals(Role.COMPANY_OWNER, owner.getRole());

        CompanyMember ownerMember = memberRepository.findByUserIdAndCompanyId(owner.getId(), companyId).orElse(null);
        assertNotNull(ownerMember);
        assertEquals(CompanyRole.COMPANY_OWNER, ownerMember.getRole());

        // Step 3: Verify company email token flow
        CompanyVerification verification = verificationRepository.findByCompanyId(companyId).orElseThrow();
        assertNotNull(verification.getEmailVerificationToken());
        registrationService.verifyEmailToken(verification.getEmailVerificationToken());

        CompanyVerification verifiedStatus = verificationRepository.findByCompanyId(companyId).orElseThrow();
        assertTrue(verifiedStatus.isEmailVerified());

        // Step 4: Super Admin Review Queue
        CompanyVerificationResponse adminQueueItem = registrationService.getVerificationStatus(companyId);
        assertNotNull(adminQueueItem);

        // Step 5: Super Admin Approves Company
        SuperAdminReviewActionRequest approveAction = SuperAdminReviewActionRequest.builder()
                .action("APPROVE")
                .internalNotes("Clean background check, verified domain match")
                .build();

        CompanyVerificationResponse approvedRes = approvalService.handleAdminReviewAction(companyId, approveAction, "superadmin@hyrrapp.com");
        assertEquals(VerificationStatus.APPROVED, approvedRes.getStatus());

        Company company = companyRepository.findById(companyId).orElseThrow();
        assertEquals("ACTIVE", company.getStatus());

        // Step 6: Owner Invites Recruiter
        InvitationResponse inviteRes = invitationService.createInvitation(companyId, "bob.recruiter@nexus-corp.com", CompanyRole.RECRUITER, owner);
        assertNotNull(inviteRes);
        assertNotNull(inviteRes.getToken());

        // Step 7: Recruiter Accepts Invitation
        Map<String, Object> acceptRes = invitationService.acceptInvitation(inviteRes.getToken(), "RecruiterPass123!", "Bob", "Recruiter");
        assertNotNull(acceptRes.get("token"));

        User recruiterUser = userRepository.findByEmail("bob.recruiter@nexus-corp.com").orElseThrow();
        CompanyMember recruiterMember = memberRepository.findByUserIdAndCompanyId(recruiterUser.getId(), companyId).orElseThrow();
        assertEquals(CompanyRole.RECRUITER, recruiterMember.getRole());

        // Step 8: Multi-Tenant Isolation Check (Recruiter cannot access Org B invitations)
        Long otherCompanyId = 99999L;
        assertThrows(AccessDeniedException.class, () -> {
            invitationService.getCompanyInvitations(otherCompanyId, recruiterUser);
        });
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
