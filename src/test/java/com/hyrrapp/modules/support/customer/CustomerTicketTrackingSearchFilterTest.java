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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerTicketTrackingSearchFilterTest {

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
                .id(1L)
                .publicReference("HIRR-SRCH01")
                .subject("Resume Parser .docx failed to upload")
                .description("Parser crashed on table contents")
                .categoryName("Applications")
                .status("OPEN")
                .priority("HIGH")
                .createdAt(Instant.parse("2026-11-13T08:00:00Z"))
                .updatedAt(Instant.parse("2026-11-13T08:00:00Z"))
                .build();

        ticket2 = TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-SRCH02")
                .subject("Recruiter InMail delivery delayed")
                .description("Messages not showing in inbox")
                .categoryName("Messaging")
                .status("IN_PROGRESS")
                .priority("NORMAL")
                .companyId("COMP-ACME")
                .createdAt(Instant.parse("2026-11-13T09:00:00Z"))
                .updatedAt(Instant.parse("2026-11-13T09:30:00Z"))
                .build();

        ticket3 = TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-SRCH03")
                .subject("Billing refund receipt needed")
                .description("Please generate invoice PDF")
                .categoryName("Billing")
                .status("RESOLVED")
                .priority("LOW")
                .resolutionSummary("Invoice emailed to customer.")
                .createdAt(Instant.parse("2026-11-12T10:00:00Z"))
                .updatedAt(Instant.parse("2026-11-12T12:00:00Z"))
                .build();
    }

    @Test
    @DisplayName("Search matches case-insensitively across publicReference, subject, and category")
    void testSearch_CaseInsensitiveSubstring() {
        when(supportTicketService.searchRequesterTickets(
                eq(2L), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                eq("PARSER"), anyString(), anyBoolean(), eq(0), eq(10)))
                .thenReturn(TicketPageResponse.<TicketDto>builder().items(Arrays.asList(ticket1)).totalElements(1).build());

        when(supportTicketService.searchRequesterTickets(
                eq(2L), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(),
                eq("srch02"), anyString(), anyBoolean(), eq(0), eq(10)))
                .thenReturn(TicketPageResponse.<TicketDto>builder().items(Arrays.asList(ticket2)).totalElements(1).build());

        // Search for "parser"
        CustomerTicketSearchCriteria crit1 = CustomerTicketSearchCriteria.builder()
                .query("PARSER")
                .page(0)
                .size(10)
                .build();

        TicketPageResponse<CustomerDashboardTicketDto> res1 =
                customerSupportPortalService.searchAndFilterCustomerTickets(2L, crit1);

        assertThat(res1.getItems()).hasSize(1);
        assertThat(res1.getItems().get(0).getPublicReference()).isEqualTo("HIRR-SRCH01");

        // Search for public reference "srch02"
        CustomerTicketSearchCriteria crit2 = CustomerTicketSearchCriteria.builder()
                .query("srch02")
                .page(0)
                .size(10)
                .build();

        TicketPageResponse<CustomerDashboardTicketDto> res2 =
                customerSupportPortalService.searchAndFilterCustomerTickets(2L, crit2);

        assertThat(res2.getItems()).hasSize(1);
        assertThat(res2.getItems().get(0).getPublicReference()).isEqualTo("HIRR-SRCH02");
    }

    @Test
    @DisplayName("Conjunctive filtering correctly applies category and status criteria")
    void testFiltering_StatusAndCategory() {
        when(supportTicketService.searchRequesterTickets(
                eq(2L), isNull(), eq("IN_PROGRESS"), eq("Messaging"), isNull(), isNull(), isNull(),
                isNull(), anyString(), anyBoolean(), eq(0), eq(10)))
                .thenReturn(TicketPageResponse.<TicketDto>builder().items(Arrays.asList(ticket2)).totalElements(1).build());

        CustomerTicketSearchCriteria criteria = CustomerTicketSearchCriteria.builder()
                .status("IN_PROGRESS")
                .category("Messaging")
                .page(0)
                .size(10)
                .build();

        TicketPageResponse<CustomerDashboardTicketDto> res =
                customerSupportPortalService.searchAndFilterCustomerTickets(2L, criteria);

        assertThat(res.getItems()).hasSize(1);
        assertThat(res.getItems().get(0).getPublicReference()).isEqualTo("HIRR-SRCH02");
    }

    @Test
    @DisplayName("Ticket timeline loads customer-visible events and excludes internal records")
    void testGetCustomerTicketTimeline() {
        when(supportTicketService.getTicketByReference(eq("HIRR-SRCH03"), eq(2L), anyString(), eq(false), anyString()))
                .thenReturn(ticket3);

        TicketHistoryRecordDto customerEvent = TicketHistoryRecordDto.builder()
                .publicReference("HIRR-SRCH03")
                .activityType("RESOLUTION_RECORDED")
                .summary("Invoice emailed to customer.")
                .visibility("CUSTOMER_VISIBLE")
                .actorType("SUPPORT_AGENT")
                .actorDisplayName("Support Desk")
                .createdAt(Instant.now())
                .build();

        TicketHistoryRecordDto internalEvent = TicketHistoryRecordDto.builder()
                .publicReference("HIRR-SRCH03")
                .activityType("INTERNAL_NOTE")
                .summary("Internal tax verification approved.")
                .visibility("INTERNAL_ONLY")
                .actorType("SUPPORT_AGENT")
                .actorDisplayName("Admin")
                .createdAt(Instant.now())
                .build();

        TicketPageResponse<TicketHistoryRecordDto> historyResponse = TicketPageResponse.<TicketHistoryRecordDto>builder()
                .items(Arrays.asList(customerEvent, internalEvent))
                .build();

        when(ticketHistoryService.getTicketHistory(eq("HIRR-SRCH03"), anyInt(), anyInt(), isNull(), eq(2L), anyString(), eq(false)))
                .thenReturn(historyResponse);

        CustomerTicketTimelineResponse timeline =
                customerSupportPortalService.getCustomerTicketTimeline("HIRR-SRCH03", 2L, "candidate@hirrapp.com");

        assertThat(timeline).isNotNull();
        assertThat(timeline.getPublicReference()).isEqualTo("HIRR-SRCH03");
        assertThat(timeline.getResolutionSummary()).isEqualTo("Invoice emailed to customer.");
        assertThat(timeline.getEvents()).hasSize(1);
        assertThat(timeline.getEvents().get(0).getSummary()).isEqualTo("Invoice emailed to customer.");
    }
}

