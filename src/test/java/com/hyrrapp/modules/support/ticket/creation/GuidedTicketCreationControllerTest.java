package com.hyrrapp.modules.support.ticket.creation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.creation.controller.GuidedTicketCreationController;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketFormConfigDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionRequest;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionResponse;
import com.hyrrapp.modules.support.ticket.creation.service.GuidedTicketCreationService;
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
import java.util.Collections;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class GuidedTicketCreationControllerTest {

    private MockMvc mockMvc;

    @Mock
    private GuidedTicketCreationService guidedTicketCreationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @InjectMocks
    private GuidedTicketCreationController guidedTicketCreationController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(guidedTicketCreationController).build();
    }

    @Test
    @DisplayName("GET /api/v1/support/ticket-requests/configuration returns guided form configuration")
    void testGetConfiguration_Success() throws Exception {
        GuidedTicketFormConfigDto config = GuidedTicketFormConfigDto.builder()
                .requesterUserId(2L)
                .requesterEmail("candidate@hirrapp.com")
                .requesterName("Test Candidate")
                .isSupportAgent(false)
                .categories(Collections.emptyList())
                .subcategoriesByCategory(Collections.emptyMap())
                .build();

        when(guidedTicketCreationService.getGuidedFormConfiguration(anyLong(), anyString(), anyString(), anyBoolean()))
                .thenReturn(config);

        mockMvc.perform(get("/api/v1/support/ticket-requests/configuration")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requesterEmail").value("candidate@hirrapp.com"))
                .andExpect(jsonPath("$.isSupportAgent").value(false));
    }

    @Test
    @DisplayName("POST /api/v1/support/ticket-requests/guided-submit creates ticket and returns 201 Created")
    void testSubmitGuidedTicket_Success() throws Exception {
        GuidedTicketSubmissionRequest request = GuidedTicketSubmissionRequest.builder()
                .subject("ATS Parser Error on Word doc")
                .description("Detailed description of the issue encountered.")
                .categoryId(10L)
                .subcategoryId(20L)
                .build();

        GuidedTicketSubmissionResponse response = GuidedTicketSubmissionResponse.builder()
                .publicReference("HIRR-10023")
                .ticketId(501L)
                .subject("ATS Parser Error on Word doc")
                .status("OPEN")
                .priority("NORMAL")
                .idempotentReplay(false)
                .createdAt(Instant.now())
                .confirmationMessage("Ticket created successfully")
                .build();

        when(guidedTicketCreationService.submitGuidedTicket(
                any(GuidedTicketSubmissionRequest.class), anyLong(), anyString(), anyString(), anyBoolean(), anyString(), any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/support/ticket-requests/guided-submit")
                        .header("Idempotency-Key", "IDEM-TEST-101")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.publicReference").value("HIRR-10023"))
                .andExpect(jsonPath("$.idempotentReplay").value(false));
    }
}

