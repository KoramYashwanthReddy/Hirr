package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateRolloutRequest;
import com.hyrrapp.modules.featureflag.dto.RolloutPreviewRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateRolloutRequest;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminRolloutControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureFlagRolloutRepository rolloutRepository;

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String superAdminToken;
    private String normalUserToken;
    private FeatureFlag testFlag;
    private Environment testEnv;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        rolloutRepository.deleteAll();
        ruleRepository.deleteAll();
        configRepository.deleteAll();
        featureFlagRepository.deleteAll();
        environmentRepository.deleteAll();
        userRepository.deleteAll();

        // 1. Super Admin User
        User superAdmin = User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("superadmin_rollout@hyrrapp.com")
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
                .email("user_rollout@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build();
        userRepository.save(normalUser);
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Test Feature & Environment
        testFlag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Instant Match")
                .flagKey("INSTANT_MATCH")
                .category("CORE")
                .enabled(true)
                .build());

        testEnv = environmentRepository.save(Environment.builder()
                .name("Rollout Inegration Env")
                .key("rollout_integ_env")
                .status(EnvironmentStatus.ACTIVE)
                .build());
    }

    @Test
    @DisplayName("Non-SuperAdmin cannot access Rollout endpoints (403 Forbidden)")
    void accessDeniedForNonSuperAdmin() throws Exception {
        mockMvc.perform(get("/api/super-admin/rollouts")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SuperAdmin can create, update, activate, pause, and preview a rollout")
    void fullRolloutLifecycleIntegration() throws Exception {
        // 1. Create Rollout
        CreateRolloutRequest createReq = CreateRolloutRequest.builder()
                .featureFlagId(testFlag.getId())
                .environmentId(testEnv.getId())
                .name("15% Beta Rollout")
                .description("Initial gradual rollout")
                .rolloutPercentage(15)
                .rolloutUnit(RolloutUnit.USER)
                .build();

        String createJson = mockMvc.perform(post("/api/super-admin/rollouts")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("15% Beta Rollout"))
                .andExpect(jsonPath("$.data.rolloutPercentage").value(15))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();

        Long rolloutId = objectMapper.readTree(createJson).get("data").get("id").asLong();

        // 2. Update Rollout percentage to 30%
        UpdateRolloutRequest updateReq = UpdateRolloutRequest.builder()
                .name("30% Expanded Rollout")
                .description("Ramped up")
                .rolloutPercentage(30)
                .rolloutUnit(RolloutUnit.USER)
                .build();

        mockMvc.perform(put("/api/super-admin/rollouts/" + rolloutId)
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rolloutPercentage").value(30))
                .andExpect(jsonPath("$.data.name").value("30% Expanded Rollout"));

        // 3. Activate Rollout
        mockMvc.perform(post("/api/super-admin/rollouts/" + rolloutId + "/activate")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // 4. Preview Rollout
        RolloutPreviewRequest previewReq = RolloutPreviewRequest.builder()
                .subjectId("42")
                .rolloutUnit(RolloutUnit.USER)
                .build();

        mockMvc.perform(post("/api/super-admin/rollouts/" + rolloutId + "/preview")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.subjectId").value("42"))
                .andExpect(jsonPath("$.data.bucket").isNumber())
                .andExpect(jsonPath("$.data.eligible").isBoolean());

        // 5. Pause Rollout
        mockMvc.perform(post("/api/super-admin/rollouts/" + rolloutId + "/pause")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"));

        // 6. Resume Rollout
        mockMvc.perform(post("/api/super-admin/rollouts/" + rolloutId + "/resume")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // 7. Get Stats
        mockMvc.perform(get("/api/super-admin/rollouts/stats")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRollouts").value(1))
                .andExpect(jsonPath("$.data.activeRollouts").value(1));
    }
}
