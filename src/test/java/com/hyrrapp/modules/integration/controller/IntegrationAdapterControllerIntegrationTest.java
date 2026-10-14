package com.hyrrapp.modules.integration.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class IntegrationAdapterControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String userToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        User user = userRepository.findByEmail("adapter-test-user@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("adapter-test-user@hyrrapp.com")
                        .firstName("Adapter")
                        .lastName("Tester")
                        .name("Adapter Tester")
                        .password(passwordEncoder.encode("Secret123!"))
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));

        userToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/adapters - Unauthenticated returns 401")
    void testUnauthenticatedReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/adapters"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/integrations/adapters - Lists all runtime executable adapters")
    void testListAdapters() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/adapters")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(4))))
                .andExpect(jsonPath("$.data[*].providerId", hasItems("slack", "greenhouse-ats", "smtp-relay", "openai-screening")));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/adapters/{providerId} - Returns adapter metadata")
    void testGetAdapterMetadata() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/adapters/slack")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.providerId", is("slack")))
                .andExpect(jsonPath("$.data.name", containsString("Slack")))
                .andExpect(jsonPath("$.data.supportedCapabilities", hasItem("TEST_CONNECTION")))
                .andExpect(jsonPath("$.data.configFields", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/adapters/{providerId} - Non-existent provider returns 404")
    void testNonExistentProviderReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/adapters/unknown-vendor-xyz")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/adapters/{providerId}/validate-config - Valid configuration")
    void testValidateConfigSuccess() throws Exception {
        Map<String, Object> config = Map.of(
                "defaultChannel", "#hiring-updates",
                "webhookUrl", "https://hooks.slack.com/services/T123/B456/789"
        );

        mockMvc.perform(post("/api/v1/integrations/adapters/slack/validate-config")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(config)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.valid", is(true)))
                .andExpect(jsonPath("$.data.errors", hasSize(0)));
    }

    @Test
    @DisplayName("POST /api/v1/integrations/adapters/{providerId}/validate-config - Invalid configuration (SSRF blocked)")
    void testValidateConfigFailsForInvalidHost() throws Exception {
        Map<String, Object> config = Map.of(
                "smtpHost", "127.0.0.1",
                "smtpPort", "99999",
                "fromEmail", "bad-email"
        );

        mockMvc.perform(post("/api/v1/integrations/adapters/smtp-relay/validate-config")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(config)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.valid", is(false)))
                .andExpect(jsonPath("$.data.fieldErrors.smtpHost", containsString("Host cannot be localhost")));
    }
}
