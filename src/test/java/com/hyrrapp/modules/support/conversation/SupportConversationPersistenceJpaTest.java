package com.hyrrapp.modules.support.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.persistence.entity.SupportConversationEntity;
import com.hyrrapp.modules.support.conversation.persistence.entity.SupportMessageEntity;
import com.hyrrapp.modules.support.conversation.persistence.repository.SupportConversationRepository;
import com.hyrrapp.modules.support.conversation.persistence.repository.SupportMessageRepository;
import com.hyrrapp.modules.support.conversation.service.impl.SupportConversationServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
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
import org.springframework.test.context.ContextConfiguration;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DataJpaTest
@ContextConfiguration(classes = SupportConversationPersistenceJpaTest.JpaTestApplication.class)
class SupportConversationPersistenceJpaTest {
    private static final String TICKET_REF = "HIRR-CONV-DB-01";

    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = {SupportConversationEntity.class, SupportMessageEntity.class})
    @EnableJpaRepositories(basePackageClasses = {SupportConversationRepository.class, SupportMessageRepository.class})
    static class JpaTestApplication { }

    @Autowired private SupportConversationRepository conversationRepository;
    @Autowired private SupportMessageRepository messageRepository;
    @Autowired private EntityManager entityManager;
    private SupportTicketService ticketService;
    private SupportConversationServiceImpl service;

    @BeforeEach
    void setUp() {
        ticketService = mock(SupportTicketService.class);
        when(ticketService.findTicketByReference(anyString())).thenReturn(Optional.of(TicketDto.builder()
                .id(91L).publicReference(TICKET_REF).requesterUserId(91L).requesterEmail("customer@example.test")
                .requesterName("Customer").companyId("GLOBAL").subject("Conversation persistence").build()));
        service = newService();
    }

    @Test
    void conversationMessagesAndIdempotencySurvivePersistenceContextReload() {
        var first = service.postMessage(TICKET_REF,
                new CreateSupportMessageRequest("Transcript stays with the ticket", "chat-import-01"),
                91L, "customer@example.test", "Customer", "ROLE_USER", false, "GLOBAL");
        var replay = service.postMessage(TICKET_REF,
                new CreateSupportMessageRequest("Transcript stays with the ticket", "chat-import-01"),
                91L, "customer@example.test", "Customer", "ROLE_USER", false, "GLOBAL");
        entityManager.flush();
        entityManager.clear();

        SupportConversationServiceImpl restarted = newService();
        var transcript = restarted.getConversationMessages(TICKET_REF, 0, 20,
                91L, "customer@example.test", false, "GLOBAL");
        var conversation = restarted.getConversationByReference(TICKET_REF, 91L,
                "customer@example.test", false, "GLOBAL");

        assertEquals(first.getMessageId(), replay.getMessageId());
        assertEquals(1, transcript.getTotalElements());
        assertEquals(first.getContent(), transcript.getMessages().getFirst().getContent());
        assertEquals(1, conversation.getMessageCount());
        assertEquals(1, conversationRepository.count());
        assertEquals(1, messageRepository.count());
        assertTrue(transcript.getMessages().getFirst().getMessageId().startsWith("MSG-"));
    }

    private SupportConversationServiceImpl newService() {
        return new SupportConversationServiceImpl(new ObjectMapper(), ticketService, mock(TicketHistoryService.class),
                conversationRepository, messageRepository);
    }
}
