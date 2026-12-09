package com.hyrrapp.modules.support.chat;

import com.hyrrapp.modules.support.chat.dto.CreateChatSessionRequest;
import com.hyrrapp.modules.support.chat.dto.ConvertChatToTicketRequest;
import com.hyrrapp.modules.support.chat.dto.ChatSessionStatus;
import com.hyrrapp.modules.support.chat.dto.SendChatMessageRequest;
import com.hyrrapp.modules.support.chat.persistence.entity.SupportChatMessageEntity;
import com.hyrrapp.modules.support.chat.persistence.entity.SupportChatSessionEntity;
import com.hyrrapp.modules.support.chat.persistence.repository.SupportChatMessageRepository;
import com.hyrrapp.modules.support.chat.persistence.repository.SupportChatSessionRepository;
import com.hyrrapp.modules.support.chat.service.impl.SupportChatServiceImpl;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.persistence.entity.SupportConversationEntity;
import com.hyrrapp.modules.support.conversation.persistence.entity.SupportMessageEntity;
import com.hyrrapp.modules.support.conversation.persistence.repository.SupportConversationRepository;
import com.hyrrapp.modules.support.conversation.persistence.repository.SupportMessageRepository;
import com.hyrrapp.modules.support.conversation.service.impl.SupportConversationServiceImpl;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@ContextConfiguration(classes = SupportChatPersistenceJpaTest.JpaTestApplication.class)
class SupportChatPersistenceJpaTest {
    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {SupportChatSessionEntity.class, SupportChatMessageEntity.class,
            SupportConversationEntity.class, SupportMessageEntity.class})
    @EnableJpaRepositories(basePackageClasses = {SupportChatSessionRepository.class, SupportChatMessageRepository.class,
            SupportConversationRepository.class, SupportMessageRepository.class})
    static class JpaTestApplication { }

    @Autowired private SupportChatSessionRepository sessionRepository;
    @Autowired private SupportChatMessageRepository messageRepository;
    @Autowired private SupportConversationRepository conversationRepository;
    @Autowired private SupportMessageRepository supportMessageRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;
    private SupportChatServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SupportChatServiceImpl(mock(SupportTicketService.class), mock(SupportConversationService.class),
                mock(TicketHistoryService.class), mock(AgentAvailabilityService.class), mock(SimpMessagingTemplate.class),
                sessionRepository, messageRepository);
    }

    @Test
    void sessionAndMessagesCanBeReloadedAndMessageRetriesAreIdempotent() {
        var created = service.createSession(CreateChatSessionRequest.builder().subject("Persistence check")
                .initialMessage("Please help").clientIdempotencyKey("create-retry-1").build(),
                51L, "customer@example.test", "Customer");
        var first = service.postMessage(created.getSessionId(), new SendChatMessageRequest("More details", "message-retry-1"),
                51L, "customer@example.test", "Customer", "ROLE_USER", "CUSTOMER");
        var replay = service.postMessage(created.getSessionId(), new SendChatMessageRequest("More details", "message-retry-1"),
                51L, "customer@example.test", "Customer", "ROLE_USER", "CUSTOMER");

        entityManager.flush();
        entityManager.clear();
        var reloaded = service.getSession(created.getSessionId(), 51L, false);
        var messages = service.getSessionMessages(created.getSessionId(), 0, 20, 51L, false);

        assertEquals(created.getSessionId(), reloaded.getSessionId());
        assertEquals(2, reloaded.getMessageCount());
        assertEquals(2, messages.size());
        assertNotNull(first.getMessageId());
        assertEquals(first.getMessageId(), replay.getMessageId());
        assertEquals(1, sessionRepository.count());
        assertEquals(2, messageRepository.count());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void failedTicketTranscriptImportRollsBackConversationWritesAndChatConversion() {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        SupportTicketService tickets = mock(SupportTicketService.class);
        TicketDto createdTicket = TicketDto.builder().id(901L).publicReference("HIRR-CHAT-ROLLBACK")
                .requesterUserId(52L).requesterEmail("rollback@example.test").requesterName("Rollback Customer")
                .subject("[Live Chat] Atomic conversion").companyId("GLOBAL").build();
        when(tickets.createTicket(any(CreateTicketRequest.class), eq(52L), eq("rollback@example.test"), anyString(), anyString()))
                .thenReturn(createdTicket);
        when(tickets.findTicketByReference("HIRR-CHAT-ROLLBACK")).thenReturn(Optional.of(createdTicket));

        var history = mock(TicketHistoryService.class);
        var realConversationService = new SupportConversationServiceImpl(new com.fasterxml.jackson.databind.ObjectMapper(),
                tickets, history, conversationRepository, supportMessageRepository);
        AtomicInteger imports = new AtomicInteger();
        SupportConversationService failingAfterSecondWrite = mock(SupportConversationService.class);
        when(failingAfterSecondWrite.postMessage(anyString(), any(CreateSupportMessageRequest.class), any(), any(), any(), any(), anyBoolean(), any()))
                .thenAnswer(invocation -> {
                    var persisted = realConversationService.postMessage(
                            invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2),
                            invocation.getArgument(3), invocation.getArgument(4), invocation.getArgument(5),
                            invocation.getArgument(6), invocation.getArgument(7));
                    if (imports.incrementAndGet() == 2) throw new IllegalStateException("simulated second transcript write failure");
                    return persisted;
                });
        SupportChatServiceImpl atomicChatService = new SupportChatServiceImpl(tickets, failingAfterSecondWrite, history,
                mock(AgentAvailabilityService.class), mock(SimpMessagingTemplate.class), sessionRepository, messageRepository);

        var session = transactions.execute(status -> atomicChatService.createSession(CreateChatSessionRequest.builder()
                .subject("Atomic conversion").initialMessage("First message").build(),
                52L, "rollback@example.test", "Rollback Customer"));
        transactions.execute(status -> atomicChatService.postMessage(session.getSessionId(),
                new SendChatMessageRequest("Second message", null), 52L, "rollback@example.test",
                "Rollback Customer", "ROLE_USER", "CUSTOMER"));

        assertThrows(IllegalStateException.class, () -> transactions.execute(status -> atomicChatService.convertChatToTicket(
                session.getSessionId(), new ConvertChatToTicketRequest(), 52L, "rollback@example.test",
                "Rollback Customer", "ROLE_USER", false)));

        assertEquals(ChatSessionStatus.QUEUED, atomicChatService.getSession(session.getSessionId(), 52L, false).getStatus());
        assertEquals(0, conversationRepository.count());
        assertEquals(0, supportMessageRepository.count());
    }
}
