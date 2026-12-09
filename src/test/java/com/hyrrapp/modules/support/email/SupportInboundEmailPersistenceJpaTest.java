package com.hyrrapp.modules.support.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.email.dto.InboundEmailRequest;
import com.hyrrapp.modules.support.email.persistence.entity.SupportInboundEmailEventEntity;
import com.hyrrapp.modules.support.email.persistence.repository.SupportInboundEmailEventRepository;
import com.hyrrapp.modules.support.email.service.impl.SupportEmailChannelServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.TicketLifecycleMutationService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest
@ContextConfiguration(classes = SupportInboundEmailPersistenceJpaTest.JpaTestApplication.class)
class SupportInboundEmailPersistenceJpaTest {
    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = SupportInboundEmailEventEntity.class)
    @EnableJpaRepositories(basePackageClasses = SupportInboundEmailEventRepository.class)
    static class JpaTestApplication { }

    @Autowired private SupportInboundEmailEventRepository eventRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void duplicateMessageAndProviderEventsStayBlockedAfterServiceRecreation() {
        SupportTicketService tickets = mock(SupportTicketService.class);
        SupportConversationService conversations = mock(SupportConversationService.class);
        TicketHistoryService history = mock(TicketHistoryService.class);
        TicketLifecycleMutationService lifecycle = mock(TicketLifecycleMutationService.class);
        EmailCommunicationService email = mock(EmailCommunicationService.class);
        PostgresIdempotentInsert insert = mock(PostgresIdempotentInsert.class);
        TicketDto ticket = TicketDto.builder().id(991L).publicReference("HIRR-1X9C4V3B")
                .requesterUserId(81L).requesterEmail("customer@example.test").requesterName("Test Customer")
                .companyId("COMP-TEST").status("OPEN").subject("Inbound email").build();
        when(tickets.findTicketByReference("HIRR-1X9C4V3B")).thenReturn(Optional.of(ticket));
        when(conversations.postMessage(anyString(), any(), any(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(new SupportMessageDto(1L, "MSG-INBOUND-1", "CONV-HIRR-1X9C4V3B", "HIRR-1X9C4V3B",
                        81L, "customer@example.test", "Test Customer", "ROLE_USER", "CUSTOMER",
                        "Please help", "PUBLIC", "COMP-TEST", false, null, null,
                        Instant.now(), Instant.now(), 1L));
        when(insert.supportInboundEmail(any())).thenReturn(
                new PostgresIdempotentInsert.InsertResult(false, java.util.OptionalLong.empty()));

        SupportEmailChannelServiceImpl firstInstance = new SupportEmailChannelServiceImpl(new ObjectMapper(), tickets,
                conversations, history, lifecycle, email, eventRepository, insert);
        InboundEmailRequest firstRequest = InboundEmailRequest.builder().messageId("<durable-1@sender.test>")
                .providerEventId("provider-event-1").senderEmail("customer@example.test").senderName("Test Customer")
                .recipientEmail("support+HIRR-1X9C4V3B@hirrapp.com").subject("Re: account help")
                .bodyText("Please help with my account").receivedAt(Instant.parse("2026-11-21T01:00:00Z")).build();

        assertEquals("CORRELATED_TO_EXISTING_TICKET", firstInstance.processInboundEmail(firstRequest).getStatus());
        entityManager.flush();
        entityManager.clear();

        SupportEmailChannelServiceImpl restartedInstance = new SupportEmailChannelServiceImpl(new ObjectMapper(), tickets,
                conversations, history, lifecycle, email, eventRepository, insert);
        assertEquals("DUPLICATE_IGNORED", restartedInstance.processInboundEmail(firstRequest).getStatus());
        InboundEmailRequest replayWithDifferentMessageId = InboundEmailRequest.builder()
                .messageId("<durable-2@sender.test>").providerEventId("provider-event-1")
                .senderEmail("customer@example.test").recipientEmail("support@hirrapp.com")
                .subject("Retry").bodyText("Same provider event").build();
        assertEquals("DUPLICATE_IGNORED", restartedInstance.processInboundEmail(replayWithDifferentMessageId).getStatus());

        assertEquals(1, eventRepository.count());
        verify(conversations, times(1)).postMessage(eq("HIRR-1X9C4V3B"), any(), any(), any(), any(), any(), anyBoolean(), any());
        assertEquals("HIRR-1X9C4V3B", restartedInstance.correlateTicketReference(InboundEmailRequest.builder()
                .messageId("<future-reply@sender.test>").inReplyTo("<durable-1@sender.test>")
                .subject("Reply").build()));
        assertEquals("<durable-1@sender.test>", restartedInstance.getThreadCorrelation("HIRR-1X9C4V3B")
                .getLastInboundMessageId());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedReplyIngestionRollsBackTheIdempotencyClaimForSafeProviderRetry() {
        SupportTicketService tickets = mock(SupportTicketService.class);
        SupportConversationService conversations = mock(SupportConversationService.class);
        when(tickets.findTicketByReference("HIRR-1X9C4V3B")).thenReturn(Optional.of(TicketDto.builder()
                .id(992L).publicReference("HIRR-1X9C4V3B").requesterUserId(81L)
                .requesterEmail("customer@example.test").companyId("COMP-TEST").status("OPEN").build()));
        when(conversations.postMessage(anyString(), any(), any(), any(), any(), any(), anyBoolean(), any()))
                .thenThrow(new IllegalStateException("simulated conversation persistence failure"));
        PostgresIdempotentInsert insert = mock(PostgresIdempotentInsert.class);
        when(insert.supportInboundEmail(any())).thenReturn(
                new PostgresIdempotentInsert.InsertResult(false, java.util.OptionalLong.empty()));
        SupportEmailChannelServiceImpl service = new SupportEmailChannelServiceImpl(new ObjectMapper(), tickets,
                conversations, mock(TicketHistoryService.class), mock(TicketLifecycleMutationService.class),
                mock(EmailCommunicationService.class), eventRepository, insert);
        InboundEmailRequest request = InboundEmailRequest.builder().messageId("<rollback@sender.test>")
                .providerEventId("provider-rollback").senderEmail("customer@example.test")
                .recipientEmail("support+HIRR-1X9C4V3B@hirrapp.com").subject("Reply")
                .bodyText("Retry me safely").build();
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);

        assertThrows(IllegalStateException.class,
                () -> transactions.executeWithoutResult(status -> service.processInboundEmail(request)));

        assertEquals(0, eventRepository.count());
    }
}
