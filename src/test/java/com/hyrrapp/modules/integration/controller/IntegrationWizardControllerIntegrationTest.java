package com.hyrrapp.modules.integration.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.dto.WizardRequests.*;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.repository.IntegrationWizardSessionRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class IntegrationWizardControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private IntegrationWizardSessionRepository sessionRepository;

    @Autowired
    private IntegrationInstanceRepository instanceRepository;

    @Autowired
    private IntegrationProviderRepository providerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String userToken;
    private String adminToken;
    private Company testCompany;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        sessionRepository.deleteAll();
        instanceRepository.deleteAll();
        companyMemberRepository.deleteAll();
        companyRepository.deleteAll();
        providerRepository.deleteAll();

        // 1. Create company & user
        testCompany = companyRepository.save(Company.builder()
                .name("Acme Corporation")
                .domain("acme.com")
                .status("ACTIVE")
                .build());

        String userEmail = "wiz-ctrl-" + java.util.UUID.randomUUID().toString().substring(0, 8) + "@acme.com";
        User user = userRepository.save(User.builder()
                .email(userEmail)
                .password(passwordEncoder.encode("SecretPass123!"))
                .firstName("Alice")
                .lastName("Smith")
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(user)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        userToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));

        User admin = userRepository.findByEmail("admin@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .email("admin@hyrrapp.com")
                        .password(passwordEncoder.encode("SecretPass123!"))
                        .firstName("Super")
                        .lastName("Admin")
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));

        adminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(admin));

        // 2. Seed active provider
        providerRepository.save(IntegrationProvider.builder()
                .providerId("slack")
                .name("Slack Notifications")
                .category(IntegrationCategory.COMMUNICATIONS)
                .authType(IntegrationAuthType.API_KEY)
                .supportedScopes("COMPANY,PERSONAL_USER,PLATFORM")
                .supportedCapabilities("MESSAGING_SEND")
                .adapterImplemented(true)
                .status("ACTIVE")
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/wizard/sessions - Unauthenticated should return 401")
    void testCreateSession_Unauthenticated() throws Exception {
        mockMvc.perform(post("/api/v1/integrations/wizard/sessions")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("End-to-end wizard flow through REST API")
    void testEndToEndWizardFlow() throws Exception {
        // Step 1: Create session
        String createResp = mockMvc.perform(post("/api/v1/integrations/wizard/sessions")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.sessionId", notNullValue()))
                .andExpect(jsonPath("$.data.currentStage", is("SELECT_PROVIDER")))
                .andReturn().getResponse().getContentAsString();

        String sessionId = objectMapper.readTree(createResp).path("data").path("sessionId").asText();

        // Step 2: Select Provider
        SelectProviderRequest selectProviderReq = SelectProviderRequest.builder()
                .providerId("slack")
                .build();

        mockMvc.perform(put("/api/v1/integrations/wizard/sessions/" + sessionId + "/provider")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selectProviderReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerId", is("slack")))
                .andExpect(jsonPath("$.data.currentStage", is("SELECT_SCOPE")));

        // Step 3: Select Scope
        SelectScopeRequest selectScopeReq = SelectScopeRequest.builder()
                .scope(IntegrationScope.COMPANY)
                .companyId(testCompany.getId())
                .build();

        mockMvc.perform(put("/api/v1/integrations/wizard/sessions/" + sessionId + "/scope")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selectScopeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scope", is("COMPANY")))
                .andExpect(jsonPath("$.data.currentStage", is("REVIEW_REQUIREMENTS")));

        // Step 4: Get Requirements
        mockMvc.perform(get("/api/v1/integrations/wizard/sessions/" + sessionId + "/requirements")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providerId", is("slack")))
                .andExpect(jsonPath("$.data.adapterImplemented", is(true)));

        // Step 5: Submit Configuration
        SubmitConfigurationRequest configReq = SubmitConfigurationRequest.builder()
                .instanceName("Company Slack Alerts")
                .configuration(Map.of("defaultChannel", "#alerts"))
                .build();

        mockMvc.perform(put("/api/v1/integrations/wizard/sessions/" + sessionId + "/configuration")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(configReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStage", is("AUTHORIZE_PROVIDER")));

        // Step 6: Authorize
        AuthorizeRequest authReq = AuthorizeRequest.builder()
                .credentials(Map.of("apiKey", "xoxb-valid-test-key-123"))
                .build();

        mockMvc.perform(post("/api/v1/integrations/wizard/sessions/" + sessionId + "/authorize")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(authReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorizationStatus", is("AUTHORIZED")))
                .andExpect(jsonPath("$.data.currentStage", is("VALIDATE_CONNECTION")));

        // Step 7: Validate
        mockMvc.perform(post("/api/v1/integrations/wizard/sessions/" + sessionId + "/validate")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.validationStatus", is("VALIDATED")))
                .andExpect(jsonPath("$.data.currentStage", is("REVIEW_CONFIRM")));

        // Step 8: Complete
        CompleteSetupRequest completeReq = CompleteSetupRequest.builder()
                .instanceName("Company Slack Alerts")
                .confirmed(true)
                .build();

        mockMvc.perform(post("/api/v1/integrations/wizard/sessions/" + sessionId + "/complete")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(completeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("COMPLETED")))
                .andExpect(jsonPath("$.data.completedInstanceId", notNullValue()));
    }

    @Test
    @DisplayName("DELETE /api/v1/integrations/wizard/sessions/{sessionId} - Cancel session")
    void testCancelSession() throws Exception {
        String createResp = mockMvc.perform(post("/api/v1/integrations/wizard/sessions")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String sessionId = objectMapper.readTree(createResp).path("data").path("sessionId").asText();

        mockMvc.perform(delete("/api/v1/integrations/wizard/sessions/" + sessionId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)));

        // Verification: fetching cancelled session returns status CANCELLED
        mockMvc.perform(get("/api/v1/integrations/wizard/sessions/" + sessionId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status", is("CANCELLED")));
    }
}
