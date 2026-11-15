package com.hyrrapp.modules.support.customer;

import com.hyrrapp.modules.support.customer.dto.*;
import com.hyrrapp.modules.support.customer.service.CustomerSupportPortalService;
import com.hyrrapp.modules.support.customer.service.impl.CustomerSupportPortalServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerSupportPortalServiceTest {

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private TicketHistoryService ticketHistoryService;

    @InjectMocks
    private CustomerSupportPortalServiceImpl customerSupportPortalService;

    private TicketDto ticket1;
    private TicketDto ticket2;
    private TicketDto ticket3;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(customerSupportPortalService, "ticketHistoryService", ticketHistoryService);

        ticket1 = TicketDto.builder()
                .id(101L)
                .publicReference("HIRR-TEST01")
                .subject("Resume vector issue")
                .description("Parser issue description")
                .categoryName("Technical")
                .subcategoryName("Parser")
                .priority("HIGH")
                .severity("SEV3")
                .status("OPEN")
                .companyId(null)
                .createdAt(Instant.parse("2026-11-13T10:00:00Z"))
                .updatedAt(Instant.parse("2026-11-13T10:00:00Z"))
                .build();

        ticket2 = TicketDto.builder()
                .id(102L)
                .publicReference("HIRR-TEST02")
                .subject("Need candidate confirmation")
                .description("Awaiting customer response")
                .categoryName("Account")
                .subcategoryName("Verification")
                .priority("URGENT")
                .severity("SEV2")
                .status("WAITING_FOR_CUSTOMER")
                .waitingReason("Please provide a screenshot of the error")
                .companyId("COMP-ACME")
                .createdAt(Instant.parse("2026-11-13T11:00:00Z"))
                .updatedAt(Instant.parse("2026-11-13T11:30:00Z"))
                .build();

        ticket3 = TicketDto.builder()
                .id(103L)
                .publicReference("HIRR-TEST03")
                .subject("Resolved interview link issue")
                .description("Link was expired")
                .categoryName("Interviews")
                .subcategoryName("Meeting")
                .priority("NORMAL")
                .severity("SEV4")
                .status("RESOLVED")
                .resolutionSummary("Generated fresh OAuth meeting room")
                .companyId("COMP-ACME")
                .createdAt(Instant.parse("2026-11-12T09:00:00Z"))
                .updatedAt(Instant.parse("2026-11-12T15:00:00Z"))
                .resolvedAt(Instant.parse("2026-11-12T15:00:00Z"))
                .build();
    }

    @Test
    @DisplayName("Dashboard aggregates metrics accurately across all statuses")
    void testGetDashboard_AggregatesMetrics() {
        TicketPageResponse<TicketDto> mockPage = TicketPageResponse.<TicketDto>builder()
                .items(Arrays.asList(ticket1, ticket2, ticket3))
                .totalElements(3)
                .page(0)
                .size(1000)
                .build();

        when(supportTicketService.getRequesterTickets(eq(2L), anyInt(), anyInt(), isNull()))
                .thenReturn(mockPage);

        TicketHistoryRecordDto publicHistory = TicketHistoryRecordDto.builder()
                .publicReference("HIRR-TEST02")
                .activityType("STATUS_CHANGED")
                .summary("Status changed to WAITING_FOR_CUSTOMER")
                .visibility("CUSTOMER_VISIBLE")
                .actorType("SUPPORT_AGENT")
                .actorDisplayName("Alice Smith")
                .createdAt(Instant.parse("2026-11-13T11:30:00Z"))
                .build();

        TicketPageResponse<TicketHistoryRecordDto> historyPage = TicketPageResponse.<TicketHistoryRecordDto>builder()
                .items(Collections.singletonList(publicHistory))
                .build();

        when(ticketHistoryService.getTicketHistory(anyString(), anyInt(), anyInt(), isNull(), eq(2L), anyString(), eq(false)))
                .thenReturn(historyPage);

        CustomerDashboardResponse dashboard = customerSupportPortalService.getDashboard(2L, "candidate@hirrapp.com", "John Doe", null, 5);

        assertThat(dashboard).isNotNull();
        assertThat(dashboard.getDisplayName()).isEqualTo("John Doe");
        assertThat(dashboard.getMetrics().getTotalTickets()).isEqualTo(3);
        assertThat(dashboard.getMetrics().getOpenTickets()).isEqualTo(1);
        assertThat(dashboard.getMetrics().getAwaitingCustomerAction()).isEqualTo(1);
        assertThat(dashboard.getMetrics().getResolvedTickets()).isEqualTo(1);

        assertThat(dashboard.getAttentionRequiredTickets()).hasSize(1);
        assertThat(dashboard.getAttentionRequiredTickets().get(0).getPublicReference()).isEqualTo("HIRR-TEST02");
        assertThat(dashboard.getAttentionRequiredTickets().get(0).getWaitingReason()).isEqualTo("Please provide a screenshot of the error");

        assertThat(dashboard.getRecentActivities()).hasSizeGreaterThanOrEqualTo(1);
        assertThat(dashboard.getRecentActivities().get(0).getActorName()).isEqualTo("Alice S.");
    }

    @Test
    @DisplayName("Tenant filtering isolates tickets to specified companyId")
    void testGetDashboard_CompanyTenantIsolation() {
        TicketPageResponse<TicketDto> mockPage = TicketPageResponse.<TicketDto>builder()
                .items(Arrays.asList(ticket1, ticket2, ticket3))
                .totalElements(3)
                .page(0)
                .size(1000)
                .build();

        when(supportTicketService.getRequesterTickets(eq(2L), anyInt(), anyInt(), isNull()))
                .thenReturn(mockPage);

        CustomerDashboardResponse dashboard = customerSupportPortalService.getDashboard(2L, "candidate@hirrapp.com", "John Doe", "COMP-ACME", 5);

        // Only ticket2 and ticket3 belong to COMP-ACME
        assertThat(dashboard.getMetrics().getTotalTickets()).isEqualTo(2);
        assertThat(dashboard.getMetrics().getOpenTickets()).isEqualTo(0);
        assertThat(dashboard.getMetrics().getAwaitingCustomerAction()).isEqualTo(1);
        assertThat(dashboard.getMetrics().getResolvedTickets()).isEqualTo(1);
    }

    @Test
    @DisplayName("Customer cannot see INTERNAL_ONLY history events in activity stream")
    void testActivityStream_FiltersInternalOnlyEvents() {
        TicketPageResponse<TicketDto> mockPage = TicketPageResponse.<TicketDto>builder()
                .items(Collections.singletonList(ticket2))
                .totalElements(1)
                .page(0)
                .size(1000)
                .build();

        when(supportTicketService.getRequesterTickets(eq(2L), anyInt(), anyInt(), isNull()))
                .thenReturn(mockPage);

        TicketHistoryRecordDto internalHistory = TicketHistoryRecordDto.builder()
                .publicReference("HIRR-TEST02")
                .activityType("INTERNAL_NOTE")
                .summary("Secret internal triage note")
                .visibility("INTERNAL_ONLY")
                .actorType("SUPPORT_AGENT")
                .actorDisplayName("Bob Admin")
                .createdAt(Instant.now())
                .build();

        TicketPageResponse<TicketHistoryRecordDto> historyPage = TicketPageResponse.<TicketHistoryRecordDto>builder()
                .items(Collections.singletonList(internalHistory))
                .build();

        when(ticketHistoryService.getTicketHistory(anyString(), anyInt(), anyInt(), isNull(), eq(2L), anyString(), eq(false)))
                .thenReturn(historyPage);

        CustomerDashboardResponse dashboard = customerSupportPortalService.getDashboard(2L, "candidate@hirrapp.com", "John Doe", null, 5);

        // Internal note must be filtered out
        assertThat(dashboard.getRecentActivities()).isEmpty();
    }
}
