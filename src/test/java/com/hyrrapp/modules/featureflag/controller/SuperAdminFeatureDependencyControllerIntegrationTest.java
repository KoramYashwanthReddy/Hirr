package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateFeatureDependencyRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureDependencyRequest;
import com.hyrrapp.modules.featureflag.dto.ValidateDependencyRequest;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.AfterEach;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminFeatureDependencyControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureFlagDependencyHistoryRepository dependencyHistoryRepository;

    @Autowired
    private FeatureFlagDependencyRepository dependencyRepository;

    @Autowired
    private FeatureFlagCompanyOverrideHistoryRepository overrideHistoryRepository;

    @Autowired
    private FeatureFlagCompanyOverrideRepository overrideRepository;

    @Autowired
    private FeatureFlagScheduleHistoryRepository scheduleHistoryRepository;

    @Autowired
    private FeatureFlagScheduleRepository scheduleRepository;

    @Autowired
    private FeatureFlagRolloutRepository rolloutRepository;

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String superAdminToken;
    private String normalUserToken;
    private FeatureFlag flagA;
    private FeatureFlag flagB;
    private FeatureFlag flagC;
    private Environment productionEnv;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        cleanupDatabase();

        // 1. Super Admin User
        User superAdmin = User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("superadmin_dep@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build();
        userRepository.save(superAdmin);
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));

        // 2. Normal User
        User normalUser = User.builder()
                .firstName("Normal")
                .lastName("User")
                .email("user_dep@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build();
        userRepository.save(normalUser);
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Environment
        productionEnv = environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build());

        // 4. Feature Flags
        flagA = featureFlagRepository.save(FeatureFlag.builder()
                .name("AI Candidate Matcher")
                .flagKey("AI_CANDIDATE_MATCHER_DEP")
                .category("AI")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        flagB = featureFlagRepository.save(FeatureFlag.builder()
                .name("Core AI Engine")
                .flagKey("CORE_AI_ENGINE_DEP")
                .category("CORE")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        flagC = featureFlagRepository.save(FeatureFlag.builder()
                .name("Vector Database Indexer")
                .flagKey("VECTOR_DB_INDEXER_DEP")
                .category("INFRA")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .featureFlag(flagA)
                .environment(productionEnv)
                .enabled(true)
                .build());

        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .featureFlag(flagB)
                .environment(productionEnv)
                .enabled(true)
                .build());
    }

    @AfterEach
    void tearDown() {
        cleanupDatabase();
    }

    private void cleanupDatabase() {
        dependencyHistoryRepository.deleteAll();
        dependencyRepository.deleteAll();
        overrideHistoryRepository.deleteAll();
        overrideRepository.deleteAll();
        scheduleHistoryRepository.deleteAll();
        scheduleRepository.deleteAll();
        rolloutRepository.deleteAll();
        ruleRepository.deleteAll();
        configRepository.deleteAll();
        featureFlagRepository.deleteAll();
        environmentRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();
    }

    @Test
    @DisplayName("Reject unauthenticated access to feature dependencies API (401 Unauthorized)")
    void shouldRejectUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-dependencies"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Reject non-super-admin user access (403 Forbidden)")
    void shouldRejectNonSuperAdminAccess() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-dependencies")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Super admin can create, read, update, deactivate, and query dependencies")
    void shouldSupportFullDependencyLifecycleForSuperAdmin() throws Exception {
        // 1. Create dependency: Flag A requires Flag B
        CreateFeatureDependencyRequest createRequest = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(flagA.getId())
                .requiredFlagId(flagB.getId())
                .description("Matcher requires Core AI Engine")
                .build();

        String createRes = mockMvc.perform(post("/api/super-admin/feature-dependencies")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.dependentFlagKey").value("AI_CANDIDATE_MATCHER_DEP"))
                .andExpect(jsonPath("$.data.requiredFlagKey").value("CORE_AI_ENGINE_DEP"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andReturn().getResponse().getContentAsString();

        Long depId = objectMapper.readTree(createRes).get("data").get("id").asLong();

        // 2. Get dependency by ID
        mockMvc.perform(get("/api/super-admin/feature-dependencies/" + depId)
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(depId))
                .andExpect(jsonPath("$.data.description").value("Matcher requires Core AI Engine"));

        // 3. Update dependency
        UpdateFeatureDependencyRequest updateRequest = UpdateFeatureDependencyRequest.builder()
                .description("Updated description for AI dependency")
                .status(DependencyStatus.ACTIVE)
                .build();

        mockMvc.perform(put("/api/super-admin/feature-dependencies/" + depId)
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("Updated description for AI dependency"));

        // 4. Validate dependency (check self-dependency rejected)
        ValidateDependencyRequest selfDepReq = ValidateDependencyRequest.builder()
                .dependentFlagId(flagA.getId())
                .requiredFlagId(flagA.getId())
                .build();

        mockMvc.perform(post("/api/super-admin/feature-dependencies/validate")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(selfDepReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(false))
                .andExpect(jsonPath("$.data.message").value(containsString("cannot depend on itself")));

        // 5. Query dependencies for feature A
        mockMvc.perform(get("/api/super-admin/feature-dependencies/features/" + flagA.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].requiredFlagKey").value("CORE_AI_ENGINE_DEP"));

        // 6. Query dependents for feature B
        mockMvc.perform(get("/api/super-admin/feature-dependencies/features/" + flagB.getId() + "/dependents")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].dependentFlagKey").value("AI_CANDIDATE_MATCHER_DEP"));

        // 7. Preview evaluation for Flag A
        mockMvc.perform(get("/api/super-admin/feature-dependencies/features/" + flagA.getId() + "/preview")
                        .param("environmentKey", "production")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").isBoolean())
                .andExpect(jsonPath("$.data.requiredDependencies", hasSize(1)));

        // 8. Get Stats
        mockMvc.perform(get("/api/super-admin/feature-dependencies/stats")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalDependencies").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.activeDependencies").value(greaterThanOrEqualTo(1)));

        // 9. Get History
        mockMvc.perform(get("/api/super-admin/feature-dependencies/" + depId + "/history")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(1))));

        // 10. Deactivate dependency
        mockMvc.perform(post("/api/super-admin/feature-dependencies/" + depId + "/deactivate")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        // 11. Delete dependency
        mockMvc.perform(delete("/api/super-admin/feature-dependencies/" + depId + "?permanent=true")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Reject circular dependency creation via REST API (400 Bad Request)")
    void shouldRejectCircularDependencyCreationViaApi() throws Exception {
        // Create A -> B
        CreateFeatureDependencyRequest reqAtoB = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(flagA.getId())
                .requiredFlagId(flagB.getId())
                .description("A requires B")
                .build();

        mockMvc.perform(post("/api/super-admin/feature-dependencies")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqAtoB)))
                .andExpect(status().isCreated());

        // Attempt B -> A (Cycle)
        CreateFeatureDependencyRequest reqBtoA = CreateFeatureDependencyRequest.builder()
                .dependentFlagId(flagB.getId())
                .requiredFlagId(flagA.getId())
                .description("B requires A (illegal cycle)")
                .build();

        mockMvc.perform(post("/api/super-admin/feature-dependencies")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reqBtoA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Circular dependency detected")));
    }
}
