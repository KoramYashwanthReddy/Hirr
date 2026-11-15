package com.hyrrapp.modules.support.agent.workspace;

import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxCountsDto;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxSearchCriteria;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxTicketDto;
import com.hyrrapp.modules.support.agent.workspace.service.impl.AgentWorkspaceServiceImpl;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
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
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AgentWorkspaceServiceTest {

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private TicketHistoryService ticketHistoryService;

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @InjectMocks
    private AgentWorkspaceServiceImpl agentWorkspaceService;

    private TicketDto ticket1;
    private TicketDto ticket2;
    private TicketDto ticket3;

    @BeforeEach
    void setUp() {
        ticket1 = TicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-001")
                .subject("Login failure with OAuth")
                .description("Customer is unable to login using Google SSO.")
                .status("OPEN")
                .priority("HIGH")
                .severity("SEV_2")
                .urgency("HIGH")
                .customerImpact("MULTIPLE_USERS")
                .categoryCode("AUTHENTICATION")
                .companyId("100")
                .createdAt(Instant.parse("2026-11-10T10:00:00Z"))
                .updatedAt(Instant.parse("2026-11-12T15:00:00Z"))
                .requesterEmail("user1@example.com")
                .requesterName("User One")
                .build();

        ticket2 = TicketDto.builder()
                .id(2L)
                .publicReference("HIRR-TCK-002")
                .subject("Billing invoice incorrect calculation")
                .description("Line items do not add up properly.")
                .status("IN_PROGRESS")
                .priority("CRITICAL")
                .severity("SEV_1")
                .urgency("CRITICAL")
                .customerImpact("SINGLE_COMPANY")
                .categoryCode("BILLING")
                .companyId("100")
                .createdAt(Instant.parse("2026-11-11T11:00:00Z"))
                .updatedAt(Instant.parse("2026-11-13T10:00:00Z"))
                .requesterEmail("user2@example.com")
                .requesterName("User Two")
                .build();

        ticket3 = TicketDto.builder()
                .id(3L)
                .publicReference("HIRR-TCK-003")
                .subject("Verification pending documents")
                .description("Waiting for customer to upload ID.")
                .status("WAITING_FOR_CUSTOMER")
                .priority("MEDIUM")
                .severity("SEV_3")
                .urgency("MEDIUM")
                .customerImpact("INDIVIDUAL_USER")
                .categoryCode("VERIFICATION")
                .companyId("200")
                .createdAt(Instant.parse("2026-11-08T09:00:00Z"))
                .updatedAt(Instant.parse("2026-11-09T14:00:00Z"))
                .requesterEmail("user3@example.com")
                .requesterName("User Three")
                .build();
    }

    @Test
    @DisplayName("searchAgentInbox - Global admin gets all tickets and can filter by query and status")
    void testSearchAgentInbox_GlobalAdmin_FiltersAndPagination() {
        TicketPageResponse<TicketDto> mockResponse = TicketPageResponse.<TicketDto>builder()
                .items(Arrays.asList(ticket1, ticket2, ticket3))
                .totalElements(3)
                .build();
        when(supportTicketService.getAgentTickets(eq(999L), eq("GLOBAL"), anyInt(), anyInt(), any(), any()))
                .thenReturn(mockResponse);

        AgentInboxSearchCriteria criteria = AgentInboxSearchCriteria.builder()
                .query("OAuth")
                .page(0)
                .size(10)
                .sortField("updatedAt")
                .sortDirection("desc")
                .build();

        TicketPageResponse<AgentInboxTicketDto> result = agentWorkspaceService.searchAgentInbox(
                999L, "GLOBAL", criteria, true);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getItems().get(0).getPublicReference()).isEqualTo("HIRR-TCK-001");
        assertThat(result.getItems().get(0).getDescriptionPreview()).contains("Google SSO");
    }

    @Test
    @DisplayName("searchAgentInbox - WAITING view encompasses WAITING_FOR_CUSTOMER and WAITING_FOR_SUPPORT")
    void testSearchAgentInbox_WaitingView() {
        TicketPageResponse<TicketDto> mockResponse = TicketPageResponse.<TicketDto>builder()
                .items(Arrays.asList(ticket1, ticket2, ticket3))
                .totalElements(3)
                .build();
        when(supportTicketService.getAgentTickets(eq(999L), eq("GLOBAL"), anyInt(), anyInt(), any(), any()))
                .thenReturn(mockResponse);

        AgentInboxSearchCriteria criteria = AgentInboxSearchCriteria.builder()
                .status("WAITING")
                .page(0)
                .size(10)
                .build();

        TicketPageResponse<AgentInboxTicketDto> result = agentWorkspaceService.searchAgentInbox(
                999L, "GLOBAL", criteria, true);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getItems().get(0).getPublicReference()).isEqualTo("HIRR-TCK-003");
    }

    @Test
    @DisplayName("searchAgentInbox - Non-global agent restricted to their company scope")
    void testSearchAgentInbox_NonGlobalAgent_CompanyScopeEnforced() {
        TicketPageResponse<TicketDto> mockResponse = TicketPageResponse.<TicketDto>builder()
                .items(Arrays.asList(ticket1, ticket2))
                .totalElements(2)
                .build();
        when(supportTicketService.getAgentTickets(eq(5L), eq("100"), anyInt(), anyInt(), any(), eq("100")))
                .thenReturn(mockResponse);

        AgentInboxSearchCriteria criteria = AgentInboxSearchCriteria.builder()
                .page(0)
                .size(10)
                .build();

        TicketPageResponse<AgentInboxTicketDto> result = agentWorkspaceService.searchAgentInbox(
                5L, "100", criteria, false);

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getItems()).extracting("publicReference")
                .containsExactlyInAnyOrder("HIRR-TCK-001", "HIRR-TCK-002");
    }

    @Test
    @DisplayName("searchAgentInbox - Non-global agent requesting foreign company throws AccessDeniedException")
    void testSearchAgentInbox_NonGlobalAgent_ForeignCompanyDenied() {
        AgentInboxSearchCriteria criteria = AgentInboxSearchCriteria.builder()
                .companyId("200") // Agent is company 100
                .build();

        assertThatThrownBy(() -> agentWorkspaceService.searchAgentInbox(5L, "100", criteria, false))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cannot query company outside assigned tenant scope");
    }

    @Test
    @DisplayName("getInboxCounts - Computes metrics accurately including Sev1 and Critical")
    void testGetInboxCounts_AccurateMetrics() {
        TicketPageResponse<TicketDto> mockResponse = TicketPageResponse.<TicketDto>builder()
                .items(Arrays.asList(ticket1, ticket2, ticket3))
                .totalElements(3)
                .build();
        when(supportTicketService.getAgentTickets(eq(999L), eq("GLOBAL"), anyInt(), anyInt(), any(), any()))
                .thenReturn(mockResponse);

        AgentInboxCountsDto counts = agentWorkspaceService.getInboxCounts(999L, "GLOBAL", null, true);

        assertThat(counts.getAll()).isEqualTo(3);
        assertThat(counts.getOpen()).isEqualTo(1);
        assertThat(counts.getInProgress()).isEqualTo(1);
        assertThat(counts.getWaiting()).isEqualTo(1);
        assertThat(counts.getResolved()).isEqualTo(0);
        assertThat(counts.getClosed()).isEqualTo(0);
        assertThat(counts.getCriticalPriority()).isEqualTo(1);
        assertThat(counts.getSev1Count()).isEqualTo(1);
    }

    @Test
    @DisplayName("getTicketDetail - Global admin can view any ticket; Non-global agent restricted to company")
    void testGetTicketDetail_Authorization() {
        when(supportTicketService.getTicketByReference(eq("HIRR-TCK-003"), anyLong(), any(), eq(true), any()))
                .thenReturn(ticket3);

        // Global admin succeeds
        AgentInboxTicketDto detail = agentWorkspaceService.getTicketDetail(
                "HIRR-TCK-003", 999L, "GLOBAL", true, "127.0.0.1");
        assertThat(detail.getPublicReference()).isEqualTo("HIRR-TCK-003");

        // Non-global agent of company 100 attempting ticket of company 200 throws AccessDeniedException
        assertThatThrownBy(() -> agentWorkspaceService.getTicketDetail("HIRR-TCK-003", 5L, "100", false, "127.0.0.1"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Agent company scope does not permit accessing tickets");
    }

    @Test
    @DisplayName("getTicketHistory - Tenant boundary enforced before retrieving timeline")
    void testGetTicketHistory_EnforcesScope() {
        when(supportTicketService.getTicketByReference(eq("HIRR-TCK-001"), anyLong(), any(), eq(true), any()))
                .thenReturn(ticket1);
        TicketHistoryRecordDto event = TicketHistoryRecordDto.builder()
                .historyId("HIST-001")
                .ticketId(1L)
                .publicReference("HIRR-TCK-001")
                .activityType("STATUS_TRANSITION")
                .previousValue("NEW")
                .newValue("OPEN")
                .createdAt(Instant.now())
                .build();
        TicketPageResponse<TicketHistoryRecordDto> pageResponse = TicketPageResponse.<TicketHistoryRecordDto>builder()
                .items(Collections.singletonList(event))
                .totalElements(1)
                .build();
        when(ticketHistoryService.getTicketHistory(eq("HIRR-TCK-001"), eq(0), eq(100), any(), eq(5L), any(), eq(true)))
                .thenReturn(pageResponse);

        List<TicketHistoryRecordDto> history = agentWorkspaceService.getTicketHistory(
                "HIRR-TCK-001", 5L, "100", false);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getPublicReference()).isEqualTo("HIRR-TCK-001");
    }
}
