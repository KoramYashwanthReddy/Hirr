package com.hyrrapp.modules.support.agent.workspace;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.agent.workspace.controller.AgentWorkspaceController;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxCountsDto;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxSearchCriteria;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxTicketDto;
import com.hyrrapp.modules.support.agent.workspace.service.AgentWorkspaceService;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AgentWorkspaceControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AgentWorkspaceService agentWorkspaceService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @InjectMocks
    private AgentWorkspaceController agentWorkspaceController;

    private UsernamePasswordAuthenticationToken agentAuth;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(agentWorkspaceController).build();
        agentAuth = new UsernamePasswordAuthenticationToken(
                "agent@hirrapp.com",
                "n/a",
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT"))
        );
        SecurityContextHolder.getContext().setAuthentication(agentAuth);
    }

    @Test
    @DisplayName("GET /api/v1/support/agent/inbox returns paginated inbox tickets")
    void testGetInbox_ReturnsSuccess() throws Exception {
        AgentInboxTicketDto ticketDto = AgentInboxTicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-001")
                .subject("Login issue")
                .descriptionPreview("Cannot login...")
                .status("OPEN")
                .priority("HIGH")
                .severity("SEV_2")
                .categoryName("AUTH")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .requesterEmail("user@example.com")
                .requesterName("Test User")
                .build();

        TicketPageResponse<AgentInboxTicketDto> page = TicketPageResponse.<AgentInboxTicketDto>builder()
                .items(Collections.singletonList(ticketDto))
                .page(0)
                .size(10)
                .totalElements(1)
                .totalPages(1)
                .hasNext(false)
                .hasPrevious(false)
                .build();

        when(agentWorkspaceService.searchAgentInbox(anyLong(), anyString(), any(AgentInboxSearchCriteria.class), anyBoolean()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/support/agent/inbox")
                        .principal(agentAuth)
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].publicReference").value("HIRR-TCK-001"))
                .andExpect(jsonPath("$.items[0].status").value("OPEN"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/support/agent/inbox/counts returns operational counts")
    void testGetInboxCounts_ReturnsSuccess() throws Exception {
        AgentInboxCountsDto counts = AgentInboxCountsDto.builder()
                .all(10)
                .open(4)
                .inProgress(3)
                .waiting(2)
                .resolved(1)
                .closed(0)
                .criticalPriority(2)
                .sev1Count(1)
                .build();

        when(agentWorkspaceService.getInboxCounts(anyLong(), anyString(), any(), anyBoolean()))
                .thenReturn(counts);

        mockMvc.perform(get("/api/v1/support/agent/inbox/counts")
                        .principal(agentAuth)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.all").value(10))
                .andExpect(jsonPath("$.open").value(4))
                .andExpect(jsonPath("$.inProgress").value(3))
                .andExpect(jsonPath("$.criticalPriority").value(2));
    }

    @Test
    @DisplayName("GET /api/v1/support/agent/tickets/{reference} returns full ticket detail")
    void testGetTicketDetail_ReturnsSuccess() throws Exception {
        AgentInboxTicketDto ticket = AgentInboxTicketDto.builder()
                .id(1L)
                .publicReference("HIRR-TCK-001")
                .subject("Login issue")
                .descriptionPreview("Detailed description")
                .status("OPEN")
                .priority("HIGH")
                .build();

        when(agentWorkspaceService.getTicketDetail(eq("HIRR-TCK-001"), anyLong(), anyString(), anyBoolean(), any()))
                .thenReturn(ticket);

        mockMvc.perform(get("/api/v1/support/agent/tickets/HIRR-TCK-001")
                        .principal(agentAuth)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference").value("HIRR-TCK-001"))
                .andExpect(jsonPath("$.subject").value("Login issue"));
    }

    @Test
    @DisplayName("GET /api/v1/support/agent/tickets/{reference}/history returns timeline events")
    void testGetTicketHistory_ReturnsSuccess() throws Exception {
        TicketHistoryRecordDto event = TicketHistoryRecordDto.builder()
                .historyId("HIST-100")
                .ticketId(1L)
                .publicReference("HIRR-TCK-001")
                .activityType("CREATION")
                .newValue("OPEN")
                .createdAt(Instant.now())
                .build();

        when(agentWorkspaceService.getTicketHistory(eq("HIRR-TCK-001"), anyLong(), anyString(), anyBoolean()))
                .thenReturn(Collections.singletonList(event));

        mockMvc.perform(get("/api/v1/support/agent/tickets/HIRR-TCK-001/history")
                        .principal(agentAuth)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].publicReference").value("HIRR-TCK-001"))
                .andExpect(jsonPath("$[0].activityType").value("CREATION"));
    }
}
