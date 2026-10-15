package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyVerificationNotificationService;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.notification.entity.Notification;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationStatus;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class CompanyVerificationNotificationIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationPreferenceRepository preferenceRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private CompanyVerificationNotificationService verificationNotificationService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User companyOwner;
    private User reviewer;
    private User otherUser;
    private Company company;
    private CompanyVerificationCase vCase;
    private String ownerToken;
    private String otherUserToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        companyOwner = userRepository.save(User.builder()
                .firstName("John")
                .lastName("Owner")
                .name("John Owner")
                .email("owner-" + suffix + "@testcorp.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        reviewer = userRepository.save(User.builder()
                .firstName("Sarah")
                .lastName("Compliance")
                .name("Sarah Compliance")
                .email("reviewer-" + suffix + "@compliance.hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        otherUser = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Stranger")
                .name("Bob Stranger")
                .email("other-" + suffix + "@external.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        company = companyRepository.save(Company.builder()
                .name("Acme Global " + suffix)
                .domain("acme-" + suffix + ".com")
                .status("PENDING")
                .verification("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(companyOwner)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        vCase = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-NOTIF-" + suffix)
                .company(company)
                .ownerUser(companyOwner)
                .assignedReviewer(reviewer)
                .currentStage(VerificationStageType.COMPANY_INFORMATION)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .createdAt(LocalDateTime.now())
                .build());

        ownerToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyOwner));
        otherUserToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(otherUser));
    }

    @Test
    @DisplayName("A1: Application submitted event dispatches in-app notification and email to owner")
    void testApplicationSubmitted_DispatchesNotificationAndEmail() {
        verificationNotificationService.notifyApplicationSubmitted(vCase, "BUSINESS_REGISTRATION", companyOwner);

        List<Notification> ownerNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .toList();

        assertThat(ownerNotifs).isNotEmpty();
        Notification submittedNotif = ownerNotifs.stream()
                .filter(n -> n.getType() == NotificationType.VERIFICATION_STAGE_SUBMITTED)
                .findFirst().orElse(null);
        assertThat(submittedNotif).isNotNull();
        assertThat(submittedNotif.getTitle()).contains("Verification stage submitted");
        assertThat(submittedNotif.getMessage()).contains("BUSINESS_REGISTRATION");
        assertThat(submittedNotif.getStatus()).isEqualTo(NotificationStatus.UNREAD);

        List<EmailMessage> queuedEmails = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .toList();
        assertThat(queuedEmails).isNotEmpty();
        EmailMessage email = queuedEmails.stream()
                .filter(e -> e.getEmailType() == EmailType.VERIFICATION_SUBMITTED)
                .findFirst().orElse(null);
        assertThat(email).isNotNull();
        assertThat(email.getSubject()).contains("Verification stage submitted");
    }

    @Test
    @DisplayName("A2: Changes requested event dispatches action-required notification and email")
    void testChangesRequested_DispatchesActionRequiredNotification() {
        verificationNotificationService.notifyChangesRequested(vCase, "DOCUMENT_VERIFICATION", "Document is blurred and unreadable", "Upload a high-resolution scan", 999L, reviewer);

        List<Notification> ownerNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.CORRECTION_REQUEST_CREATED)
                .toList();

        assertThat(ownerNotifs).isNotEmpty();
        Notification notif = ownerNotifs.get(0);
        assertThat(notif.getMessage()).contains("Upload a high-resolution scan");

        List<EmailMessage> queuedEmails = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .filter(e -> e.getEmailType() == EmailType.COMPANY_VERIFICATION_ACTION_REQUIRED)
                .toList();
        assertThat(queuedEmails).isNotEmpty();
        assertThat(queuedEmails.get(0).getSubject()).containsIgnoringCase("Action Required");
    }

    @Test
    @DisplayName("A3: Resubmitted event notifies assigned reviewer and company owner")
    void testResubmitted_NotifiesReviewerAndOwner() {
        verificationNotificationService.notifyApplicationResubmitted(vCase, "DOCUMENT_VERIFICATION", "Uploaded scanned cert", companyOwner);

        List<Notification> reviewerNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(reviewer.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_RESUBMITTED)
                .toList();
        assertThat(reviewerNotifs).isNotEmpty();
        assertThat(reviewerNotifs.get(0).getMessage()).contains("Corrections have been submitted");
    }

    @Test
    @DisplayName("A4: Approved event notifies company owner with verification confirmation")
    void testApproved_NotifiesOwner() {
        verificationNotificationService.notifyApplicationApproved(vCase, reviewer);

        List<Notification> ownerNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.COMPANY_APPROVED)
                .toList();

        assertThat(ownerNotifs).isNotEmpty();
        assertThat(ownerNotifs.get(0).getTitle()).contains("Verified");

        List<EmailMessage> queuedEmails = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .filter(e -> e.getEmailType() == EmailType.COMPANY_APPROVED)
                .toList();
        assertThat(queuedEmails).isNotEmpty();
    }

    @Test
    @DisplayName("A5: Rejected event notifies owner with public decision reason without internal notes leak")
    void testRejected_NotifiesOwnerWithoutInternalNotesLeak() {
        String publicReason = "Business registration could not be verified with official state registry.";
        verificationNotificationService.notifyApplicationRejected(vCase, publicReason, reviewer);

        List<Notification> ownerNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.COMPANY_VERIFICATION_REJECTED)
                .toList();

        assertThat(ownerNotifs).isNotEmpty();
        assertThat(ownerNotifs.get(0).getMessage()).contains(publicReason);
        assertThat(ownerNotifs.get(0).getMessage()).doesNotContain("CONFIDENTIAL_INTERNAL_RISK_FLAG");

        List<EmailMessage> queuedEmails = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .filter(e -> e.getEmailType() == EmailType.COMPANY_REJECTED)
                .toList();
        assertThat(queuedEmails).isNotEmpty();
        assertThat(queuedEmails.get(0).getRenderedBody()).doesNotContain("CONFIDENTIAL_INTERNAL_RISK_FLAG");
    }

    @Test
    @DisplayName("A6: Reviewer assigned and reassigned events notify target reviewer")
    void testReviewerAssignedAndReassigned_NotifiesTarget() {
        // Initial assignment
        verificationNotificationService.notifyReviewerAssigned(vCase, reviewer, null, reviewer);

        List<Notification> assignedNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(reviewer.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_CASE_ASSIGNED)
                .toList();
        assertThat(assignedNotifs).isNotEmpty();

        // Reassignment
        User newReviewer = userRepository.save(User.builder()
                .firstName("Alex")
                .lastName("Auditor")
                .name("Alex Auditor")
                .email("alex-" + UUID.randomUUID().toString().substring(0, 8) + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        verificationNotificationService.notifyReviewerAssigned(vCase, newReviewer, reviewer, reviewer);
        List<Notification> reassignedNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(newReviewer.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_REVIEWER_REASSIGNED)
                .toList();
        assertThat(reassignedNotifs).isNotEmpty();
    }

    @Test
    @DisplayName("A7: SLA approaching and overdue events dispatch alerts")
    void testSlaDeadlines_NotifiesReviewer() {
        LocalDateTime deadline = LocalDateTime.now().plusHours(4);
        verificationNotificationService.notifyDeadlineApproaching(vCase, deadline, 4);

        List<Notification> slaNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(reviewer.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_SLA_WARNING)
                .toList();
        assertThat(slaNotifs).isNotEmpty();

        verificationNotificationService.notifyCaseOverdue(vCase, deadline.minusHours(5), 1);
        List<Notification> overdueNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(reviewer.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_SLA_BREACHED)
                .toList();
        assertThat(overdueNotifs).isNotEmpty();
    }

    @Test
    @DisplayName("B1: Idempotency prevents duplicate in-app and email records during re-dispatch")
    void testIdempotency_PreventsDuplicates() {
        verificationNotificationService.notifyApplicationSubmitted(vCase, "COMPANY_INFORMATION", companyOwner);
        long count1 = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_STAGE_SUBMITTED)
                .count();
        long emailCount1 = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .filter(e -> e.getEmailType() == EmailType.VERIFICATION_SUBMITTED)
                .count();

        // Second invocation with identical parameters
        verificationNotificationService.notifyApplicationSubmitted(vCase, "COMPANY_INFORMATION", companyOwner);
        long count2 = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_STAGE_SUBMITTED)
                .count();
        long emailCount2 = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .filter(e -> e.getEmailType() == EmailType.VERIFICATION_SUBMITTED)
                .count();

        assertThat(count2).isEqualTo(count1);
        assertThat(emailCount2).isEqualTo(emailCount1);
    }

    @Test
    @DisplayName("C1: Disabling verification notifications in preferences suppresses in-app and email")
    void testNotificationPreferences_VerificationNotificationsDisabled() {
        NotificationPreference pref = preferenceRepository.findByUserId(companyOwner.getId())
                .orElseGet(() -> NotificationPreference.builder().user(companyOwner).build());
        pref.setVerificationNotificationsEnabled(false);
        preferenceRepository.save(pref);

        verificationNotificationService.notifyApplicationApproved(vCase, reviewer);

        long afterOwnerNotifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.COMPANY_APPROVED)
                .count();
        long afterOwnerEmails = emailMessageRepository.findAll().stream()
                .filter(e -> e.getRecipientEmail().equalsIgnoreCase(companyOwner.getEmail()))
                .filter(e -> e.getEmailType() == EmailType.COMPANY_APPROVED)
                .count();

        assertThat(afterOwnerNotifs).isEqualTo(0);
        assertThat(afterOwnerEmails).isEqualTo(0);

        // Reset preference
        pref.setVerificationNotificationsEnabled(true);
        preferenceRepository.save(pref);
    }

    @Test
    @DisplayName("D1: Tenant isolation - User A cannot read or mark as read User B's notifications")
    void testTenantIsolation_CannotReadOtherUserNotifications() throws Exception {
        verificationNotificationService.notifyApplicationSubmitted(vCase, "FINAL_REVIEW", companyOwner);

        Notification ownerNotif = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .findFirst().orElseThrow();

        // 1. Owner can read their notification
        mockMvc.perform(get("/api/notifications/" + ownerNotif.getId())
                        .header("Authorization", ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(ownerNotif.getId()));

        // 2. Stranger gets 404 or 403 trying to read Owner's notification
        mockMvc.perform(get("/api/notifications/" + ownerNotif.getId())
                        .header("Authorization", otherUserToken))
                .andExpect(status().isNotFound());

        // 3. Stranger gets 404 or 403 trying to mark Owner's notification as read
        mockMvc.perform(patch("/api/notifications/" + ownerNotif.getId() + "/read")
                        .header("Authorization", otherUserToken))
                .andExpect(status().isNotFound());

        // 4. Owner can mark as read
        mockMvc.perform(patch("/api/notifications/" + ownerNotif.getId() + "/read")
                        .header("Authorization", ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("READ"));
    }

    @Test
    @DisplayName("E1: Template variables are safely escaped to prevent HTML injection")
    void testTemplateVariableSafety_HtmlEscaped() {
        String xssSuffix = UUID.randomUUID().toString().substring(0, 8);
        Company maliciousCompany = companyRepository.save(Company.builder()
                .name("<script>alert('pwned')</script>")
                .domain("xss-" + xssSuffix + ".com")
                .status("PENDING")
                .verification("UNDER_REVIEW")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(maliciousCompany)
                .user(companyOwner)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        CompanyVerificationCase xssCase = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-XSS-" + xssSuffix)
                .company(maliciousCompany)
                .ownerUser(companyOwner)
                .assignedReviewer(reviewer)
                .currentStage(VerificationStageType.DOCUMENT_VERIFICATION)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .createdAt(LocalDateTime.now())
                .build());

        verificationNotificationService.notifyReviewStarted(xssCase, "DOCUMENT_VERIFICATION", reviewer);

        List<Notification> notifs = notificationRepository.findAll().stream()
                .filter(n -> n.getUser() != null && n.getUser().getId().equals(companyOwner.getId()))
                .filter(n -> n.getType() == NotificationType.VERIFICATION_STARTED)
                .toList();

        assertThat(notifs).isNotEmpty();
        assertThat(notifs.get(0).getMessage()).doesNotContain("<script>");
        assertThat(notifs.get(0).getMessage()).contains("&lt;script&gt;");
    }
}
