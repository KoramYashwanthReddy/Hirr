package com.hyrrapp.modules.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.dto.AuthResponse;
import com.hyrrapp.modules.auth.dto.OAuthCallbackRequest;
import com.hyrrapp.modules.auth.dto.OAuthInitResponse;
import com.hyrrapp.modules.auth.dto.UserResponse;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.service.OAuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class OAuthControllerTest {

    @Mock
    private OAuthService oAuthService;

    @InjectMocks
    private OAuthController oAuthController;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(oAuthController)
                .setControllerAdvice(new com.hyrrapp.common.exception.GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/auth/oauth/{provider}/url - Should return OAuth init response")
    void testGetAuthUrl() throws Exception {
        OAuthInitResponse initResponse = OAuthInitResponse.builder()
                .authUrl("https://accounts.google.com/o/oauth2/v2/auth?test=1")
                .state("test-state-123")
                .provider(OAuthProvider.GOOGLE)
                .build();

        when(oAuthService.getAuthUrl(eq(OAuthProvider.GOOGLE), anyString())).thenReturn(initResponse);

        mockMvc.perform(get("/api/auth/oauth/google/url"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("GOOGLE"))
                .andExpect(jsonPath("$.data.authUrl").value("https://accounts.google.com/o/oauth2/v2/auth?test=1"))
                .andExpect(jsonPath("$.data.state").value("test-state-123"));
    }

    @Test
    @DisplayName("GET /api/auth/oauth/{provider} - Browser HTML navigation should redirect 302 Found")
    void testInitiateOAuthBrowserRedirect() throws Exception {
        OAuthInitResponse initResponse = OAuthInitResponse.builder()
                .authUrl("https://accounts.google.com/o/oauth2/v2/auth?test=1")
                .state("test-state-123")
                .provider(OAuthProvider.GOOGLE)
                .build();

        when(oAuthService.getAuthUrl(eq(OAuthProvider.GOOGLE), anyString())).thenReturn(initResponse);

        mockMvc.perform(get("/api/auth/oauth/google")
                        .header("Accept", "text/html,application/xhtml+xml"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://accounts.google.com/o/oauth2/v2/auth?test=1"));
    }

    @Test
    @DisplayName("GET /api/auth/oauth/{provider} - JSON client should return 200 OK")
    void testInitiateOAuthJsonResponse() throws Exception {
        OAuthInitResponse initResponse = OAuthInitResponse.builder()
                .authUrl("https://accounts.google.com/o/oauth2/v2/auth?test=1")
                .state("test-state-123")
                .provider(OAuthProvider.GOOGLE)
                .build();

        when(oAuthService.getAuthUrl(eq(OAuthProvider.GOOGLE), anyString())).thenReturn(initResponse);

        mockMvc.perform(get("/api/auth/oauth/google")
                        .header("Accept", "application/json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.provider").value("GOOGLE"));
    }

    @Test
    @DisplayName("GET /api/auth/oauth/{provider}/callback - Should handle query params and process callback")
    void testHandleGetCallback() throws Exception {
        UserResponse user = UserResponse.builder()
                .id(1L)
                .email("user@example.com")
                .role(Role.USER)
                .build();

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken("jwt-token-123")
                .refreshToken("refresh-token-123")
                .user(user)
                .build();

        when(oAuthService.processCallback(eq(OAuthProvider.GOOGLE), eq("test-code"), eq("test-state"),
                any(HttpServletRequest.class), nullable(String.class)))
                .thenReturn(authResponse);

        mockMvc.perform(get("/api/auth/oauth/google/callback")
                        .param("code", "test-code")
                        .param("state", "test-state"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-token-123"))
                .andExpect(jsonPath("$.data.user.email").value("user@example.com"));
    }

    @Test
    @DisplayName("POST /api/auth/oauth/{provider}/callback - Should handle query params and process callback")
    void testHandlePostProviderCallbackWithQueryParams() throws Exception {
        UserResponse user = UserResponse.builder()
                .id(2L)
                .email("employer@example.com")
                .role(Role.COMPANY_OWNER)
                .build();

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken("jwt-token-post-123")
                .refreshToken("refresh-token-post-123")
                .user(user)
                .build();

        when(oAuthService.processCallback(eq(OAuthProvider.GOOGLE), eq("post-auth-code"), eq("post-state-val"),
                any(HttpServletRequest.class), nullable(String.class)))
                .thenReturn(authResponse);

        // Frontend sends: POST /api/auth/oauth/google/callback?code=post-auth-code&state=post-state-val
        mockMvc.perform(post("/api/auth/oauth/google/callback")
                        .param("code", "post-auth-code")
                        .param("state", "post-state-val")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-token-post-123"))
                .andExpect(jsonPath("$.data.user.email").value("employer@example.com"));
    }

    @Test
    @DisplayName("POST /api/auth/oauth/{provider}/callback - Should handle JSON body")
    void testHandlePostProviderCallbackWithJsonBody() throws Exception {
        OAuthCallbackRequest body = OAuthCallbackRequest.builder()
                .code("json-auth-code")
                .state("json-state-val")
                .provider(OAuthProvider.GOOGLE)
                .build();

        UserResponse user = UserResponse.builder()
                .id(3L)
                .email("user@example.com")
                .role(Role.USER)
                .build();

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken("jwt-token-body-123")
                .refreshToken("refresh-token-body-123")
                .user(user)
                .build();

        when(oAuthService.processCallback(eq(OAuthProvider.GOOGLE), eq("json-auth-code"), eq("json-state-val"),
                any(HttpServletRequest.class), nullable(String.class)))
                .thenReturn(authResponse);

        mockMvc.perform(post("/api/auth/oauth/google/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-token-body-123"));
    }

    @Test
    @DisplayName("POST /api/auth/oauth/{provider}/callback - Missing code or state should throw BadRequest")
    void testHandlePostProviderCallbackMissingParams() throws Exception {
        // Missing state
        mockMvc.perform(post("/api/auth/oauth/google/callback")
                        .param("code", "code-only")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        // Missing code
        mockMvc.perform(post("/api/auth/oauth/google/callback")
                        .param("state", "state-only")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/auth/oauth/callback - Legacy endpoint with body should process callback")
    void testHandlePostCallbackLegacy() throws Exception {
        OAuthCallbackRequest body = OAuthCallbackRequest.builder()
                .code("legacy-code")
                .state("legacy-state")
                .provider(OAuthProvider.GOOGLE)
                .build();

        UserResponse user = UserResponse.builder()
                .id(4L)
                .email("legacy@example.com")
                .role(Role.USER)
                .build();

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken("jwt-legacy-123")
                .refreshToken("refresh-legacy-123")
                .user(user)
                .build();

        when(oAuthService.processCallback(eq(OAuthProvider.GOOGLE), eq("legacy-code"), eq("legacy-state"),
                any(HttpServletRequest.class), nullable(String.class)))
                .thenReturn(authResponse);

        mockMvc.perform(post("/api/auth/oauth/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-legacy-123"));
    }
}
