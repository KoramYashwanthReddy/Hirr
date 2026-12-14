package com.hyrrapp.modules.support.ticket.lifecycle.mutation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.controller.TicketLifecycleMutationController;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.TicketLifecycleMutationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class TicketLifecycleMutationControllerTest {

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final org.springframework.security.authentication.TestingAuthenticationToken userAuth =
            new org.springframework.security.authentication.TestingAuthenticationToken(
                    "candidate@hirrapp.com", "password", "ROLE_USER");

    @Mock
    private TicketLifecycleMutationService mutationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @InjectMocks
    private TicketLifecycleMutationController controller;

    @BeforeEach
    void setUp() {
        when(userRepository.findByEmail("candidate@hirrapp.com"))
                .thenReturn(java.util.Optional.of(User.builder()
                        .id(2L).email("candidate@hirrapp.com").name("Test Candidate")
                        .role(Role.USER).active(true).build()));
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{reference}/lifecycle-options returns action options")
    void testGetLifecycleOptions() throws Exception {
        CustomerLifecycleOptionsDto options = CustomerLifecycleOptionsDto.builder()
                .publicReference("HIRR-OPT01")
                .currentStatus("RESOLVED")
                .canReopen(true)
                .canConfirmResolution(true)
                .canCancel(false)
                .availableActions(List.of("REOPEN", "CONFIRM_RESOLUTION"))
                .build();

        when(mutationService.getLifecycleOptions(eq("HIRR-OPT01"), anyLong(), anyBoolean())).thenReturn(options);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-OPT01/lifecycle-options").principal(userAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference").value("HIRR-OPT01"))
                .andExpect(jsonPath("$.canReopen").value(true))
                .andExpect(jsonPath("$.canConfirmResolution").value(true))
                .andExpect(jsonPath("$.canCancel").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{reference}/reopen executes ticket reopening")
    void testReopenTicket() throws Exception {
        TicketDto reopened = TicketDto.builder()
                .publicReference("HIRR-REOPEN01")
                .status("IN_PROGRESS")
                .version(4L)
                .build();

        when(mutationService.reopenTicket(eq("HIRR-REOPEN01"), any(), anyLong(), anyString(), anyString(), anyBoolean(), anyString()))
                .thenReturn(reopened);

        TicketReopenRequest req = TicketReopenRequest.builder()
                .reason("Defect is not fixed yet in Chrome.")
                .expectedVersion(3L)
                .build();

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-REOPEN01/reopen")
                        .principal(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference").value("HIRR-REOPEN01"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{reference}/cancel executes ticket cancellation")
    void testCancelTicket() throws Exception {
        TicketDto cancelled = TicketDto.builder()
                .publicReference("HIRR-CANCEL01")
                .status("CANCELLED")
                .version(2L)
                .build();

        when(mutationService.cancelTicket(eq("HIRR-CANCEL01"), any(), anyLong(), anyString(), anyString(), anyBoolean(), anyString()))
                .thenReturn(cancelled);

        TicketCancelRequest req = TicketCancelRequest.builder()
                .reason("No longer need support as problem self-resolved.")
                .build();

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-CANCEL01/cancel")
                        .principal(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicReference").value("HIRR-CANCEL01"))
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{reference}/follow-ups creates follow-up record")
    void testSubmitFollowUp() throws Exception {
        TicketFollowUpRecordDto record = TicketFollowUpRecordDto.builder()
                .followUpId("FLP-501")
                .publicReference("HIRR-FLP01")
                .message("Checking in on progress regarding interview scheduling.")
                .createdAt(Instant.now())
                .build();

        when(mutationService.submitFollowUp(eq("HIRR-FLP01"), any(), anyLong(), anyString(), anyString(), anyBoolean(), anyString()))
                .thenReturn(record);

        TicketFollowUpRequest req = TicketFollowUpRequest.builder()
                .message("Checking in on progress regarding interview scheduling.")
                .build();

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-FLP01/follow-ups")
                        .principal(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.followUpId").value("FLP-501"))
                .andExpect(jsonPath("$.publicReference").value("HIRR-FLP01"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{reference}/resolution-confirmations submits confirmation")
    void testConfirmResolution() throws Exception {
        ResolutionConfirmationRecordDto record = ResolutionConfirmationRecordDto.builder()
                .confirmationId("CNF-801")
                .publicReference("HIRR-CONF01")
                .outcome("CONFIRMED_RESOLVED")
                .explanation("Verified resolved.")
                .createdAt(Instant.now())
                .build();

        when(mutationService.confirmResolution(eq("HIRR-CONF01"), any(), anyLong(), anyString(), anyString(), anyBoolean(), anyString()))
                .thenReturn(record);

        ResolutionConfirmationRequest req = ResolutionConfirmationRequest.builder()
                .outcome("CONFIRMED_RESOLVED")
                .explanation("Verified resolved.")
                .build();

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-CONF01/resolution-confirmations")
                        .principal(userAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmationId").value("CNF-801"))
                .andExpect(jsonPath("$.outcome").value("CONFIRMED_RESOLVED"));
    }
}

