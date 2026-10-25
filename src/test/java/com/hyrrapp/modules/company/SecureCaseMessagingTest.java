package com.hyrrapp.modules.company;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 20: Secure Case-Based Messaging & Conversation History Test Suite")
public class SecureCaseMessagingTest {

    @Autowired
    private VerificationCommunicationService communicationService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private VerificationConversationRepository conversationRepository;

    @Autowired
    private VerificationMessageRepository messageRepository;

    @Autowired
    private VerificationAuditEventRepository auditEventRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerA;
    private User adminA;
    private User recruiterA;
    private User ownerB;
    private User complianceReviewer;
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;
    private CompanyVerificationCase caseB;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder()
                .firstName("MsgOwnerA").lastName("Enterprise").name("MsgOwner Enterprise")
                .email("msg-owner-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("MsgAdminA").lastName("Enterprise").name("MsgAdmin Enterprise")
                .email("msg-admin-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        recruiterA = userRepository.save(User.builder()
                .firstName("MsgRecruiterA").lastName("Enterprise").name("MsgRecruiter Enterprise")
                .email("msg-recruiter-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.RECRUITER).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("MsgOwnerB").lastName("Foreign").name("MsgOwner Foreign")
                .email("msg-owner-b-" + UUID.randomUUID() + "@corp-b.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Sarah").lastName("Reviewer").name("Sarah Reviewer")
                .email("msg-reviewer-" + UUID.randomUUID() + "@hirrapp.internal")
                .password("hash").role(Role.SUPER_ADMIN).active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("VerifTech Systems")
                .legalRegisteredName("VerifTech Systems Private Limited")
                .businessRegistrationNo("U72200DL2021PTC998877")
                .taxIdEin("AAAAV9988A")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("veriftech.io")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(adminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(recruiterA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyB = companyRepository.save(Company.builder()
                .name("Global Freight Corp")
                .legalRegisteredName("Global Freight Logistics Limited")
                .businessRegistrationNo("U60200MH2020PTC112233")
                .taxIdEin("BBBGF1122B")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("globalfreight.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M20-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .assignedReviewer(complianceReviewer)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.TAX_IDENTIFICATION).build());
        workflowEngine.initializeDefaultStages(caseA);

        caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M20-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.TAX_IDENTIFICATION).build());
        workflowEngine.initializeDefaultStages(caseB);
    }

    @Test
    @DisplayName("Create conversation: links case, company, topic, initial message and audit log")
    public void testCreateConversation_SuccessAndAssociation() {
        CreateConversationRequest request = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .topic("Clarification on Corporate PAN Certificate")
                .initialMessage("We have re-verified the GST/PAN record on the government portal.")
                .messageType("CLARIFICATION_REQUEST")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), request, ownerA.getEmail()
        );

        assertNotNull(conv);
        assertNotNull(conv.getId());
        assertEquals(caseA.getId(), conv.getCaseId());
        assertEquals(caseA.getCaseNumber(), conv.getCaseNumber());
        assertEquals(companyA.getId(), conv.getCompanyId());
        assertEquals("Clarification on Corporate PAN Certificate", conv.getTopic());
        assertEquals("ACTIVE", conv.getStatus());

        // Verify initial message
        PageResponse<VerificationMessageResponse> messages = communicationService.getConversationMessages(
                companyA.getId(), conv.getId(), ownerA.getEmail(), PageRequest.of(0, 10)
        );
        assertEquals(1, messages.getContent().size());
        VerificationMessageResponse firstMsg = messages.getContent().get(0);
        assertEquals("We have re-verified the GST/PAN record on the government portal.", firstMsg.getContent());
        assertEquals("COMPANY_USER", firstMsg.getSenderRole());
        assertTrue(Boolean.TRUE.equals(firstMsg.getIsMine()));

        // Verify audit event
        List<VerificationAuditEvent> events = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        boolean hasAudit = events.stream()
                .anyMatch(e -> "CONVERSATION_CREATED".equals(e.getAction()) && ownerA.getEmail().equals(e.getActorEmail()));
        assertTrue(hasAudit, "CONVERSATION_CREATED audit event must be logged");
    }

    @Test
    @DisplayName("Participant authorization: Admin can participate; unauthorized user is rejected")
    public void testParticipantAuthorization_AdminAllowed_RecruiterRejected() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .stageType(VerificationStageType.BUSINESS_REGISTRATION)
                .topic("Registration Document Questions")
                .initialMessage("Admin asking about registration document.")
                .build();

        // Company admin is authorized
        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, adminA.getEmail()
        );
        assertNotNull(conv);

        // Recruiter (without verification access) must be rejected
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> {
            communicationService.sendMessage(
                    companyA.getId(), conv.getId(),
                    SendVerificationMessageRequest.builder().content("Unauthorized message").build(),
                    recruiterA.getEmail()
            );
        });
    }

    @Test
    @DisplayName("Tenant boundary enforcement: Cross-company access is strictly denied")
    public void testTenantBoundaryEnforcement_CrossCompanyRejected() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .topic("Company A Confidential Thread")
                .initialMessage("Internal company A verification data.")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        // User from Company B attempts to access Company A's conversation
        assertThrows(UnauthorizedException.class, () -> {
            communicationService.getConversation(companyA.getId(), conv.getId(), ownerB.getEmail());
        });

        // User from Company B attempts to send message to Company A's conversation
        assertThrows(UnauthorizedException.class, () -> {
            communicationService.sendMessage(
                    companyA.getId(), conv.getId(),
                    SendVerificationMessageRequest.builder().content("Infiltrating Company A").build(),
                    ownerB.getEmail()
            );
        });
    }

    @Test
    @DisplayName("Content validation: Blank messages and messages exceeding 4000 chars are rejected")
    public void testContentValidation_BlankAndLengthLimits() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .topic("Validation Limits Thread")
                .initialMessage("Initial valid message.")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        // Blank content rejected
        assertThrows(BadRequestException.class, () -> {
            communicationService.sendMessage(
                    companyA.getId(), conv.getId(),
                    SendVerificationMessageRequest.builder().content("    ").build(),
                    ownerA.getEmail()
            );
        });

        // Length exceeding 4000 characters rejected
        String longContent = "A".repeat(4001);
        assertThrows(BadRequestException.class, () -> {
            communicationService.sendMessage(
                    companyA.getId(), conv.getId(),
                    SendVerificationMessageRequest.builder().content(longContent).build(),
                    ownerA.getEmail()
            );
        });
    }

    @Test
    @DisplayName("Reviewer identity masking: Company users see 'Hirr Compliance Team'; Staff sees reviewer name")
    public void testReviewerIdentityMasking_CompanyVsStaff() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .topic("Reviewer Identity Masking Test")
                .initialMessage("Company inquiry regarding compliance.")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        // Reviewer responds
        communicationService.sendMessage(
                companyA.getId(), conv.getId(),
                SendVerificationMessageRequest.builder()
                        .content("This is an official response from compliance reviewer Sarah.")
                        .build(),
                complianceReviewer.getEmail()
        );

        // Company user retrieves messages -> Reviewer identity MUST be masked
        PageResponse<VerificationMessageResponse> companyView = communicationService.getConversationMessages(
                companyA.getId(), conv.getId(), ownerA.getEmail(), PageRequest.of(0, 10)
        );
        VerificationMessageResponse reviewerMsgForCompany = companyView.getContent().stream()
                .filter(m -> "COMPLIANCE_REVIEWER".equals(m.getSenderRole()))
                .findFirst()
                .orElseThrow();
        assertEquals("Hirr Compliance Team", reviewerMsgForCompany.getSenderDisplayName());
        assertFalse(reviewerMsgForCompany.getSenderDisplayName().contains("Sarah"));

        // Staff user retrieves messages -> Reviewer identity is visible to staff
        PageResponse<VerificationMessageResponse> staffView = communicationService.getConversationMessages(
                companyA.getId(), conv.getId(), complianceReviewer.getEmail(), PageRequest.of(0, 10)
        );
        VerificationMessageResponse reviewerMsgForStaff = staffView.getContent().stream()
                .filter(m -> "COMPLIANCE_REVIEWER".equals(m.getSenderRole()))
                .findFirst()
                .orElseThrow();
        assertEquals("Sarah Reviewer", reviewerMsgForStaff.getSenderDisplayName());

        // Participants endpoint check
        List<ConversationParticipantResponse> companyParticipants = communicationService.getConversationParticipants(
                companyA.getId(), conv.getId(), ownerA.getEmail()
        );
        ConversationParticipantResponse reviewerPart = companyParticipants.stream()
                .filter(ConversationParticipantResponse::isAssignedReviewer)
                .findFirst()
                .orElseThrow();
        assertEquals("Hirr Compliance Team", reviewerPart.getDisplayName());
        assertNull(reviewerPart.getEmail(), "Reviewer email must be hidden from company users");
        assertNull(reviewerPart.getUserId(), "Reviewer userId must be hidden from company users");
    }

    @Test
    @DisplayName("Private reviewer notes: Internal notes are hidden from company users but visible to staff")
    public void testPrivateReviewerNotesIsolation() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .topic("Internal Note Privacy Check")
                .initialMessage("Initial public message from company.")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        // Reviewer posts private internal note
        communicationService.sendMessage(
                companyA.getId(), conv.getId(),
                SendVerificationMessageRequest.builder()
                        .content("CONFIDENTIAL: Risk score flagged high, pending secondary check.")
                        .isInternalOnly(true)
                        .build(),
                complianceReviewer.getEmail()
        );

        // Reviewer also posts public message
        communicationService.sendMessage(
                companyA.getId(), conv.getId(),
                SendVerificationMessageRequest.builder()
                        .content("Public response to company.")
                        .isInternalOnly(false)
                        .build(),
                complianceReviewer.getEmail()
        );

        // Company user retrieves messages -> MUST NOT see internal note
        PageResponse<VerificationMessageResponse> companyMsgs = communicationService.getConversationMessages(
                companyA.getId(), conv.getId(), ownerA.getEmail(), PageRequest.of(0, 20)
        );
        assertEquals(2, companyMsgs.getContent().size());
        boolean hasInternalNote = companyMsgs.getContent().stream()
                .anyMatch(m -> m.getContent().contains("CONFIDENTIAL") || Boolean.TRUE.equals(m.getIsInternalOnly()));
        assertFalse(hasInternalNote, "Company user must never see internal reviewer notes");

        // Staff user retrieves messages -> MUST see all 3 messages
        PageResponse<VerificationMessageResponse> staffMsgs = communicationService.getConversationMessages(
                companyA.getId(), conv.getId(), complianceReviewer.getEmail(), PageRequest.of(0, 20)
        );
        assertEquals(3, staffMsgs.getContent().size());
    }

    @Test
    @DisplayName("Unread count scoping and mark-as-read tracking with audit trail")
    public void testUnreadCountAndMarkAsRead() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .topic("Unread Count Tracking")
                .initialMessage("Hello compliance team.")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        // Owner sent the initial message, so owner unread should be 0
        long unreadBefore = communicationService.getUnreadMessageCount(companyA.getId(), ownerA.getEmail());
        assertEquals(0, unreadBefore);

        // Reviewer posts a message
        communicationService.sendMessage(
                companyA.getId(), conv.getId(),
                SendVerificationMessageRequest.builder()
                        .content("Please check requested documentation.")
                        .build(),
                complianceReviewer.getEmail()
        );

        // Owner unread count must now be 1
        long unreadAfterMsg = communicationService.getUnreadMessageCount(companyA.getId(), ownerA.getEmail());
        assertEquals(1, unreadAfterMsg);

        // Owner marks conversation as read
        communicationService.markConversationAsRead(companyA.getId(), conv.getId(), ownerA.getEmail());

        // Unread count drops back to 0
        long unreadAfterRead = communicationService.getUnreadMessageCount(companyA.getId(), ownerA.getEmail());
        assertEquals(0, unreadAfterRead);

        // Verify MESSAGES_READ audit event
        List<VerificationAuditEvent> events = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        boolean hasReadAudit = events.stream()
                .anyMatch(e -> "MESSAGES_READ".equals(e.getAction()) && ownerA.getEmail().equals(e.getActorEmail()));
        assertTrue(hasReadAudit, "MESSAGES_READ audit event must be logged");
    }

    @Test
    @DisplayName("Thread deduplication: Reuses existing active conversation for same stage / topic")
    public void testThreadDeduplication() {
        CreateConversationRequest req1 = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .topic("Tax Identification Thread")
                .initialMessage("First tax message.")
                .build();

        VerificationConversationResponse conv1 = communicationService.createConversation(
                companyA.getId(), req1, ownerA.getEmail()
        );

        // Second request with same topic on active case
        CreateConversationRequest req2 = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .topic("Tax Identification Thread")
                .initialMessage("Second tax message appended.")
                .build();

        VerificationConversationResponse conv2 = communicationService.createConversation(
                companyA.getId(), req2, ownerA.getEmail()
        );

        // Deduplication: IDs must match
        assertEquals(conv1.getId(), conv2.getId(), "Thread must be reused and not duplicated");

        // Message count in that thread must be 2
        PageResponse<VerificationMessageResponse> messages = communicationService.getConversationMessages(
                companyA.getId(), conv1.getId(), ownerA.getEmail(), PageRequest.of(0, 10)
        );
        assertEquals(2, messages.getContent().size());
    }

    @Test
    @DisplayName("Message soft-delete: Only compliance admin can delete; masked and audited")
    public void testMessageSoftDelete_AdminOnlyWithAudit() {
        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .topic("Soft Delete Test")
                .initialMessage("Sensitive info that should be removed.")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        PageResponse<VerificationMessageResponse> messages = communicationService.getConversationMessages(
                companyA.getId(), conv.getId(), ownerA.getEmail(), PageRequest.of(0, 10)
        );
        Long messageId = messages.getContent().get(0).getId();

        // Company owner cannot delete message
        assertThrows(UnauthorizedException.class, () -> {
            communicationService.deleteMessage(companyA.getId(), conv.getId(), messageId, ownerA.getEmail());
        });

        // Compliance admin can delete message
        communicationService.deleteMessage(companyA.getId(), conv.getId(), messageId, complianceReviewer.getEmail());

        VerificationMessage deletedMsg = messageRepository.findById(messageId).orElseThrow();
        assertTrue(deletedMsg.getIsDeleted());
        assertEquals("[This message has been removed by compliance administrator]", deletedMsg.getContent());
        assertEquals(complianceReviewer.getEmail(), deletedMsg.getDeletedByEmail());
        assertNotNull(deletedMsg.getDeletedAt());

        // Verify audit event
        List<VerificationAuditEvent> events = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseA.getId());
        boolean hasDeleteAudit = events.stream()
                .anyMatch(e -> "MESSAGE_DELETED".equals(e.getAction()) && complianceReviewer.getEmail().equals(e.getActorEmail()));
        assertTrue(hasDeleteAudit, "MESSAGE_DELETED audit event must be logged");
    }

    @Test
    @DisplayName("No verification side effects: Messaging does not auto-approve stages or resolve corrections")
    public void testNoVerificationSideEffects() {
        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseA.getId(), VerificationStageType.TAX_IDENTIFICATION)
                .orElseThrow();
        VerificationStageStatus initialStageStatus = stage.getStatus();
        VerificationCaseStatus initialCaseStatus = caseA.getStatus();

        CreateConversationRequest req = CreateConversationRequest.builder()
                .caseId(caseA.getId())
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .topic("Side Effect Test")
                .initialMessage("Can you approve our PAN?")
                .build();

        VerificationConversationResponse conv = communicationService.createConversation(
                companyA.getId(), req, ownerA.getEmail()
        );

        communicationService.sendMessage(
                companyA.getId(), conv.getId(),
                SendVerificationMessageRequest.builder()
                        .content("Acknowledging receipt. Still in review.")
                        .build(),
                complianceReviewer.getEmail()
        );

        // Verification case and stage statuses must be strictly unchanged
        CompanyVerificationCase refreshedCase = caseRepository.findById(caseA.getId()).orElseThrow();
        VerificationStage refreshedStage = stageRepository.findById(stage.getId()).orElseThrow();

        assertEquals(initialCaseStatus, refreshedCase.getStatus(), "Case status must not change due to messaging");
        assertEquals(initialStageStatus, refreshedStage.getStatus(), "Stage status must not change due to messaging");
    }
}
