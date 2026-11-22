package com.hyrrapp.modules.support.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.email.dto.*;
import com.hyrrapp.modules.support.email.service.impl.SupportEmailChannelServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.TicketLifecycleMutationService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SupportEmailChannelServiceTest {

    private ObjectMapper objectMapper;
    private SupportTicketService ticketService;
    private SupportConversationService conversationService;
    private TicketHistoryService ticketHistoryService;
    private TicketLifecycleMutationService ticketLifecycleMutationService;
    private EmailCommunicationService emailCommunicationService;
    private SupportEmailChannelServiceImpl emailChannelService;

    private TicketDto existingTicket;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ticketService = Mockito.mock(SupportTicketService.class);
        conversationService = Mockito.mock(SupportConversationService.class);
        ticketHistoryService = Mockito.mock(TicketHistoryService.class);
        ticketLifecycleMutationService = Mockito.mock(TicketLifecycleMutationService.class);
        emailCommunicationService = Mockito.mock(EmailCommunicationService.class);
        when(emailCommunicationService.sendEmail(any(SendEmailRequest.class))).thenAnswer(invocation -> {
            SendEmailRequest request = invocation.getArgument(0);
            return EmailResponse.builder().id(77L).recipientEmail(request.getRecipientEmail())
                    .recipientName(request.getRecipientName()).subject(request.getSubject())
                    .emailType(request.getEmailType()).status(EmailStatus.QUEUED).attemptCount(0)
                    .idempotencyKey(request.getIdempotencyKey()).createdAt(java.time.LocalDateTime.now()).build();
        });

        emailChannelService = new SupportEmailChannelServiceImpl(
                objectMapper,
                ticketService,
                conversationService,
                ticketHistoryService,
                ticketLifecycleMutationService,
                emailCommunicationService
        );
        emailChannelService.init();

        existingTicket = TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-7K4P9X2M")
                .requesterUserId(4L)
                .requesterEmail("agent.triage@hyrrapp.com")
                .requesterName("Alex Mercer")
                .companyId("COMP-ACME-CORP")
                .subject("Cannot modify company billing signatory")
                .description("Step-up challenge timeout")
                .status("OPEN")
                .priority("HIGH")
                .channel("EMAIL")
                .build();

        when(ticketService.findTicketByReference("HIRR-7K4P9X2M")).thenReturn(Optional.of(existingTicket));
    }

    @Test
    @DisplayName("AC-01: Inbound email without correlation token creates a new ticket")
    void testInboundEmailCreatesNewTicket() {
        when(ticketService.createTicket(any(CreateTicketRequest.class), anyLong(), anyString(), anyString(), anyString()))
                .thenReturn(TicketDto.builder()
                        .id(10L)
                        .publicReference("HIRR-ABC12345")
                        .requesterEmail("new.client@corp.com")
                        .subject("New onboarding issue")
                        .channel("EMAIL")
                        .status("OPEN")
                        .build());

        InboundEmailRequest request = InboundEmailRequest.builder()
                .messageId("<msg-new-001@corp.com>")
                .senderEmail("new.client@corp.com")
                .senderName("New Client")
                .recipientEmail("support@hirrapp.com")
                .subject("New onboarding issue")
                .bodyText("We cannot finish company verification step 2.")
                .providerEventId("evt-001")
                .build();

        InboundEmailResultDto result = emailChannelService.processInboundEmail(request);

        assertNotNull(result);
        assertEquals("CREATED_NEW_TICKET", result.getStatus());
        assertTrue(result.isNewTicket());
        assertEquals("HIRR-ABC12345", result.getTicketReference());
        verify(ticketService, times(1)).createTicket(any(CreateTicketRequest.class), anyLong(), eq("new.client@corp.com"), anyString(), anyString());
    }

    @Test
    @DisplayName("AC-02: Inbound email with tokenized recipient address correlates to existing ticket")
    void testInboundEmailCorrelatesViaRecipientAddressToken() {
        InboundEmailRequest request = InboundEmailRequest.builder()
                .messageId("<msg-reply-002@client.com>")
                .senderEmail("agent.triage@hyrrapp.com")
                .senderName("Alex Mercer")
                .recipientEmail("support+HIRR-7K4P9X2M@hirrapp.com")
                .subject("Customer reply with updated documents")
                .bodyText("Attached is the requested corporate certificate.")
                .providerEventId("evt-002")
                .build();

        InboundEmailResultDto result = emailChannelService.processInboundEmail(request);

        assertNotNull(result);
        assertEquals("CORRELATED_TO_EXISTING_TICKET", result.getStatus());
        assertFalse(result.isNewTicket());
        assertEquals("HIRR-7K4P9X2M", result.getTicketReference());
        assertEquals("RECIPIENT_ADDRESS_TOKEN", result.getCorrelationStrategy());
        verify(conversationService, times(1)).postMessage(eq("HIRR-7K4P9X2M"), any(), anyLong(), eq("agent.triage@hyrrapp.com"), anyString(), anyString(), eq(false), any());
    }

    @Test
    @DisplayName("AC-03: Inbound email with In-Reply-To header correlates to existing ticket")
    void testInboundEmailCorrelatesViaInReplyToHeader() {
        InboundEmailRequest request = InboundEmailRequest.builder()
                .messageId("<msg-reply-003@client.com>")
                .senderEmail("agent.triage@hyrrapp.com")
                .recipientEmail("support@hirrapp.com")
                .inReplyTo("<hirr.HIRR-7K4P9X2M.msg001@mail.hirrapp.com>")
                .subject("Re: Status update")
                .bodyText("Got it, thank you for the clarification.")
                .providerEventId("evt-003")
                .build();

        InboundEmailResultDto result = emailChannelService.processInboundEmail(request);

        assertNotNull(result);
        assertEquals("CORRELATED_TO_EXISTING_TICKET", result.getStatus());
        assertEquals("HIRR-7K4P9X2M", result.getTicketReference());
        verify(conversationService, times(1)).postMessage(eq("HIRR-7K4P9X2M"), any(), anyLong(), anyString(), anyString(), anyString(), eq(false), any());
    }

    @Test
    @DisplayName("AC-04: Inbound email with subject reference correlates as fallback")
    void testInboundEmailCorrelatesViaSubjectFallback() {
        InboundEmailRequest request = InboundEmailRequest.builder()
                .messageId("<msg-reply-004@client.com>")
                .senderEmail("agent.triage@hyrrapp.com")
                .recipientEmail("support@hirrapp.com")
                .subject("Re: [HIRR-7K4P9X2M] Verification failed again")
                .bodyText("Please check again.")
                .providerEventId("evt-004")
                .build();

        InboundEmailResultDto result = emailChannelService.processInboundEmail(request);

        assertNotNull(result);
        assertEquals("CORRELATED_TO_EXISTING_TICKET", result.getStatus());
        assertEquals("HIRR-7K4P9X2M", result.getTicketReference());
        assertEquals("SUBJECT_PATTERN_FALLBACK", result.getCorrelationStrategy());
    }

    @Test
    @DisplayName("AC-05: Duplicate inbound email with same Message-ID returns DUPLICATE_IGNORED")
    void testInboundDuplicateMessageIdIsIgnored() {
        InboundEmailRequest req1 = InboundEmailRequest.builder()
                .messageId("<unique-msg-999@domain.com>")
                .senderEmail("agent.triage@hyrrapp.com")
                .recipientEmail("support+HIRR-7K4P9X2M@hirrapp.com")
                .subject("First delivery")
                .bodyText("Body content")
                .providerEventId("evt-dup-1")
                .build();

        InboundEmailResultDto r1 = emailChannelService.processInboundEmail(req1);
        assertEquals("CORRELATED_TO_EXISTING_TICKET", r1.getStatus());

        // Re-send same messageId
        InboundEmailRequest req2 = InboundEmailRequest.builder()
                .messageId("<unique-msg-999@domain.com>")
                .senderEmail("agent.triage@hyrrapp.com")
                .recipientEmail("support+HIRR-7K4P9X2M@hirrapp.com")
                .subject("First delivery retry")
                .bodyText("Body content")
                .providerEventId("evt-dup-2")
                .build();

        InboundEmailResultDto r2 = emailChannelService.processInboundEmail(req2);
        assertEquals("DUPLICATE_IGNORED", r2.getStatus());
        assertFalse(r2.isNewTicket());

        // Verify conversationService only received one post
        verify(conversationService, times(1)).postMessage(anyString(), any(), anyLong(), anyString(), anyString(), anyString(), anyBoolean(), any());
    }

    @Test
    @DisplayName("AC-06: Outbound public reply is durably queued with retry-safe idempotency")
    void testOutboundDispatchQueuesDurableEmail() {
        SupportMessageDto publicMessage = new SupportMessageDto(
                50L,
                "MSG-50",
                "CONV-1",
                "HIRR-7K4P9X2M",
                101L,
                "agent@hyrrapp.com",
                "Agent Smith",
                "ROLE_SUPPORT_AGENT",
                "AGENT",
                "We have verified your documents and approved the signatory.",
                "PUBLIC",
                "COMP-ACME-CORP",
                false,
                null,
                "idemp-50",
                Instant.now(),
                Instant.now(),
                1L
        );

        EmailDeliveryRecordDto delivery = emailChannelService.dispatchOutboundTicketReply("HIRR-7K4P9X2M", publicMessage);

        assertNotNull(delivery);
        assertEquals("HIRR-7K4P9X2M", delivery.getTicketReference());
        assertEquals("QUEUED", delivery.getStatus());
        assertEquals("EMAIL-77", delivery.getId());
        assertNull(delivery.getMessageId(), "Provider message ID is unavailable until SMTP accepts the queued email");
        assertTrue(delivery.getSubject().contains("[HIRR-7K4P9X2M]"));
        assertEquals("agent.triage@hyrrapp.com", delivery.getRecipientEmail());
        var requestCaptor = org.mockito.ArgumentCaptor.forClass(SendEmailRequest.class);
        verify(emailCommunicationService).sendEmail(requestCaptor.capture());
        assertEquals("SUPPORT_TICKET_REPLY", requestCaptor.getValue().getRelatedResourceType());
        assertEquals(1L, requestCaptor.getValue().getRelatedResourceId());
        assertEquals("support-reply:HIRR-7K4P9X2M:MSG-50", requestCaptor.getValue().getIdempotencyKey());
        assertEquals(publicMessage.getContent(), requestCaptor.getValue().getTemplateVariables().get("message"));
    }

    @Test
    @DisplayName("AC-07: SECURITY INVARIANT - Internal staff notes are strictly blocked from outbound email dispatch")
    void testStrictLeakagePreventionInternalNotesBlockedFromEmail() {
        SupportMessageDto internalNote = new SupportMessageDto(
                51L,
                "NOTE-51",
                "CONV-1",
                "HIRR-7K4P9X2M",
                101L,
                "agent@hyrrapp.com",
                "Agent Smith",
                "ROLE_SUPPORT_AGENT",
                "AGENT",
                "Internal diagnostic: customer database record has pending KYC lock.",
                "INTERNAL_ONLY",
                "COMP-ACME-CORP",
                false,
                null,
                "idemp-51",
                Instant.now(),
                Instant.now(),
                1L
        );

        SecurityException ex = assertThrows(SecurityException.class, () ->
                emailChannelService.dispatchOutboundTicketReply("HIRR-7K4P9X2M", internalNote));

        assertTrue(ex.getMessage().contains("Internal notes are strictly prohibited"));
    }

    @Test
    @DisplayName("AC-08: Delivery status webhook updates delivery state and retry availability")
    void testDeliveryStatusWebhookUpdatesState() {
        EmailDeliveryStatusWebhookRequest failReq = EmailDeliveryStatusWebhookRequest.builder()
                .providerEventId("prov-evt-fail-1")
                .deliveryId("DELV-1001")
                .status("FAILED")
                .reason("SMTP 550 Mailbox unavailable")
                .build();

        EmailDeliveryRecordDto updated = emailChannelService.updateDeliveryStatus(failReq);

        assertNotNull(updated);
        assertEquals("FAILED", updated.getStatus());
        assertTrue(updated.isRetryPermitted());
        assertEquals("SMTP 550 Mailbox unavailable", updated.getFailureReason());

        EmailDeliveryStatusWebhookRequest deliverReq = EmailDeliveryStatusWebhookRequest.builder()
                .providerEventId("prov-evt-del-1")
                .deliveryId("DELV-1001")
                .status("DELIVERED")
                .build();

        EmailDeliveryRecordDto delivered = emailChannelService.updateDeliveryStatus(deliverReq);
        assertEquals("DELIVERED", delivered.getStatus());
        assertFalse(delivered.isRetryPermitted());
    }

    @Test
    @DisplayName("AC-09: Authorized agent can retry failed email delivery")
    void testRetryEmailDeliveryAuthorizedAgent() {
        when(emailCommunicationService.retryFailedEmailForResource(77L, "SUPPORT_TICKET_REPLY", 1L))
                .thenReturn(EmailResponse.builder().id(77L).recipientEmail(existingTicket.getRequesterEmail())
                        .recipientName(existingTicket.getRequesterName()).subject("Support reply")
                        .emailType(com.hyrrapp.modules.email.entity.EmailType.GENERAL)
                        .status(EmailStatus.QUEUED).attemptCount(3)
                        .createdAt(java.time.LocalDateTime.now()).build());
        EmailDeliveryRecordDto retried = emailChannelService.retryEmailDelivery(
                "HIRR-7K4P9X2M",
                "EMAIL-77",
                101L,
                "ROLE_SUPPORT_AGENT"
        );

        assertNotNull(retried);
        assertEquals("QUEUED", retried.getStatus());
        assertEquals(3, retried.getAttemptCount());
        verify(emailCommunicationService).retryFailedEmailForResource(77L, "SUPPORT_TICKET_REPLY", 1L);
        assertNull(retried.getFailureReason());
    }

    @Test
    @DisplayName("AC-10: Quality auditor is strictly blocked from retrying email delivery (Zero-Mutation Guard)")
    void testRetryEmailDeliveryAuditorDenied() {
        AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                emailChannelService.retryEmailDelivery(
                        "HIRR-9B2N5V8K",
                        "DELV-1003",
                        505L,
                        "ROLE_SUPPORT_QUALITY_AUDITOR"
                ));

        assertTrue(ex.getMessage().contains("Auditor zero-mutation guard"));
    }
}

