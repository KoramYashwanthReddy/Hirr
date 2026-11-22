package com.hyrrapp.modules.support.chat;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.chat.dto.*;
import com.hyrrapp.modules.support.chat.service.impl.SupportChatServiceImpl;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SupportChatServiceTest {

    private SupportTicketService ticketService;
    private SupportConversationService conversationService;
    private TicketHistoryService ticketHistoryService;
    private AgentAvailabilityService agentAvailabilityService;
    private SimpMessagingTemplate messagingTemplate;
    private SupportChatServiceImpl chatService;

    @BeforeEach
    void setUp() {
        ticketService = Mockito.mock(SupportTicketService.class);
        conversationService = Mockito.mock(SupportConversationService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);
        agentAvailabilityService = Mockito.mock(AgentAvailabilityService.class);
        messagingTemplate = Mockito.mock(SimpMessagingTemplate.class);

        chatService = new SupportChatServiceImpl(
                ticketService,
                conversationService,
                ticketHistoryService,
                agentAvailabilityService,
                messagingTemplate
        );
    }

    @Test
    @DisplayName("Application startup does not inject catalog demo sessions into live chat")
    void doesNotExposeSeededDemoSession() {
        assertThrows(ResourceNotFoundException.class,
                () -> chatService.getSession("CHAT-9K2M4P7X", 2L, true));
    }

    @Test
    @DisplayName("AC-03: Authenticated customer creates a new chat session in QUEUED status")
    void testCreateSessionCreatesQueuedSession() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Need urgent help with KYC verification")
                .initialMessage("My passport upload fails with a format error.")
                .queueId("QUEUE-TECHNICAL-SUPPORT")
                .build();

        ChatSessionDto session = chatService.createSession(req, 10L, "kyc.user@hirrapp.com", "KYC User");

        assertNotNull(session);
        assertTrue(session.getSessionId().startsWith("CHAT-"));
        assertEquals(ChatSessionStatus.QUEUED, session.getStatus());
        assertEquals(10L, session.getCustomerId());
        assertEquals("Need urgent help with KYC verification", session.getSubject());
        assertEquals(1, session.getMessageCount());

        List<ChatMessageDto> messages = chatService.getSessionMessages(session.getSessionId(), 0, 10, 10L, false);
        assertEquals(1, messages.size());
        assertEquals("My passport upload fails with a format error.", messages.get(0).getContent());
        assertEquals("CUSTOMER", messages.get(0).getSenderType());
    }

    @Test
    @DisplayName("AC-04: Session acceptance transitions status from QUEUED to ACTIVE with concurrency protection")
    void testAcceptSessionConcurrency() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Billing refund question")
                .initialMessage("I was double billed for the pro plan.")
                .build();

        ChatSessionDto session = chatService.createSession(req, 20L, "billing.cust@corp.com", "Billing Cust");

        // Agent 1 accepts
        ChatSessionDto accepted = chatService.acceptSession(
                session.getSessionId(), 101L, "agent1@hirrapp.com", "Agent One", "ROLE_SUPPORT_AGENT");

        assertEquals(ChatSessionStatus.ACTIVE, accepted.getStatus());
        assertEquals(101L, accepted.getAssignedAgentId());
        assertEquals("agent1@hirrapp.com", accepted.getAssignedAgentEmail());

        // Agent 2 attempts to accept already-assigned session -> throws BadRequestException
        assertThrows(BadRequestException.class, () ->
                chatService.acceptSession(session.getSessionId(), 102L, "agent2@hirrapp.com", "Agent Two", "ROLE_SUPPORT_AGENT"));
    }

    @Test
    @DisplayName("AC-05: Real-time and REST messaging between customer and agent")
    void testPostMessageCustomerAndAgent() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("General support")
                .initialMessage("Can someone assist?")
                .build();

        ChatSessionDto session = chatService.createSession(req, 30L, "test30@user.com", "User Thirty");
        chatService.acceptSession(session.getSessionId(), 101L, "agent@hirrapp.com", "Agent Smith", "ROLE_SUPPORT_AGENT");

        // Agent replies
        ChatMessageDto agentMsg = chatService.postMessage(
                session.getSessionId(),
                new SendChatMessageRequest("Hello User, I can help you with that.", "idemp-ag-1"),
                101L, "agent@hirrapp.com", "Agent Smith", "ROLE_SUPPORT_AGENT", "AGENT"
        );

        assertNotNull(agentMsg);
        assertEquals("AGENT", agentMsg.getSenderType());

        // Customer responds
        ChatMessageDto custMsg = chatService.postMessage(
                session.getSessionId(),
                new SendChatMessageRequest("Thank you Agent Smith!", "idemp-cu-1"),
                30L, "test30@user.com", "User Thirty", "ROLE_USER", "CUSTOMER"
        );

        assertNotNull(custMsg);
        assertEquals("CUSTOMER", custMsg.getSenderType());

        List<ChatMessageDto> messages = chatService.getSessionMessages(session.getSessionId(), 0, 50, 30L, false);
        assertTrue(messages.size() >= 3);
    }

    @Test
    @DisplayName("AC-06: Message submission to an ENDED session is rejected")
    void testPostMessageTerminalSessionBlocked() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Quick check")
                .initialMessage("Is live chat working?")
                .build();

        ChatSessionDto session = chatService.createSession(req, 40L, "test40@user.com", "User Forty");
        chatService.endSession(session.getSessionId(), "CUSTOMER_ENDED", 40L, "ROLE_USER", false);

        assertThrows(BadRequestException.class, () ->
                chatService.postMessage(
                        session.getSessionId(),
                        new SendChatMessageRequest("Are you still there?", null),
                        40L, "test40@user.com", "User Forty", "ROLE_USER", "CUSTOMER"
                ));
    }

    @Test
    @DisplayName("AC-09: Anti-IDOR security enforces customer cannot view another customer's session")
    void testAntiIdorCustomerCannotAccessOtherSession() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Confidential billing inquiry")
                .initialMessage("Private financial details")
                .build();

        ChatSessionDto session = chatService.createSession(req, 50L, "user50@corp.com", "User Fifty");

        // Another customer (userId 99) attempts to get session
        assertThrows(AccessDeniedException.class, () ->
                chatService.getSession(session.getSessionId(), 99L, false));
    }

    @Test
    @DisplayName("Only the customer or assigned agent can read or subscribe to a session")
    void sessionAccessRequiresPersistedParticipantId() {
        ChatSessionDto session = chatService.createSession(CreateChatSessionRequest.builder()
                .subject("Private session")
                .initialMessage("Private message")
                .build(), 501L, "customer@example.test", "Customer");
        chatService.acceptSession(session.getSessionId(), 601L, "agent@example.test", "Agent", "ROLE_SUPPORT_AGENT");

        assertDoesNotThrow(() -> chatService.requireSessionParticipant(session.getSessionId(), 501L, false));
        assertDoesNotThrow(() -> chatService.requireSessionParticipant(session.getSessionId(), 601L, true));
        assertThrows(AccessDeniedException.class,
                () -> chatService.requireSessionParticipant(session.getSessionId(), 601L, false));
        assertThrows(AccessDeniedException.class,
                () -> chatService.requireSessionParticipant(session.getSessionId(), 777L, true));
        assertThrows(AccessDeniedException.class,
                () -> chatService.getSession(session.getSessionId(), 777L, true));
        assertThrows(AccessDeniedException.class, () -> chatService.postMessage(
                session.getSessionId(), new SendChatMessageRequest("Impersonated agent message", null),
                777L, "attacker@example.test", "Attacker", "ROLE_SUPPORT_AGENT", "AGENT"));
        assertThrows(AccessDeniedException.class, () -> chatService.transferSession(
                session.getSessionId(), TransferChatSessionRequest.builder().targetQueueId("QUEUE-OTHER").build(),
                777L, "ROLE_SUPPORT_AGENT"));
    }

    @Test
    @DisplayName("AC-12: Chat-to-ticket conversion creates canonical ticket and imports conversation history")
    void testConvertChatToTicketSuccess() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Bug in candidate application form")
                .initialMessage("Upload button does not respond on Safari.")
                .build();

        ChatSessionDto session = chatService.createSession(req, 60L, "user60@corp.com", "User Sixty");
        chatService.acceptSession(session.getSessionId(), 101L, "agent@hirrapp.com", "Agent Smith", "ROLE_SUPPORT_AGENT");

        chatService.postMessage(
                session.getSessionId(),
                new SendChatMessageRequest("We are investigating the Safari issue.", null),
                101L, "agent@hirrapp.com", "Agent Smith", "ROLE_SUPPORT_AGENT", "AGENT"
        );

        when(ticketService.createTicket(any(CreateTicketRequest.class), eq(60L), eq("user60@corp.com"), anyString(), anyString()))
                .thenReturn(TicketDto.builder()
                        .id(700L)
                        .publicReference("HIRR-7777AAAA")
                        .subject("[Live Chat] Bug in candidate application form")
                        .channel("LIVE_CHAT")
                        .status("OPEN")
                        .build());

        ConvertChatToTicketRequest convReq = ConvertChatToTicketRequest.builder()
                .priority("HIGH")
                .additionalNotes("Escalating to frontend team for Safari testing")
                .build();

        ChatToTicketResultDto result = chatService.convertChatToTicket(
                session.getSessionId(), convReq, 101L, "agent@hirrapp.com", "Agent Smith", "ROLE_SUPPORT_AGENT", true);

        assertNotNull(result);
        assertEquals("HIRR-7777AAAA", result.getTicketReference());
        assertEquals("CONVERTED_TO_TICKET", result.getStatus());
        assertFalse(result.isAlreadyConverted());
        assertTrue(result.getConversationMessagesImported() >= 2);

        // Verify conversationService received public messages
        verify(conversationService, atLeastOnce()).postMessage(
                eq("HIRR-7777AAAA"), any(CreateSupportMessageRequest.class), anyLong(), anyString(), anyString(), anyString(), anyBoolean(), any());

        // Verify session state updated
        ChatSessionDto updated = chatService.getSession(session.getSessionId(), 101L, true);
        assertEquals(ChatSessionStatus.CONVERTED_TO_TICKET, updated.getStatus());
        assertEquals("HIRR-7777AAAA", updated.getConvertedTicketReference());
    }

    @Test
    @DisplayName("AC-13: Repeated chat-to-ticket conversion request is idempotent and creates zero duplicate tickets")
    void testConvertChatToTicketIdempotent() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Idempotency test chat")
                .initialMessage("Initial message")
                .build();

        ChatSessionDto session = chatService.createSession(req, 70L, "user70@corp.com", "User Seventy");

        when(ticketService.createTicket(any(CreateTicketRequest.class), anyLong(), anyString(), anyString(), anyString()))
                .thenReturn(TicketDto.builder()
                        .id(800L)
                        .publicReference("HIRR-8888BBBB")
                        .subject("Idempotency test")
                        .channel("LIVE_CHAT")
                        .build());

        ConvertChatToTicketRequest convReq = ConvertChatToTicketRequest.builder()
                .clientIdempotencyKey("idemp-conv-001")
                .build();

        ChatToTicketResultDto r1 = chatService.convertChatToTicket(
                session.getSessionId(), convReq, 70L, "user70@corp.com", "User Seventy", "ROLE_USER", false);
        assertEquals("HIRR-8888BBBB", r1.getTicketReference());
        assertFalse(r1.isAlreadyConverted());

        // Second call with same idempotency key or on same session
        ChatToTicketResultDto r2 = chatService.convertChatToTicket(
                session.getSessionId(), convReq, 70L, "user70@corp.com", "User Seventy", "ROLE_USER", false);
        assertEquals("HIRR-8888BBBB", r2.getTicketReference());
        assertTrue(r2.isAlreadyConverted());

        // Verify ticketService only invoked once!
        verify(ticketService, times(1)).createTicket(any(), anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Failed transcript import aborts conversion instead of marking a partial ticket complete")
    void conversionFailureDoesNotMarkChatConverted() {
        ChatSessionDto session = chatService.createSession(CreateChatSessionRequest.builder()
                .subject("Conversion failure check")
                .initialMessage("Initial customer report")
                .build(), 71L, "user71@example.test", "User Seventy One");
        chatService.postMessage(session.getSessionId(), new SendChatMessageRequest("Additional details", null),
                71L, "user71@example.test", "User Seventy One", "ROLE_USER", "CUSTOMER");
        when(ticketService.createTicket(any(CreateTicketRequest.class), eq(71L), eq("user71@example.test"), anyString(), anyString()))
                .thenReturn(TicketDto.builder().id(801L).publicReference("HIRR-IMPORT-FAIL")
                        .subject("[Live Chat] Conversion failure check").build());
        when(conversationService.postMessage(anyString(), any(CreateSupportMessageRequest.class), anyLong(),
                anyString(), anyString(), anyString(), anyBoolean(), any()))
                .thenThrow(new IllegalStateException("simulated durable transcript write failure"));

        assertThrows(IllegalStateException.class, () -> chatService.convertChatToTicket(session.getSessionId(),
                new ConvertChatToTicketRequest(), 71L, "user71@example.test", "User Seventy One", "ROLE_USER", false));

        ChatSessionDto unchanged = chatService.getSession(session.getSessionId(), 71L, false);
        assertEquals(ChatSessionStatus.QUEUED, unchanged.getStatus());
        assertNull(unchanged.getConvertedTicketReference());
        verify(conversationService, times(1)).postMessage(anyString(), any(CreateSupportMessageRequest.class), anyLong(),
                anyString(), anyString(), anyString(), anyBoolean(), any());
    }

    @Test
    @DisplayName("AC-14: Quality Auditor is strictly prohibited from mutating chat sessions (Zero-Mutation Guard)")
    void testAuditorZeroMutationGuard() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Auditor test session")
                .initialMessage("Test message")
                .build();

        ChatSessionDto session = chatService.createSession(req, 80L, "user80@corp.com", "User Eighty");

        // Quality Auditor attempts to accept session
        assertThrows(AccessDeniedException.class, () ->
                chatService.acceptSession(session.getSessionId(), 505L, "auditor@hirrapp.com", "Auditor Jane", "ROLE_SUPPORT_QUALITY_AUDITOR"));

        // Quality Auditor attempts to post message
        assertThrows(AccessDeniedException.class, () ->
                chatService.postMessage(
                        session.getSessionId(),
                        new SendChatMessageRequest("Auditor note", null),
                        505L, "auditor@hirrapp.com", "Auditor Jane", "ROLE_SUPPORT_QUALITY_AUDITOR", "AGENT"
                ));

        // Quality Auditor attempts to convert chat to ticket
        assertThrows(AccessDeniedException.class, () ->
                chatService.convertChatToTicket(
                        session.getSessionId(),
                        new ConvertChatToTicketRequest(),
                        505L, "auditor@hirrapp.com", "Auditor Jane", "ROLE_SUPPORT_QUALITY_AUDITOR", true
                ));
    }

    @Test
    @DisplayName("AC-15: Transferring a chat session updates target queue and notifies participants")
    void testTransferSession() {
        CreateChatSessionRequest req = CreateChatSessionRequest.builder()
                .subject("Technical Escalation Required")
                .initialMessage("Database connection failure")
                .build();

        ChatSessionDto session = chatService.createSession(req, 90L, "user90@corp.com", "User Ninety");
        chatService.acceptSession(session.getSessionId(), 101L, "agent@hirrapp.com", "Agent Smith", "ROLE_SUPPORT_AGENT");

        TransferChatSessionRequest transferReq = TransferChatSessionRequest.builder()
                .targetQueueId("QUEUE-TECHNICAL-ESCALATION")
                .transferReason("Requires L3 DBA investigation")
                .build();

        ChatSessionDto transferred = chatService.transferSession(
                session.getSessionId(), transferReq, 101L, "ROLE_SUPPORT_AGENT");

        assertEquals("QUEUE-TECHNICAL-ESCALATION", transferred.getQueueId());
        assertEquals(ChatSessionStatus.QUEUED, transferred.getStatus());
    }

    @Test
    @DisplayName("Availability uses actual available agent capacity and the requested queue depth")
    void availabilityUsesLiveAgentAndQueueData() {
        for (long customerId = 1001; customerId <= 1003; customerId++) {
            chatService.createSession(CreateChatSessionRequest.builder().subject("Queue test")
                    .initialMessage("Need support").queueId("QUEUE-TECHNICAL-SUPPORT").build(),
                    customerId, "customer" + customerId + "@example.test", "Customer");
        }
        when(agentAvailabilityService.getAllAgentAvailabilities(null)).thenReturn(List.of(
                availability(1L, "AVAILABLE", 2),
                availability(2L, "AVAILABLE", 1),
                availability(3L, "BUSY", 5),
                availability(4L, "AVAILABLE", 0)));

        ChatAvailabilityDto availability = chatService.getAvailability("QUEUE-TECHNICAL-SUPPORT");

        assertTrue(availability.isAvailable());
        assertEquals(2, availability.getOnlineAgentsCount());
        assertEquals(3, availability.getQueuedSessionsCount());
        assertEquals(180, availability.getEstimatedWaitTimeSeconds());
    }

    @Test
    @DisplayName("Availability fails closed when no agents have usable capacity")
    void availabilityDoesNotInventOnlineAgents() {
        when(agentAvailabilityService.getAllAgentAvailabilities(null)).thenReturn(List.of(
                availability(3L, "BUSY", 5), availability(4L, "AVAILABLE", 0)));

        ChatAvailabilityDto availability = chatService.getAvailability("QUEUE-GENERAL-SUPPORT");

        assertFalse(availability.isAvailable());
        assertEquals(0, availability.getOnlineAgentsCount());
        assertEquals(0, availability.getEstimatedWaitTimeSeconds());
    }

    private AgentAvailabilityDto availability(Long userId, String status, int remainingCapacity) {
        return new AgentAvailabilityDto(userId, "Agent", "agent@example.test", "ROLE_SUPPORT_AGENT", "GLOBAL",
                status, "", 5, 5 - remainingCapacity, remainingCapacity, Instant.now(), userId, 1L);
    }
}

