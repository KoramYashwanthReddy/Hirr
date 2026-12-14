package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.DiagnosticEvaluationRequest;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.feature.environment=production")
@ActiveProfiles("test")
class FeatureEvaluationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private FeatureFlagRolloutRepository rolloutRepository;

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
    private User superAdminUser;
    private User normalUser;
    private FeatureFlag testFlag;
    private Environment testEnv;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        try { rolloutRepository.deleteAllInBatch(); } catch (Exception ignored) {}
        try { ruleRepository.deleteAllInBatch(); } catch (Exception ignored) {}
        try { configRepository.deleteAllInBatch(); } catch (Exception ignored) {}

        // 1. Super Admin User
        superAdminUser = userRepository.findByEmail("sa_eval@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Super")
                        .lastName("Admin")
                        .email("sa_eval@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.SUPER_ADMIN)
                        .active(true)
                        .build()));
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdminUser));

        // 2. Normal User
        normalUser = userRepository.findByEmail("user_eval@hyrrapp.com")
                .orElseGet(() -> userRepository.save(User.builder()
                        .firstName("Normal")
                        .lastName("Candidate")
                        .email("user_eval@hyrrapp.com")
                        .password(passwordEncoder.encode("Password123!"))
                        .role(Role.USER)
                        .active(true)
                        .build()));
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Test Feature & Environment
        testFlag = featureFlagRepository.findByFlagKey("AI_SMART_MATCH")
                .map(f -> {
                    f.setEnabled(true);
                    f.setStatus(FeatureFlagStatus.ACTIVE);
                    return featureFlagRepository.save(f);
                })
                .orElseGet(() -> featureFlagRepository.save(FeatureFlag.builder()
                        .name("AI Smart Match")
                        .flagKey("AI_SMART_MATCH")
                        .category("AI")
                        .enabled(true)
                        .status(FeatureFlagStatus.ACTIVE)
                        .build()));

        testEnv = environmentRepository.findByKey("production")
                .orElseGet(() -> Environment.builder()
                        .name("Production")
                        .key("production")
                        .isDefault(true)
                        .status(EnvironmentStatus.ACTIVE)
                        .build());
        testEnv.setStatus(EnvironmentStatus.ACTIVE);
        testEnv = environmentRepository.save(testEnv);

        FeatureFlagEnvironmentConfig config = configRepository
                .findByFeatureFlagFlagKeyAndEnvironmentKey("AI_SMART_MATCH", "production")
                .orElseGet(() -> FeatureFlagEnvironmentConfig.builder()
                        .featureFlag(testFlag)
                        .environment(testEnv)
                        .build());
        config.setEnabled(true);
        configRepository.save(config);
    }

    @Test
    @DisplayName("Authenticated Client Endpoint: /api/features/evaluate/{featureKey} evaluates successfully")
    void evaluateClientEndpoint_success() throws Exception {
        mockMvc.perform(get("/api/features/evaluate/AI_SMART_MATCH")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.featureKey").value("AI_SMART_MATCH"))
                .andExpect(jsonPath("$.data.reasonCode").value("FEATURE_ENABLED"))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }

    @Test
    @DisplayName("Unauthenticated request to evaluate returns 401 Unauthorized")
    void evaluateClientEndpoint_unauthenticated_fails() throws Exception {
        mockMvc.perform(get("/api/features/evaluate/AI_SMART_MATCH"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Super Admin Diagnostic Endpoint: /api/super-admin/features/evaluation/diagnostics allows simulation")
    void superAdminDiagnosticsEndpoint_success() throws Exception {
        DiagnosticEvaluationRequest request = DiagnosticEvaluationRequest.builder()
                .featureKey("AI_SMART_MATCH")
                .environmentKey("production")
                .userId(normalUser.getId())
                .role("USER")
                .build();

        mockMvc.perform(post("/api/super-admin/features/evaluation/diagnostics")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.featureKey").value("AI_SMART_MATCH"))
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.reasonCode").value("FEATURE_ENABLED"))
                .andExpect(jsonPath("$.data.diagnosticDetails").isNotEmpty());
    }

    @Test
    @DisplayName("Diagnostic Endpoint: Non-SuperAdmin user is forbidden (403)")
    void superAdminDiagnosticsEndpoint_forbiddenForNormalUser() throws Exception {
        DiagnosticEvaluationRequest request = DiagnosticEvaluationRequest.builder()
                .featureKey("AI_SMART_MATCH")
                .environmentKey("production")
                .userId(normalUser.getId())
                .build();

        mockMvc.perform(post("/api/super-admin/features/evaluation/diagnostics")
                        .header("Authorization", "Bearer " + normalUserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Business Module Integration: AnalyticsController.getAdvancedAnalyticsV2 checks feature flag")
    void analyticsEndpoint_featureFlagGuarded() throws Exception {
        // By default, ADVANCED_ANALYTICS_V2 is not seeded as active in test DB or disabled, so it should reject
        mockMvc.perform(get("/api/analytics/advanced-v2")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isBadRequest());
    }
}
