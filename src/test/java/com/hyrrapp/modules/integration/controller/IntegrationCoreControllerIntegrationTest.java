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
import com.hyrrapp.modules.integration.dto.ChangeInstanceStatusRequest;
import com.hyrrapp.modules.integration.dto.CreateIntegrationInstanceRequest;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationActivityLogRepository;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class IntegrationCoreControllerIntegrationTest {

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
    private IntegrationInstanceRepository instanceRepository;

    @Autowired
    private IntegrationActivityLogRepository activityLogRepository;

    @Autowired
    private IntegrationProviderService providerService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User superAdminUser;
    private User companyAdminUserA;
    private User companyAdminUserB;

    private Company companyA;
    private Company companyB;

    private String superAdminToken;
    private String companyAdminTokenA;
    private String companyAdminTokenB;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        activityLogRepository.deleteAll();
        instanceRepository.deleteAll();
        companyMemberRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        // Seed default providers if empty
        providerService.initializeDefaultProviders();

        companyA = companyRepository.save(Company.builder()
                .name("Alpha Tech Inc")
                .domain("alphatech.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Solutions")
                .domain("betasolutions.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        superAdminUser = userRepository.save(User.builder()
                .email("core-superadmin@hyrrapp.com")
                .firstName("Core")
                .lastName("SuperAdmin")
                .name("Core SuperAdmin")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdminUser));

        companyAdminUserA = userRepository.save(User.builder()
                .email("admin@alphatech.com")
                .firstName("Alpha")
                .lastName("Admin")
                .name("Alpha Admin")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.USER)
                .active(true)
                .build());
        companyMemberRepository.save(CompanyMember.builder()
                .user(companyAdminUserA)
                .company(companyA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        companyAdminTokenA = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminUserA));

        companyAdminUserB = userRepository.save(User.builder()
                .email("admin@betasolutions.com")
                .firstName("Beta")
                .lastName("Admin")
                .name("Beta Admin")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.USER)
                .active(true)
                .build());
        companyMemberRepository.save(CompanyMember.builder()
                .user(companyAdminUserB)
                .company(companyB)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
        companyAdminTokenB = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminUserB));
    }

    @Test
    @DisplayName("Unauthenticated request to /api/v1/integrations/providers must return 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/providers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("SuperAdmin can list provider catalog")
    void testSuperAdminListProviders() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/providers")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.data[?(@.providerId == 'slack')].name").value(hasItem("Slack Workspace Notifications")));
    }

    @Test
    @DisplayName("Company Admin creates integration instance successfully")
    void testCreateIntegrationInstance() throws Exception {
        CreateIntegrationInstanceRequest request = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Alpha Slack Alerts")
                .scope(IntegrationScope.COMPANY)
                .configMetadata("{\"channel\":\"#recruiting\"}")
                .build();

        mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.providerId").value("slack"))
                .andExpect(jsonPath("$.data.name").value("Alpha Slack Alerts"))
                .andExpect(jsonPath("$.data.status").value("NOT_CONFIGURED"))
                .andExpect(jsonPath("$.data.companyId").value(companyA.getId()));
    }

    @Test
    @DisplayName("Valid status transition and activity tracking")
    void testLifecycleTransitionAndActivity() throws Exception {
        // 1. Create instance
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Lifecycle Test Slack")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        // 2. Transition NOT_CONFIGURED -> CONFIGURING (valid)
        ChangeInstanceStatusRequest changeReq = ChangeInstanceStatusRequest.builder()
                .targetStatus(IntegrationLifecycleState.CONFIGURING)
                .reason("Starting setup of Slack webhook URL")
                .build();

        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/status")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(changeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIGURING"))
                .andExpect(jsonPath("$.data.statusMessage").value("Starting setup of Slack webhook URL"));

        // 3. Inspect Activity Logs
        mockMvc.perform(get("/api/v1/integrations/instances/" + instanceId + "/activity")
                        .header("Authorization", "Bearer " + companyAdminTokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$.data[0].newStatus").value("CONFIGURING"));
    }

    @Test
    @DisplayName("Invalid status transition rejected with 400 Bad Request")
    void testInvalidLifecycleTransitionRejected() throws Exception {
        // Create instance in NOT_CONFIGURED
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Invalid Transition Test")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        // Attempt illegal transition: NOT_CONFIGURED -> CONNECTED directly
        ChangeInstanceStatusRequest illegalReq = ChangeInstanceStatusRequest.builder()
                .targetStatus(IntegrationLifecycleState.CONNECTED)
                .reason("Trying to bypass auth")
                .build();

        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/status")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(illegalReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message", containsString("Invalid integration lifecycle transition")));
    }

    @Test
    @DisplayName("Cross-tenant security: Company B cannot access Company A's integration")
    void testCrossTenantIsolation() throws Exception {
        // Company A creates an instance
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Company A Secret Channel")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        // Company B tries to view Company A's instance -> must return 404 (no information disclosure)
        mockMvc.perform(get("/api/v1/integrations/instances/" + instanceId)
                        .header("Authorization", "Bearer " + companyAdminTokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Company Admin retrieves ownership metadata successfully")
    void testRetrieveOwnershipMetadata() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Alpha Ownership Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        mockMvc.perform(get("/api/v1/integrations/instances/" + instanceId + "/ownership")
                        .header("Authorization", "Bearer " + companyAdminTokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.instanceId").value(instanceId))
                .andExpect(jsonPath("$.data.scope").value("COMPANY"))
                .andExpect(jsonPath("$.data.companyName").value("Alpha Tech Inc"))
                .andExpect(jsonPath("$.data.invariantsValid").value(true))
                .andExpect(jsonPath("$.data.canTransfer").value(true));
    }

    @Test
    @DisplayName("Cross-company ownership metadata request returns 404")
    void testCrossCompanyOwnershipMetadataBlocked() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Alpha Private Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        mockMvc.perform(get("/api/v1/integrations/instances/" + instanceId + "/ownership")
                        .header("Authorization", "Bearer " + companyAdminTokenB))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("SuperAdmin successfully transfers ownership between companies")
    void testTransferOwnershipBySuperAdmin() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Transferable Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        com.hyrrapp.modules.integration.dto.TransferOwnershipRequest transferReq =
                com.hyrrapp.modules.integration.dto.TransferOwnershipRequest.builder()
                        .targetScope(IntegrationScope.COMPANY)
                        .targetCompanyId(companyB.getId())
                        .reason("Transferring to Beta Solutions tenant")
                        .build();

        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/transfer-ownership")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transferReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(companyB.getId()))
                .andExpect(jsonPath("$.data.companyName").value("Beta Solutions"))
                .andExpect(jsonPath("$.data.invariantsValid").value(true));
    }

    @Test
    @DisplayName("Verify ownership integrity endpoint succeeds with invariants status")
    void testVerifyOwnershipIntegrity() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Audit Verify Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/verify-ownership")
                        .header("Authorization", "Bearer " + companyAdminTokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.invariantsValid").value(true));
    }

    @Test
    @DisplayName("Module 07: Validate connection endpoint executes validation and updates health")
    void testValidateConnectionEndpoint() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Validation Test Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/validate")
                        .header("Authorization", "Bearer " + companyAdminTokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.instanceId").value(instanceId))
                .andExpect(jsonPath("$.data.checkedAt").isNotEmpty());
    }

    @Test
    @DisplayName("Module 07: Disconnect integration endpoint transitions state to DISCONNECTED")
    void testDisconnectEndpoint() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Disconnect Test Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        IntegrationInstance inst = instanceRepository.findById(instanceId).orElseThrow();
        inst.setStatus(IntegrationLifecycleState.CONNECTED);
        instanceRepository.save(inst);

        com.hyrrapp.modules.integration.dto.DisconnectIntegrationRequest disconnectReq =
                com.hyrrapp.modules.integration.dto.DisconnectIntegrationRequest.builder()
                        .reason("End of trial")
                        .revokeExternalTokens(true)
                        .build();

        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/disconnect")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(disconnectReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DISCONNECTED"))
                .andExpect(jsonPath("$.data.enabled").value(false));
    }

    @Test
    @DisplayName("Module 07: Disable and Enable endpoints manage administrative availability")
    void testEnableDisableEndpoints() throws Exception {
        CreateIntegrationInstanceRequest createReq = CreateIntegrationInstanceRequest.builder()
                .providerId("slack")
                .name("Enable/Disable Test Instance")
                .scope(IntegrationScope.COMPANY)
                .build();

        String createResponse = mockMvc.perform(post("/api/v1/integrations/instances")
                        .header("Authorization", "Bearer " + companyAdminTokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Number instanceIdNum = com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id");
        Long instanceId = instanceIdNum.longValue();

        IntegrationInstance inst = instanceRepository.findById(instanceId).orElseThrow();
        inst.setStatus(IntegrationLifecycleState.CONNECTED);
        instanceRepository.save(inst);

        // 1. Disable
        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/disable?reason=Testing")
                        .header("Authorization", "Bearer " + companyAdminTokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"))
                .andExpect(jsonPath("$.data.enabled").value(false));

        // 2. Enable
        mockMvc.perform(post("/api/v1/integrations/instances/" + instanceId + "/enable")
                        .header("Authorization", "Bearer " + companyAdminTokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONNECTED"))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }
}

