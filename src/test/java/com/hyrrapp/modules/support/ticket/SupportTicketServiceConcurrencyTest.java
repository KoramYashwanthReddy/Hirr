package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest;
import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketAuditRepository;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import com.hyrrapp.modules.support.ticket.service.SupportTicketAuditWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SupportTicketServiceConcurrencyTest {

    private SupportTicketRepository ticketRepository;
    private SupportTicketAuditRepository auditRepository;
    private SupportTicketEntity persistedTicket;
    private SupportTicketServiceImpl ticketService;

    @BeforeEach
    void setUp() {
        ticketRepository = mock(SupportTicketRepository.class);
        auditRepository = mock(SupportTicketAuditRepository.class);
        persistedTicket = new SupportTicketEntity();
        persistedTicket.setId(42L);
        persistedTicket.setPublicReference("HIRR-CONCUR1");
        persistedTicket.setRequesterUserId(7L);
        persistedTicket.setRequesterEmail("requester@example.test");
        persistedTicket.setSubject("Concurrent ticket update");
        persistedTicket.setDescription("A ticket used to verify serialized status updates.");
        persistedTicket.setStatus("OPEN");
        persistedTicket.setPriority("NORMAL");
        persistedTicket.setChannel("WEB_PORTAL");
        persistedTicket.setCreatedAt(Instant.parse("2026-11-20T00:00:00Z"));
        persistedTicket.setUpdatedAt(Instant.parse("2026-11-20T00:00:00Z"));
        persistedTicket.setVersion(0L);

        when(ticketRepository.findByPublicReferenceForUpdate("HIRR-CONCUR1"))
                .thenAnswer(invocation -> Optional.of(persistedTicket));
        when(ticketRepository.findById(42L)).thenAnswer(invocation -> Optional.of(persistedTicket));
        when(ticketRepository.saveAndFlush(any(SupportTicketEntity.class))).thenAnswer(invocation -> {
            SupportTicketEntity entity = invocation.getArgument(0);
            entity.setVersion(entity.getVersion() + 1);
            return entity;
        });

        SupportAuthorizationService authorizationService = mock(SupportAuthorizationService.class);
        when(authorizationService.hasPermission(anyLong(), eq("support.ticket.update"))).thenReturn(true);
        ticketService = new SupportTicketServiceImpl(authorizationService, null, null, null);
        ticketService.setPersistenceRepositories(ticketRepository, auditRepository);
        ticketService.setSupportTicketAuditWriter(mock(SupportTicketAuditWriter.class));
    }

    @Test
    void serializesStatusChangesAndRejectsAStaleWriter() {
        TicketTransitionRequest first = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS").expectedCurrentStatus("OPEN").expectedVersion(0L).build();

        var result = ticketService.transitionTicketStatus("HIRR-CONCUR1", first, 9L,
                "agent@example.test", true, "192.0.2.10");

        assertThat(result.getVersion()).isEqualTo(1L);
        assertThat(persistedTicket.getStatus()).isEqualTo("IN_PROGRESS");
        verify(ticketRepository).findByPublicReferenceForUpdate(eq("HIRR-CONCUR1"));
        verify(ticketRepository, times(1)).saveAndFlush(any(SupportTicketEntity.class));

        TicketTransitionRequest stale = TicketTransitionRequest.builder()
                .targetStatus("RESOLVED").expectedCurrentStatus("OPEN").expectedVersion(0L).build();
        assertThatThrownBy(() -> ticketService.transitionTicketStatus("HIRR-CONCUR1", stale, 10L,
                "another-agent@example.test", true, "192.0.2.11"))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(persistedTicket.getStatus()).isEqualTo("IN_PROGRESS");
        verify(ticketRepository, times(2)).findByPublicReferenceForUpdate("HIRR-CONCUR1");
        verify(ticketRepository, times(1)).saveAndFlush(any(SupportTicketEntity.class));
    }
}
