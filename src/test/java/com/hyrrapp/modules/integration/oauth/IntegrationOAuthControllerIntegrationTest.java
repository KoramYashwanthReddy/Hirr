package com.hyrrapp.modules.integration.oauth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.oauth.dto.OAuthCallbackRequest;
import com.hyrrapp.modules.integration.oauth.dto.OAuthInitiateRequest;
import com.hyrrapp.modules.integration.oauth.entity.IntegrationExternalAccount;
import com.hyrrapp.modules.integration.oauth.model.ExternalAccountStatus;
import com.hyrrapp.modules.integration.oauth.repository.IntegrationExternalAccountRepository;
import com.hyrrapp.modules.integration.oauth.repository.IntegrationOAuthTransactionRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IntegrationOAuthControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private IntegrationProviderRepository providerRepository;

    @Autowired
    private IntegrationInstanceRepository instanceRepository;

    @Autowired
    private IntegrationExternalAccountRepository externalAccountRepository;

    @Autowired
    private IntegrationOAuthTransactionRepository transactionRepository;

    private User adminUser;
    private Company company;
    private IntegrationInstance instance;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String uuid = UUID.randomUUID().toString().substring(0, 8);
        adminUser = userRepository.save(User.builder()
                .email("oauth-admin-" + uuid + "@hyrrapp.com")
                .password("Password123!")
                .firstName("OAuth")
                .lastName("Admin")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        company = companyRepository.save(Company.builder()
                .name("OAuth Test Corp " + uuid)
                .domain("oauth" + uuid + ".com")
                .status("ACTIVE")
                .build());

        IntegrationProvider provider = providerRepository.findByProviderId("github")
                .orElseGet(() -> providerRepository.save(IntegrationProvider.builder()
                        .providerId("github")
                        .name("GitHub Sync")
                        .category(IntegrationCategory.PRODUCTIVITY_STORAGE)
                        .authType(IntegrationAuthType.OAUTH2)
                        .supportedScopes("PLATFORM,COMPANY,PERSONAL_USER")
                        .status("ACTIVE")
                        .build()));

        instance = instanceRepository.save(IntegrationInstance.builder()
                .instanceKey("inst-oauth-" + uuid)
                .providerId("github")
                .name("GitHub Integration")
                .scope(IntegrationScope.COMPANY)
                .companyId(company.getId())
                .status(IntegrationLifecycleState.NOT_CONFIGURED)
                .createdBy(adminUser.getEmail())
                .updatedBy(adminUser.getEmail())
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/oauth/initiate should return valid authorizationUrl and unpredictable state")
    void testInitiateOAuthEndpoint() throws Exception {
        OAuthInitiateRequest req = OAuthInitiateRequest.builder()
                .instanceId(instance.getId())
                .providerId("github")
                .build();

        mockMvc.perform(post("/api/v1/integrations/oauth/initiate")
                        .with(user(UserPrincipal.create(adminUser)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.providerId").value("github"))
                .andExpect(jsonPath("$.data.state").isString())
                .andExpect(jsonPath("$.data.authorizationUrl").value(containsString("https://github.com/login/oauth/authorize")))
                .andExpect(jsonPath("$.data.authorizationUrl").value(containsString("code_challenge=")))
                // Crucial security check: Client secrets or code verifiers must never appear in response
                .andExpect(jsonPath("$.data.clientSecret").doesNotExist())
                .andExpect(jsonPath("$.data.codeVerifier").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/v1/integrations/oauth/instances/{id}/account should return 200 with external account metadata")
    void testGetExternalAccountEndpoint() throws Exception {
        // Pre-create external account link
        externalAccountRepository.save(IntegrationExternalAccount.builder()
                .instanceId(instance.getId())
                .providerId("github")
                .externalAccountId("octocat-12345")
                .displayName("octocat")
                .email("octocat@github.com")
                .grantedScopes("read:user repo")
                .status(ExternalAccountStatus.CONNECTED)
                .build());

        mockMvc.perform(get("/api/v1/integrations/oauth/instances/{id}/account", instance.getId())
                        .with(user(UserPrincipal.create(adminUser))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.instanceId").value(instance.getId()))
                .andExpect(jsonPath("$.data.displayName").value("octocat"))
                .andExpect(jsonPath("$.data.status").value("CONNECTED"))
                // Tokens must never appear in metadata endpoint
                .andExpect(jsonPath("$.data.accessToken").doesNotExist())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/oauth/callback with invalid state should be rejected with 400 Bad Request")
    void testCallbackWithInvalidStateRejected() throws Exception {
        OAuthCallbackRequest req = OAuthCallbackRequest.builder()
                .state("invalid-unrecognized-state")
                .code("some-code")
                .build();

        mockMvc.perform(post("/api/v1/integrations/oauth/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("Invalid or unknown OAuth transaction state")));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/oauth/callback browser redirect with invalid state redirects to error page")
    void testBrowserCallbackRedirectsOnError() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/oauth/callback")
                        .param("state", "bogus-state")
                        .param("code", "some-code"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/app/integrations/index.html?oauth_status=error*"));
    }

    @Test
    @DisplayName("Unauthenticated request to initiate OAuth should be rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        OAuthInitiateRequest req = OAuthInitiateRequest.builder()
                .providerId("github")
                .build();

        mockMvc.perform(post("/api/v1/integrations/oauth/initiate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }
}
