package com.hyrrapp.modules.support.reply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.controller.SupportSavedReplyController;
import com.hyrrapp.modules.support.reply.dto.*;
import com.hyrrapp.modules.support.reply.service.SupportSavedReplyService;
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

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Module 39: Support Saved Reply REST Controller Tests")
class SupportSavedReplyControllerTest {

    private MockMvc mockMvc;
    private SupportSavedReplyService service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        service = Mockito.mock(SupportSavedReplyService.class);
        SupportSavedReplyController controller = new SupportSavedReplyController(service);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
        this.objectMapper = new ObjectMapper();

        // Setup default authentication in context
        UserPrincipal principal = UserPrincipal.builder()
                .id(101L)
                .firstName("Agent")
                .lastName("Smith")
                .email("agent.smith@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(principal, "pw", principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("GET /api/v1/support/saved-replies returns 200 OK with page response")
    void testListSavedReplies() throws Exception {
        SavedReplyPageResponse pageResp = SavedReplyPageResponse.builder()
                .items(List.of(
                        SupportSavedReplyDto.builder()
                                .templateId("TPL-001")
                                .name("Greeting")
                                .category("GENERAL")
                                .visibilityScope("GLOBAL")
                                .communicationContext("CUSTOMER_REPLY")
                                .body("Hello {{requester.name}}")
                                .build()
                ))
                .page(0)
                .size(20)
                .totalElements(1)
                .totalPages(1)
                .build();

        when(service.getSavedReplies(any(), any(), any(), any(), anyInt(), anyInt(), any(), anyBoolean(), any()))
                .thenReturn(pageResp);

        mockMvc.perform(get("/api/v1/support/saved-replies")
                        .param("page", "0")
                        .param("size", "20")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].templateId").value("TPL-001"))
                .andExpect(jsonPath("$.items[0].name").value("Greeting"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/support/saved-replies/{templateId} returns 200 OK with single template")
    void testGetSavedReplyById() throws Exception {
        SupportSavedReplyDto dto = SupportSavedReplyDto.builder()
                .templateId("TPL-001")
                .name("Greeting")
                .body("Hello {{requester.firstName}}")
                .build();

        when(service.getSavedReply(eq("TPL-001"), any(), anyBoolean(), any()))
                .thenReturn(dto);

        mockMvc.perform(get("/api/v1/support/saved-replies/TPL-001")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateId").value("TPL-001"))
                .andExpect(jsonPath("$.name").value("Greeting"));
    }

    @Test
    @DisplayName("POST /api/v1/support/saved-replies returns 201 Created")
    void testCreateSavedReply() throws Exception {
        CreateSavedReplyRequest request = CreateSavedReplyRequest.builder()
                .name("Password Reset Instructions")
                .category("SECURITY")
                .visibilityScope("COMPANY")
                .communicationContext("CUSTOMER_REPLY")
                .body("Hi {{requester.firstName}}, please click the reset link sent to {{requester.email}}.")
                .build();

        SupportSavedReplyDto created = SupportSavedReplyDto.builder()
                .templateId("TPL-999")
                .name("Password Reset Instructions")
                .category("SECURITY")
                .visibilityScope("COMPANY")
                .communicationContext("CUSTOMER_REPLY")
                .body(request.getBody())
                .build();

        when(service.createSavedReply(any(), any(), any(), any(), anyBoolean(), any()))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/support/saved-replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.templateId").value("TPL-999"))
                .andExpect(jsonPath("$.name").value("Password Reset Instructions"));
    }

    @Test
    @DisplayName("POST /api/v1/support/saved-replies/{templateId}/preview returns 200 OK with resolved body")
    void testPreviewSavedReply() throws Exception {
        PreviewSavedReplyRequest req = PreviewSavedReplyRequest.builder()
                .ticketReference("HIRR-1234")
                .targetContext("CUSTOMER_REPLY")
                .build();

        SavedReplyPreviewResponse previewResp = SavedReplyPreviewResponse.builder()
                .templateId("TPL-001")
                .templateName("Greeting")
                .rawBody("Hello {{requester.firstName}}")
                .renderedBody("Hello Alice")
                .resolvedPlaceholders(List.of("requester.firstName"))
                .contextCompatible(true)
                .build();

        when(service.previewSavedReply(eq("TPL-001"), any(), any(), anyBoolean(), any()))
                .thenReturn(previewResp);

        mockMvc.perform(post("/api/v1/support/saved-replies/TPL-001/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renderedBody").value("Hello Alice"))
                .andExpect(jsonPath("$.contextCompatible").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/support/saved-replies/{templateId}/favorite returns 200 OK")
    void testToggleFavorite() throws Exception {
        SupportSavedReplyDto favDto = SupportSavedReplyDto.builder()
                .templateId("TPL-001")
                .favorite(true)
                .build();

        when(service.toggleFavorite(eq("TPL-001"), anyLong()))
                .thenReturn(favDto);

        mockMvc.perform(post("/api/v1/support/saved-replies/TPL-001/favorite")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorite").value(true));
    }

    @Test
    @DisplayName("POST /api/v1/support/saved-replies/{templateId}/use returns 200 OK")
    void testRecordUsage() throws Exception {
        mockMvc.perform(post("/api/v1/support/saved-replies/TPL-001/use")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateId").value("TPL-001"))
                .andExpect(jsonPath("$.recorded").value(true));
    }
}
