package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.persistence.entity.SupportTicketEntity;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketAuditRepository;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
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

import java.time.Instant;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DataJpaTest(properties = "spring.data.jpa.repositories.bootstrap-mode=lazy")
@ContextConfiguration(classes = SupportTicketRequesterQueryJpaTest.JpaTestApplication.class)
class SupportTicketRequesterQueryJpaTest {
    @SpringBootConfiguration
    @TestComponent
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = SupportTicketEntity.class)
    @EnableJpaRepositories(basePackageClasses = SupportTicketRepository.class)
    static class JpaTestApplication {}

    @Autowired private SupportTicketRepository ticketRepository;
    private SupportTicketServiceImpl ticketService;

    @BeforeEach
    void setUp() {
        ticketService = new SupportTicketServiceImpl(null, null, null, null);
        ticketService.setPersistenceRepositories(ticketRepository, mock(SupportTicketAuditRepository.class));
        Instant createdAt = Instant.parse("2026-11-01T00:00:00Z");
        for (int i = 0; i < 105; i++) {
            SupportTicketEntity ticket = new SupportTicketEntity();
            ticket.setPublicReference(String.format(Locale.ROOT, "PORTAL-%04d", i));
            ticket.setRequesterUserId(6060L);
            ticket.setRequesterEmail("portal@example.test");
            ticket.setCompanyId("COMP-PORTAL");
            ticket.setSubject("Portal support ticket " + i);
            ticket.setDescription("Searchable description for portal ticket " + i);
            ticket.setCategoryName("Technical Support");
            ticket.setPriority("NORMAL");
            ticket.setStatus("OPEN");
            ticket.setChannel("WEB_PORTAL");
            ticket.setCreatedAt(createdAt.plusSeconds(i));
            ticket.setUpdatedAt(createdAt.plusSeconds(i));
            ticketRepository.save(ticket);
        }
        ticketRepository.flush();
    }

    @Test
    void requesterQueriesApplyFiltersBeforePagingAndAggregateAcrossAllRows() {
        TicketPageResponse<?> firstPage = ticketService.searchRequesterTickets(6060L, "COMP-PORTAL", "OPEN",
                "Technical", "NORMAL", null, null, "Portal support", "updatedAt", false, 0, 500);
        var metrics = ticketService.getRequesterTicketMetrics(6060L, "COMP-PORTAL");

        assertThat(firstPage.getItems()).hasSize(100);
        assertThat(firstPage.getTotalElements()).isEqualTo(105);
        assertThat(firstPage.getSize()).isEqualTo(100);
        assertThat(firstPage.isHasNext()).isTrue();
        assertThat(metrics.totalTickets()).isEqualTo(105);
        assertThat(metrics.openTickets()).isEqualTo(105);
        assertThat(ticketService.getRequesterCompanyIds(6060L)).containsExactly("COMP-PORTAL");

        TicketPageResponse<?> secondPage = ticketService.searchRequesterTickets(6060L, "COMP-PORTAL", "OPEN",
                "Technical", "NORMAL", null, null, "Portal support", "updatedAt", false, 1, 100);
        assertThat(secondPage.getItems()).hasSize(5);
        assertThat(secondPage.isHasNext()).isFalse();
    }
}
