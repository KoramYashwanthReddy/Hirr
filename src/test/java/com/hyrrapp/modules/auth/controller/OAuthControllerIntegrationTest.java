package com.hyrrapp.modules.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.dto.OAuthCallbackRequest;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OAuthControllerIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private com.hyrrapp.modules.auth.service.OAuthService oAuthService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        org.mockito.Mockito.when(oAuthService.getAuthUrl(org.mockito.ArgumentMatchers.any(OAuthProvider.class), org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(call -> com.hyrrapp.modules.auth.dto.OAuthInitResponse.builder()
                        .provider(call.getArgument(0))
                        .state("test-state")
                        .authUrl("https://accounts.example.com/authorize")
                        .build());
    }

    @Test
    @DisplayName("GET /api/auth/oauth/google - Should return authorization URL and state")
    void testGetGoogleAuthUrl() throws Exception {
        mockMvc.perform(get("/api/auth/oauth/google/url"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data.state").exists())
                .andExpect(jsonPath("$.data.authUrl").exists());
    }

    @Test
    @DisplayName("GET /api/auth/oauth/microsoft - Should return authorization URL and state")
    void testGetMicrosoftAuthUrl() throws Exception {
        mockMvc.perform(get("/api/auth/oauth/microsoft/url"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("MICROSOFT"))
                .andExpect(jsonPath("$.data.state").exists())
                .andExpect(jsonPath("$.data.authUrl").exists());
    }

    @Test
    @DisplayName("POST /api/auth/oauth/callback - Should validate request fields")
    void testPostCallbackValidation() throws Exception {
        OAuthCallbackRequest invalidReq = OAuthCallbackRequest.builder().build();

        mockMvc.perform(post("/api/auth/oauth/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }
}
