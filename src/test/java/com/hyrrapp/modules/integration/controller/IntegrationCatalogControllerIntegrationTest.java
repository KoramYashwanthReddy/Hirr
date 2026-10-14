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
import com.hyrrapp.modules.integration.dto.ChangeProviderStatusRequest;
import com.hyrrapp.modules.integration.dto.CreateProviderRequest;
import com.hyrrapp.modules.integration.dto.UpdateProviderRequest;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ProviderLifecycleStatus;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.service.IntegrationProviderService;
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

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class IntegrationCatalogControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private IntegrationProviderRepository providerRepository;

    @Autowired
    private IntegrationProviderService providerService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;
    private String companyAdminToken;
    private String regularUserToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyMemberRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();
        providerRepository.deleteAll();

        // 1. Create Super Admin
        User superAdmin = User.builder()
                .email("catalog-admin@hyrrapp.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();
        superAdmin = userRepository.save(superAdmin);
        adminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));

        // 2. Create Company & Company Admin
        Company company = Company.builder()
                .name("Acme Corp")
                .domain("acme.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build();
        company = companyRepository.save(company);

        User compAdmin = User.builder()
                .email("comp-admin@acme.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Company")
                .lastName("Admin")
                .name("Company Admin")
                .role(Role.USER)
                .active(true)
                .build();
        compAdmin = userRepository.save(compAdmin);

        CompanyMember cm = CompanyMember.builder()
                .company(company)
                .user(compAdmin)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build();
        companyMemberRepository.save(cm);
        companyAdminToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(compAdmin));

        // 3. Create Regular User
        User regUser = User.builder()
                .email("candidate@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .firstName("Candidate")
                .lastName("User")
                .name("Candidate User")
                .role(Role.USER)
                .active(true)
                .build();
        regUser = userRepository.save(regUser);
        regularUserToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regUser));

        // Seed default providers
        providerService.initializeDefaultProviders();
    }

    @Test
    @DisplayName("GET /api/v1/integrations/catalog - Authenticated user can search and filter catalog")
    void testGetCatalogSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/catalog")
                        .header("Authorization", "Bearer " + regularUserToken)
                        .param("category", "COMMUNICATIONS")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.items", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.items[0].category", is("COMMUNICATIONS")))
                .andExpect(jsonPath("$.data.currentPage", is(0)));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/catalog/categories - Returns category breakdown with counts")
    void testGetCatalogCategoriesSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/catalog/categories")
                        .header("Authorization", "Bearer " + regularUserToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/catalog/{providerKey} - Returns provider details without secrets")
    void testGetProviderDetailsSuccess() throws Exception {
        // Slack has scopes PLATFORM, COMPANY -> Company Admin is authorized
        mockMvc.perform(get("/api/v1/integrations/catalog/slack")
                        .header("Authorization", "Bearer " + companyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.providerKey", is("slack")))
                .andExpect(jsonPath("$.data.name", containsString("Slack")))
                .andExpect(jsonPath("$.data.connectionSupported", is(true))) // Slack adapter is implemented
                .andExpect(jsonPath("$.data.clientSecret").doesNotExist()) // Never return secrets
                .andExpect(jsonPath("$.data.apiKey").doesNotExist());

        // Google Calendar has scopes COMPANY, PERSONAL_USER -> Candidate user is authorized
        mockMvc.perform(get("/api/v1/integrations/catalog/google-calendar")
                        .header("Authorization", "Bearer " + regularUserToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.providerKey", is("google-calendar")));
    }

    @Test
    @DisplayName("POST /api/v1/integrations/catalog - Platform Admin can register a new provider")
    void testPlatformAdminCanCreateProvider() throws Exception {
        CreateProviderRequest request = CreateProviderRequest.builder()
                .providerKey("notion-workspace")
                .name("Notion Workspace")
                .description("Documentation and knowledge base integration")
                .detailedDescription("Synchronizes meeting notes and candidate assessment logs with Notion databases.")
                .category(IntegrationCategory.PRODUCTIVITY_STORAGE)
                .authType(IntegrationAuthType.OAUTH2)
                .providerType("EXTERNAL_SERVICE")
                .supportedScopes(List.of(IntegrationScope.COMPANY, IntegrationScope.PERSONAL_USER))
                .docsUrl("https://developers.notion.com")
                .websiteUrl("https://notion.so")
                .iconKey("notion")
                .lifecycleStatus(ProviderLifecycleStatus.DRAFT)
                .adapterImplemented(false)
                .build();

        mockMvc.perform(post("/api/v1/integrations/catalog")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.providerKey", is("notion-workspace")))
                .andExpect(jsonPath("$.data.status", is("DRAFT")));
    }

    @Test
    @DisplayName("POST /api/v1/integrations/catalog - Company Admin is forbidden from creating global provider")
    void testCompanyAdminCannotCreateGlobalProvider() throws Exception {
        CreateProviderRequest request = CreateProviderRequest.builder()
                .providerKey("forbidden-tool")
                .name("Forbidden Tool")
                .description("Test tool")
                .category(IntegrationCategory.SYSTEM_INFRASTRUCTURE)
                .authType(IntegrationAuthType.API_KEY)
                .supportedScopes(List.of(IntegrationScope.COMPANY))
                .build();

        mockMvc.perform(post("/api/v1/integrations/catalog")
                        .header("Authorization", "Bearer " + companyAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PUT /api/v1/integrations/catalog/{providerKey} - Platform Admin can update metadata")
    void testPlatformAdminCanUpdateProvider() throws Exception {
        UpdateProviderRequest request = UpdateProviderRequest.builder()
                .name("Slack Workspace Pro")
                .description("Updated real-time alerts for hiring teams")
                .detailedDescription("Detailed description of alerts.")
                .category(IntegrationCategory.COMMUNICATIONS)
                .authType(IntegrationAuthType.OAUTH2)
                .providerType("EXTERNAL_SERVICE")
                .supportedScopes(List.of(IntegrationScope.PLATFORM, IntegrationScope.COMPANY))
                .adapterImplemented(true)
                .build();

        mockMvc.perform(put("/api/v1/integrations/catalog/slack")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.name", is("Slack Workspace Pro")))
                .andExpect(jsonPath("$.data.connectionSupported", is(true))); // adapterImplemented: true && status: ACTIVE
    }

    @Test
    @DisplayName("POST /api/v1/integrations/catalog/{providerKey}/status - Platform Admin can change lifecycle status")
    void testPlatformAdminCanChangeProviderLifecycle() throws Exception {
        ChangeProviderStatusRequest request = ChangeProviderStatusRequest.builder()
                .targetStatus(ProviderLifecycleStatus.DEPRECATED)
                .reason("Migrating to newer communication adapter")
                .build();

        mockMvc.perform(post("/api/v1/integrations/catalog/slack/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.status", is("DEPRECATED")));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/catalog - Unauthenticated request is rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/catalog")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }
}
