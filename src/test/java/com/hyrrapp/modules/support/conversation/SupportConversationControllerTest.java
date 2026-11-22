package com.hyrrapp.modules.support.conversation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.conversation.controller.SupportConversationController;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SupportConversationControllerTest {

    private MockMvc mockMvc;
    private SupportConversationService conversationService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        conversationService = Mockito.mock(SupportConversationService.class);
        objectMapper = new ObjectMapper();

        mockMvc = MockMvcBuilders.standaloneSetup(new SupportConversationController(conversationService)).build();

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                UserPrincipal.builder().id(2L).firstName("Jane").lastName("Candidate")
                        .email("candidate@hirrapp.com").password("n/a").enabled(true)
                        .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER"))).build(),
                "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ref}/conversation returns conversation metadata")
    void testGetConversation() throws Exception {
        SupportConversationDto dto = new SupportConversationDto(
                1L, "CONV-HIRR-1X9C4V3B", "HIRR-1X9C4V3B", "ACTIVE", "GLOBAL", 3, Instant.now(), Instant.now(), Instant.now(), 1L
        );
        when(conversationService.getConversationByReference(eq("HIRR-1X9C4V3B"), anyLong(), any(), anyBoolean(), any()))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-1X9C4V3B/conversation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value("CONV-HIRR-1X9C4V3B"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.messageCount").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/support/tickets/{ref}/conversation/messages returns paginated messages")
    void testGetMessages() throws Exception {
        SupportMessageDto msg = new SupportMessageDto(
                1L, "MSG-001", "CONV-HIRR-1X9C4V3B", "HIRR-1X9C4V3B",
                2L, "candidate@hirrapp.com", "Jane Candidate", "ROLE_USER", "CUSTOMER",
                "SSO failure details", "PUBLIC", "GLOBAL", false, null, null, Instant.now(), Instant.now(), 1L
        );
        SupportMessagePageResponse pageResp = new SupportMessagePageResponse(
                "CONV-HIRR-1X9C4V3B", "HIRR-1X9C4V3B", List.of(msg), 0, 20, 1, 1, false, false
        );

        when(conversationService.getConversationMessages(eq("HIRR-1X9C4V3B"), anyInt(), anyInt(), anyLong(), any(), anyBoolean(), any()))
                .thenReturn(pageResp);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-1X9C4V3B/conversation/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].messageId").value("MSG-001"))
                .andExpect(jsonPath("$.messages[0].senderType").value("CUSTOMER"))
                .andExpect(jsonPath("$.messages[0].visibility").value("PUBLIC"));
    }

    @Test
    @DisplayName("POST /api/v1/support/tickets/{ref}/conversation/messages creates customer-visible message")
    void testPostMessage() throws Exception {
        SupportMessageDto created = new SupportMessageDto(
                2L, "MSG-002", "CONV-HIRR-1X9C4V3B", "HIRR-1X9C4V3B",
                2L, "candidate@hirrapp.com", "Jane Candidate", "ROLE_USER", "CUSTOMER",
                "New message content", "PUBLIC", "GLOBAL", false, null, null, Instant.now(), Instant.now(), 1L
        );

        when(conversationService.postMessage(eq("HIRR-1X9C4V3B"), any(), anyLong(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(created);

        CreateSupportMessageRequest req = new CreateSupportMessageRequest("New message content");

        mockMvc.perform(post("/api/v1/support/tickets/HIRR-1X9C4V3B/conversation/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messageId").value("MSG-002"))
                .andExpect(jsonPath("$.content").value("New message content"));
    }

    @Test
    @DisplayName("PATCH /api/v1/support/tickets/{ref}/conversation/messages/{msgId} edits existing message")
    void testEditMessage() throws Exception {
        SupportMessageDto edited = new SupportMessageDto(
                2L, "MSG-002", "CONV-HIRR-1X9C4V3B", "HIRR-1X9C4V3B",
                2L, "candidate@hirrapp.com", "Jane Candidate", "ROLE_USER", "CUSTOMER",
                "Edited text", "PUBLIC", "GLOBAL", true, Instant.now(), null, Instant.now(), Instant.now(), 2L
        );

        when(conversationService.editMessage(eq("HIRR-1X9C4V3B"), eq("MSG-002"), anyString(), anyLong(), anyBoolean()))
                .thenReturn(edited);

        CreateSupportMessageRequest req = new CreateSupportMessageRequest("Edited text");

        mockMvc.perform(patch("/api/v1/support/tickets/HIRR-1X9C4V3B/conversation/messages/MSG-002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isEdited").value(true))
                .andExpect(jsonPath("$.content").value("Edited text"));
    }

    @Test
    @DisplayName("Conversation endpoints reject authenticated principals without a verified user identity")
    void rejectsPrincipalWithoutUserIdentity() throws Exception {
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "candidate@hirrapp.com", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(auth);

        mockMvc.perform(get("/api/v1/support/tickets/HIRR-1X9C4V3B/conversation"))
                .andExpect(status().isForbidden());

        Mockito.verifyNoInteractions(conversationService);
    }
}

