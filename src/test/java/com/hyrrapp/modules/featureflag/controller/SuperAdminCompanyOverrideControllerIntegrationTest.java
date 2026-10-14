package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateCompanyOverrideRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateCompanyOverrideRequest;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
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

import java.time.Instant;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminCompanyOverrideControllerIntegrationTest {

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

    @Autowired(required = false)
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private String superAdminToken;
    private String normalUserToken;
    private FeatureFlag testFlag;
    private Environment testEnv;
    private Company testCompany;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        if (jdbcTemplate != null) {
            try {
                jdbcTemplate.execute("DELETE FROM feature_evaluation_events");
                jdbcTemplate.execute("DELETE FROM feature_evaluation_daily_aggregates");
                jdbcTemplate.execute("DELETE FROM feature_audit_logs");
            } catch (Exception ignored) {}
        }

        // Teardown with strict foreign-key order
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

        // 1. Super Admin
        User superAdmin = userRepository.findByEmail("superadmin_override@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Super")
                        .lastName("Admin")
                        .email("superadmin_override@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));

        // 2. Normal User
        User normalUser = userRepository.findByEmail("user_override@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Normal")
                        .lastName("User")
                        .email("user_override@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.USER)
                        .active(true)
                        .build()));
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Test Company
        testCompany = companyRepository.findAll().stream().findFirst()
                .orElseGet(() -> companyRepository.save(Company.builder()
                        .name("Stark Industries")
                        .domain("stark.com")
                        .build()));

        // 4. Test Feature & Environment
        testFlag = featureFlagRepository.save(FeatureFlag.builder()
                .name("AI Interview Evaluator")
                .flagKey("AI_INTERVIEW_EVALUATOR_OVR")
                .category("AI")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        testEnv = environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production_ovr")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(true)
                .build());

        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .featureFlag(testFlag)
                .environment(testEnv)
                .enabled(true)
                .build());
    }

    @Test
    @DisplayName("Security: Anonymous request is rejected with 401 Unauthorized")
    void testAnonymousAccessRejected() throws Exception {
        mockMvc.perform(get("/api/super-admin/company-overrides"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security: Non-SUPER_ADMIN request is rejected with 403 Forbidden")
    void testNonSuperAdminAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/super-admin/company-overrides")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Lifecycle: Super Admin creates, updates, and revokes company override")
    void testSuperAdminOverrideLifecycle() throws Exception {
        // 1. Create Override
        CreateCompanyOverrideRequest createReq = CreateCompanyOverrideRequest.builder()
                .companyId(testCompany.getId())
                .featureFlagId(testFlag.getId())
                .environmentId(testEnv.getId())
                .overrideType(CompanyOverrideType.ENABLE)
                .reason("Enterprise VIP early access")
                .build();

        String responseBody = mockMvc.perform(post("/api/super-admin/company-overrides")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.overrideType").value("ENABLE"))
                .andExpect(jsonPath("$.data.companyName").value("Stark Industries"))
                .andReturn().getResponse().getContentAsString();

        Long overrideId = objectMapper.readTree(responseBody).path("data").path("id").asLong();

        // 2. Fetch Override Details
        mockMvc.perform(get("/api/super-admin/company-overrides/" + overrideId)
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(overrideId))
                .andExpect(jsonPath("$.data.reason").value("Enterprise VIP early access"));

        // 3. Update Override
        UpdateCompanyOverrideRequest updateReq = UpdateCompanyOverrideRequest.builder()
                .overrideType(CompanyOverrideType.ROLLOUT_PERCENTAGE)
                .rolloutPercentage(50)
                .reason("Migrating VIP from 100% to 50% staged pilot")
                .build();

        mockMvc.perform(put("/api/super-admin/company-overrides/" + overrideId)
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overrideType").value("ROLLOUT_PERCENTAGE"))
                .andExpect(jsonPath("$.data.rolloutPercentage").value(50));

        // 4. Revoke Override
        mockMvc.perform(post("/api/super-admin/company-overrides/" + overrideId + "/revoke")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVOKED"));

        // 5. Verify History
        mockMvc.perform(get("/api/super-admin/company-overrides/" + overrideId + "/history")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(3))));

        // 6. Summary Stats
        mockMvc.perform(get("/api/super-admin/company-overrides/summary")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalOverrides").value(greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.revokedOverrides").value(greaterThanOrEqualTo(1)));
    }
}
