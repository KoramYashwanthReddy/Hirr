package com.hyrrapp.modules.integration.apikey;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.apikey.dto.CreateApiKeyRequest;
import com.hyrrapp.modules.integration.apikey.model.ApiKeyScopePermission;
import com.hyrrapp.modules.integration.model.IntegrationScope;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PlatformApiKeyControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String unique = UUID.randomUUID().toString().substring(0, 8);
        adminUser = User.builder()
                .firstName("ApiKey")
                .lastName("Admin")
                .email("apikey-admin-" + unique + "@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build();
        adminUser = userRepository.save(adminUser);
        adminPrincipal = UserPrincipal.create(adminUser);
    }

    @Test
    @DisplayName("POST /api/v1/integrations/api-keys creates key and returns rawApiKey with metadata")
    void testCreateApiKeySuccess() throws Exception {
        CreateApiKeyRequest request = CreateApiKeyRequest.builder()
                .name("Integration Testing Key")
                .description("Used for e2e integration testing")
                .ownershipScope(IntegrationScope.PLATFORM)
                .scopes(Set.of(ApiKeyScopePermission.READ_JOBS, ApiKeyScopePermission.MANAGE_INTEGRATIONS))
                .environment("live")
                .rateLimitPerMinute(120)
                .build();

        mockMvc.perform(post("/api/v1/integrations/api-keys")
                        .with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.rawApiKey", startsWith("hyrr_live_")))
                .andExpect(jsonPath("$.data.metadata.name").value("Integration Testing Key"))
                .andExpect(jsonPath("$.data.metadata.keyIdentifier").isNotEmpty())
                .andExpect(jsonPath("$.data.metadata.keyHash").doesNotExist()) // Never exposed in DTO
                .andExpect(jsonPath("$.data.metadata.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/api-keys lists keys with pagination")
    void testListApiKeys() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/api-keys")
                        .with(user(adminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray());
    }

    @Test
    @DisplayName("Authentication using X-API-Key header works on authenticated endpoints")
    void testAuthenticateWithApiKey() throws Exception {
        // 1. Create API key
        CreateApiKeyRequest request = CreateApiKeyRequest.builder()
                .name("Machine To Machine Key")
                .ownershipScope(IntegrationScope.PLATFORM)
                .scopes(Set.of(ApiKeyScopePermission.READ_JOBS, ApiKeyScopePermission.PLATFORM_ADMIN))
                .environment("live")
                .build();

        String responseStr = mockMvc.perform(post("/api/v1/integrations/api-keys")
                        .with(user(adminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String rawKey = objectMapper.readTree(responseStr).path("data").path("rawApiKey").asText();

        // 2. Perform request using X-API-Key header without user session
        mockMvc.perform(get("/api/v1/integrations/adapters")
                        .header("X-API-Key", rawKey))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Unauthenticated request to create API key returns 401")
    void testCreateApiKeyUnauthenticatedReturns401() throws Exception {
        CreateApiKeyRequest request = CreateApiKeyRequest.builder()
                .name("Anonymous Key")
                .ownershipScope(IntegrationScope.PLATFORM)
                .scopes(Set.of(ApiKeyScopePermission.READ_JOBS))
                .build();

        mockMvc.perform(post("/api/v1/integrations/api-keys")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }
}
