package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateFeatureScheduleRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureScheduleRequest;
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
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminFeatureScheduleControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureFlagDependencyHistoryRepository dependencyHistoryRepository;

    @Autowired
    private FeatureFlagDependencyRepository dependencyRepository;

    @Autowired
    private FeatureFlagScheduleHistoryRepository historyRepository;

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
    private FeatureFlag testFlag;
    private Environment testEnv;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        dependencyHistoryRepository.deleteAll();
        dependencyRepository.deleteAll();
        historyRepository.deleteAll();
        scheduleRepository.deleteAll();
        rolloutRepository.deleteAll();
        ruleRepository.deleteAll();
        configRepository.deleteAll();
        featureFlagRepository.deleteAll();
        environmentRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();

        // 1. Super Admin
        User superAdmin = User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("superadmin_schedule@hyrrapp.com")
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
                .email("user_schedule@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build();
        userRepository.save(normalUser);
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Test Feature & Environment
        testFlag = featureFlagRepository.save(FeatureFlag.builder()
                .name("AI Smart Matcher")
                .flagKey("AI_SMART_MATCHER_SCHED")
                .category("AI")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        testEnv = environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production_sched")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(true)
                .build());
    }

    @Test
    @DisplayName("Security - Anonymous access is rejected with 401 Unauthorized")
    void testAnonymousAccessRejected() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-schedules"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security - Non-super-admin user is rejected with 403 Forbidden")
    void testNormalUserAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-schedules")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Super Admin - POST creates a scheduled feature flag change")
    void testCreateScheduleSuccess() throws Exception {
        Instant future = Instant.now().plus(2, ChronoUnit.DAYS);

        CreateFeatureScheduleRequest req = CreateFeatureScheduleRequest.builder()
                .name("Global AI Activation")
                .description("Automated activation launch")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .featureFlagId(testFlag.getId())
                .scheduledTime(future)
                .timezone("UTC")
                .maxRetries(3)
                .build();

        mockMvc.perform(post("/api/super-admin/feature-schedules")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Global AI Activation"))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.featureFlagKey").value("AI_SMART_MATCHER_SCHED"));
    }

    @Test
    @DisplayName("Super Admin - GET summary returns statistics counts")
    void testGetSummaryStats() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-schedules/summary")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalSchedules").isNumber())
                .andExpect(jsonPath("$.data.upcomingSchedules").isNumber());
    }

    @Test
    @DisplayName("Super Admin - POST cancel cancels an existing scheduled operation")
    void testCancelSchedule() throws Exception {
        FeatureFlagSchedule schedule = scheduleRepository.save(FeatureFlagSchedule.builder()
                .name("To Be Cancelled")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .featureFlag(testFlag)
                .scheduledTime(Instant.now().plus(1, ChronoUnit.DAYS))
                .requestedTimezone("UTC")
                .status(ScheduleStatus.SCHEDULED)
                .build());

        mockMvc.perform(post("/api/super-admin/feature-schedules/" + schedule.getId() + "/cancel")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }
}
