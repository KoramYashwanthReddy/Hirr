package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateEnvironmentRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateEnvironmentRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureEnvironmentConfigRequest;
import com.hyrrapp.modules.featureflag.entity.Environment;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminEnvironmentControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private SuperAdminAuditLogRepository auditLogRepository;

    @Autowired
    private UserRepository userRepository;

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
                jdbcTemplate.execute("DELETE FROM feature_flag_company_override_history");
                jdbcTemplate.execute("DELETE FROM feature_flag_company_overrides");
                jdbcTemplate.execute("DELETE FROM feature_flag_schedule_history");
                jdbcTemplate.execute("DELETE FROM feature_flag_schedules");
                jdbcTemplate.execute("DELETE FROM feature_flag_rollouts");
                jdbcTemplate.execute("DELETE FROM feature_flag_targeting_rules");
                jdbcTemplate.execute("DELETE FROM feature_flag_dependency_history");
                jdbcTemplate.execute("DELETE FROM feature_flag_dependencies");
                jdbcTemplate.execute("DELETE FROM feature_flag_environment_configs");
                jdbcTemplate.execute("DELETE FROM feature_flags");
                jdbcTemplate.execute("DELETE FROM environments");
            } catch (Exception ignored) {}
        } else {
            configRepository.deleteAll();
            environmentRepository.deleteAll();
            featureFlagRepository.deleteAll();
        }

        // 1. Seed Super Admin
        User superAdmin = userRepository.findByEmail("superadmin_env@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Super")
                        .lastName("Admin")
                        .email("superadmin_env@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));

        // 2. Seed Standard User
        User normalUser = userRepository.findByEmail("user_env@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Normal")
                        .lastName("User")
                        .email("user_env@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.USER)
                        .active(true)
                        .build()));
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));
    }

    @Test
    @DisplayName("GET /api/super-admin/environments requires authentication (401)")
    void testGetEnvironments_Unauthenticated_Returns401() throws Exception {
        mockMvc.perform(get("/api/super-admin/environments"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/super-admin/environments rejects standard user (403 Forbidden)")
    void testGetEnvironments_NormalUser_Returns403() throws Exception {
        mockMvc.perform(get("/api/super-admin/environments")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/super-admin/environments allows Super Admin to create environment")
    void testCreateEnvironment_SuperAdmin_Returns201() throws Exception {
        CreateEnvironmentRequest req = CreateEnvironmentRequest.builder()
                .name("Staging Environment")
                .key("staging")
                .description("Staging pre-production testing")
                .isDefault(false)
                .build();

        mockMvc.perform(post("/api/super-admin/environments")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.key").value("staging"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Cross-Environment Isolation: Configuring flag in Dev does not alter Production")
    void testCrossEnvironmentIsolation_EndToEnd() throws Exception {
        // 1. Create Dev and Prod environments
        CreateEnvironmentRequest devReq = CreateEnvironmentRequest.builder()
                .name("Development")
                .key("development")
                .build();
        mockMvc.perform(post("/api/super-admin/environments")
                .header("Authorization", "Bearer " + superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(devReq)))
                .andExpect(status().isCreated());

        CreateEnvironmentRequest prodReq = CreateEnvironmentRequest.builder()
                .name("Production")
                .key("production")
                .isDefault(true)
                .build();
        mockMvc.perform(post("/api/super-admin/environments")
                .header("Authorization", "Bearer " + superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(prodReq)))
                .andExpect(status().isCreated());

        Environment devEnv = environmentRepository.findByKey("development").orElseThrow();
        Environment prodEnv = environmentRepository.findByKey("production").orElseThrow();

        // 2. Create a Feature Flag
        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("New Resume Builder")
                .flagKey("NEW_RESUME_BUILDER")
                .category("Candidate Tools")
                .enabled(false)
                .build());

        // 3. Enable in Development
        UpdateFeatureEnvironmentConfigRequest enableReq = UpdateFeatureEnvironmentConfigRequest.builder()
                .enabled(true)
                .build();
        mockMvc.perform(patch("/api/super-admin/environments/{envId}/features/{featureId}", devEnv.getId(), flag.getId())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(enableReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.environmentKey").value("development"));

        // 4. Verify Development is enabled
        mockMvc.perform(get("/api/super-admin/environments/{envId}/features/{featureId}", devEnv.getId(), flag.getId())
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true));

        // 5. Verify Production is still DISABLED (isolated!)
        mockMvc.perform(get("/api/super-admin/environments/{envId}/features/{featureId}", prodEnv.getId(), flag.getId())
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));
    }

    @Test
    @DisplayName("GET /api/super-admin/environments/stats returns valid environment statistics")
    void testGetStats_SuperAdmin_Returns200() throws Exception {
        environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(true)
                .build());

        mockMvc.perform(get("/api/super-admin/environments/stats")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEnvironments").isNumber())
                .andExpect(jsonPath("$.data.activeEnvironments").isNumber());
    }

    @Test
    @DisplayName("PATCH /api/super-admin/environments/{id}/status prevents deactivating default environment")
    void testDeactivateDefault_Returns400() throws Exception {
        Environment def = environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(true)
                .build());

        mockMvc.perform(patch("/api/super-admin/environments/{id}/status", def.getId())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "INACTIVE"))))
                .andExpect(status().isBadRequest());
    }
}
