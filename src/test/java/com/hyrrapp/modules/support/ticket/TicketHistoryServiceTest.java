package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.CreateResolutionRecordRequest;
import com.hyrrapp.modules.support.ticket.history.dto.HistorySummaryDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketResolutionRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.impl.TicketHistoryServiceImpl;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@DisplayName("Ticket History and Resolution Service Unit Tests")
class TicketHistoryServiceTest {

    private TicketHistoryServiceImpl historyService;
    private SupportTicketService mockTicketService;

    @BeforeEach
    void setUp() {
        mockTicketService = Mockito.mock(SupportTicketService.class);
        historyService = new TicketHistoryServiceImpl(mockTicketService);
        historyService.init();
    }

    @Test
    @DisplayName("Summary loads catalog with 12 activity types and 6 resolution categories")
    void summaryLoadsCatalog() {
        HistorySummaryDto summary = historyService.getSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getActivityTypes()).hasSize(12);
        assertThat(summary.getResolutionCategories()).hasSize(6);
        assertThat(summary.getResolutionMethods()).hasSize(4);
        assertThat(summary.getSecurityInvariants()).isNotEmpty();
        assertThat(summary.getTotalHistoryRecords()).isGreaterThanOrEqualTo(0);
        assertThat(summary.getTotalResolutions()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @DisplayName("Record ticket creation appends CUSTOMER_VISIBLE history entry")
    void recordTicketCreated() {
        TicketDto ticket = TicketDto.builder()
                .id(999L)
                .publicReference("HIRR-TEST1234")
                .subject("Test ticket created")
                .status("OPEN")
                .priority("HIGH")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .requesterName("User Example")
                .build();

        historyService.recordTicketCreated(ticket, 10L, "user@example.com", "User Example", "CUSTOMER");

        when(mockTicketService.getTicketByReference(eq("HIRR-TEST1234"), anyLong(), any(), anyBoolean(), any()))
                .thenReturn(ticket);

        TicketPageResponse<TicketHistoryRecordDto> page = historyService.getTicketHistory(
                "HIRR-TEST1234", 0, 10, null, 10L, "user@example.com", false);

        assertThat(page.getItems()).isNotEmpty();
        TicketHistoryRecordDto item = page.getItems().get(0);
        assertThat(item.getActivityType()).isEqualTo("TICKET_CREATED");
        assertThat(item.getVisibility()).isEqualTo("CUSTOMER_VISIBLE");
        assertThat(item.getPublicReference()).isEqualTo("HIRR-TEST1234");
        assertThat(item.getActorUserId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("No-op deduplication: Same previous and new value produces no history entry")
    void recordFieldChangeDeduplicatesNoOp() {
        TicketDto ticket = TicketDto.builder()
                .id(888L)
                .publicReference("HIRR-NOOP1234")
                .requesterUserId(10L)
                .build();

        when(mockTicketService.getTicketByReference(eq("HIRR-NOOP1234"), anyLong(), any(), anyBoolean(), any()))
                .thenReturn(ticket);

        long countBefore = historyService.getTicketHistory(
                "HIRR-NOOP1234", 0, 10, null, 10L, null, true).getTotalElements();

        // Recording identical previous and new values
        historyService.recordFieldChange(888L, "HIRR-NOOP1234", "PRIORITY_CHANGED", "Same",
                "priority", "HIGH", "HIGH", null, "CUSTOMER_VISIBLE", 10L, null, null, "CUSTOMER");

        long countAfter = historyService.getTicketHistory(
                "HIRR-NOOP1234", 0, 10, null, 10L, null, true).getTotalElements();

        assertThat(countAfter).isEqualTo(countBefore);
    }

    @Test
    @DisplayName("Server-enforced visibility: Customers never see INTERNAL_ONLY activity items")
    void visibilityFilteringForCustomers() {
        TicketDto ticket = TicketDto.builder()
                .id(777L)
                .publicReference("HIRR-VISI1234")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .build();

        when(mockTicketService.getTicketByReference(eq("HIRR-VISI1234"), anyLong(), any(), anyBoolean(), any()))
                .thenReturn(ticket);

        // Record customer visible event
        historyService.recordFieldChange(777L, "HIRR-VISI1234", "PRIORITY_CHANGED", "Priority changed",
                "priority", "NORMAL", "HIGH", null, "CUSTOMER_VISIBLE", 2L, "agent@hyrrapp.com", "Agent", "SUPPORT_AGENT");

        // Record internal only event
        historyService.recordFieldChange(777L, "HIRR-VISI1234", "SEVERITY_CHANGED", "Internal defect severity changed",
                "severity", "SEV_3", "SEV_1", null, "INTERNAL_ONLY", 2L, "agent@hyrrapp.com", "Agent", "SUPPORT_AGENT");

        // Customer query (isSupportAgent = false)
        TicketPageResponse<TicketHistoryRecordDto> customerView = historyService.getTicketHistory(
                "HIRR-VISI1234", 0, 10, null, 10L, "user@example.com", false);

        assertThat(customerView.getItems()).hasSize(1);
        assertThat(customerView.getItems().get(0).getVisibility()).isEqualTo("CUSTOMER_VISIBLE");

        // Agent query (isSupportAgent = true)
        TicketPageResponse<TicketHistoryRecordDto> agentView = historyService.getTicketHistory(
                "HIRR-VISI1234", 0, 10, null, 2L, "agent@hyrrapp.com", true);

        assertThat(agentView.getItems()).hasSize(2);
        assertThat(agentView.getItems().stream().map(TicketHistoryRecordDto::getVisibility))
                .containsExactlyInAnyOrder("CUSTOMER_VISIBLE", "INTERNAL_ONLY");
    }

    @Test
    @DisplayName("Resolution creation increments version and records resolution history")
    void createAndIncrementResolutionVersion() {
        TicketDto ticket = TicketDto.builder()
                .id(666L)
                .publicReference("HIRR-RESL1234")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .build();

        when(mockTicketService.getTicketByReference(eq("HIRR-RESL1234"), anyLong(), any(), anyBoolean(), any()))
                .thenReturn(ticket);

        CreateResolutionRecordRequest v1Request = CreateResolutionRecordRequest.builder()
                .resolutionSummary("Applied preliminary hotfix to restore auth connectivity.")
                .resolutionCategory("WORKAROUND_PROVIDED")
                .resolutionMethod("MANUAL_FIX")
                .supportingEvidenceUrl("https://github.com/hyrrapp/issues/501")
                .build();

        TicketResolutionRecordDto res1 = historyService.createOrUpdateResolution(
                "HIRR-RESL1234", v1Request, 2L, "lead@hyrrapp.com", "Support Lead", true, "127.0.0.1");

        assertThat(res1.getResolutionVersion()).isEqualTo(1);
        assertThat(res1.getResolutionCategory()).isEqualTo("WORKAROUND_PROVIDED");

        // Now update resolution with permanent fix
        CreateResolutionRecordRequest v2Request = CreateResolutionRecordRequest.builder()
                .resolutionSummary("Permanent code patch deployed in release v2.4.1.")
                .resolutionCategory("PERMANENT_FIX")
                .resolutionMethod("SCHEDULED_RELEASE")
                .supportingEvidenceUrl("https://github.com/hyrrapp/pull/902")
                .build();

        TicketResolutionRecordDto res2 = historyService.createOrUpdateResolution(
                "HIRR-RESL1234", v2Request, 2L, "lead@hyrrapp.com", "Support Lead", true, "127.0.0.1");

        assertThat(res2.getResolutionVersion()).isEqualTo(2);
        assertThat(res2.getResolutionCategory()).isEqualTo("PERMANENT_FIX");

        // Verify latest resolution is v2
        Optional<TicketResolutionRecordDto> latest = historyService.getLatestResolution(
                "HIRR-RESL1234", 10L, false);
        assertThat(latest).isPresent();
        assertThat(latest.get().getResolutionVersion()).isEqualTo(2);

        // Verify full resolution revisions history
        List<TicketResolutionRecordDto> historyList = historyService.getResolutionHistory(
                "HIRR-RESL1234", 2L, true);
        assertThat(historyList).hasSize(2);
    }

    @Test
    @DisplayName("Customers cannot create or update resolution records")
    void customerCannotCreateResolution() {
        CreateResolutionRecordRequest req = CreateResolutionRecordRequest.builder()
                .resolutionSummary("Customer self-resolved ticket.")
                .resolutionCategory("USER_GUIDANCE")
                .build();

        assertThatThrownBy(() -> historyService.createOrUpdateResolution(
                "HIRR-7K4P9X2M", req, 10L, "customer@example.com", "Customer", false, "127.0.0.1"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only authorized support agents");
    }

    @Test
    @DisplayName("Validation fails when resolution summary is too short")
    void validationFailsOnShortSummary() {
        CreateResolutionRecordRequest req = CreateResolutionRecordRequest.builder()
                .resolutionSummary("Short")
                .resolutionCategory("WORKAROUND_PROVIDED")
                .build();

        assertThatThrownBy(() -> historyService.createOrUpdateResolution(
                "HIRR-7K4P9X2M", req, 2L, "agent@hyrrapp.com", "Agent", true, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Resolution summary must be at least 10 characters");
    }
}
