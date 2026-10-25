package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.FeatureAnalyticsEventBuffer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminFeatureAnalyticsControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureEvaluationDailyAggregateRepository aggregateRepository;

    @Autowired
    private FeatureAnalyticsEventBuffer analyticsEventBuffer;

    @Autowired
    private FeatureEvaluationEventRepository eventRepository;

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
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CompanyRepository companyRepository;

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
    private String companyAdminToken;
    private FeatureFlag flag1;
    private Environment prodEnv;
    private Company testCompany;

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
                .email("superadmin_analytics@hyrrapp.com")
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
                .email("user_analytics@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build();
        userRepository.save(normalUser);
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Company & Company Admin
        testCompany = companyRepository.save(Company.builder()
                .name("Acme Corp")
                .domain("acme.com")
                .build());

        User companyUser = User.builder()
                .firstName("Company")
                .lastName("Admin")
                .email("company_admin_analytics@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build();
        userRepository.save(companyUser);

        companyMemberRepository.save(CompanyMember.builder()
                .company(testCompany)
                .user(companyUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyUser));

        // 4. Environment
        prodEnv = environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build());

        // 5. Feature Flag
        flag1 = featureFlagRepository.save(FeatureFlag.builder()
                .name("AI Smart Resume")
                .flagKey("AI_SMART_RESUME")
                .category("AI")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .featureFlag(flag1)
                .environment(prodEnv)
                .enabled(true)
                .build());

        // 6. Seed Analytics Events
        Instant now = Instant.now();
        eventRepository.save(FeatureEvaluationEvent.builder()
                .featureKey("AI_SMART_RESUME")
                .environmentKey("production")
                .companyId(testCompany.getId())
                .userId(101L)
                .evaluatedAt(now.minus(2, ChronoUnit.HOURS))
                .outcome(EvaluationOutcome.ENABLED)
                .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                .latencyMs(12L)
                .build());

        eventRepository.save(FeatureEvaluationEvent.builder()
                .featureKey("AI_SMART_RESUME")
                .environmentKey("production")
                .companyId(testCompany.getId())
                .userId(102L)
                .evaluatedAt(now.minus(1, ChronoUnit.HOURS))
                .outcome(EvaluationOutcome.DISABLED)
                .reasonCode(EvaluationReasonCode.FEATURE_DISABLED)
                .latencyMs(8L)
                .build());

        eventRepository.save(FeatureEvaluationEvent.builder()
                .featureKey("AI_SMART_RESUME")
                .environmentKey("production")
                .companyId(testCompany.getId())
                .userId(103L)
                .evaluatedAt(now.minus(30, ChronoUnit.MINUTES))
                .outcome(EvaluationOutcome.DISABLED)
                .reasonCode(EvaluationReasonCode.DEPENDENCY_DISABLED)
                .latencyMs(15L)
                .build());
    }

    @AfterEach
    void tearDown() {
        cleanupDatabase();
    }

    private void cleanupDatabase() {
        analyticsEventBuffer.flushSync();
        aggregateRepository.deleteAll();
        eventRepository.deleteAll();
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
        companyMemberRepository.deleteAll();
        userRepository.deleteAll();
        companyRepository.deleteAll();
    }

    @Test
    @DisplayName("Reject unauthenticated access to feature analytics API (401)")
    void shouldRejectUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Reject non-super-admin user access (403)")
    void shouldRejectNonSuperAdminAccess() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/summary")
                        .header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Super Admin can get analytics summary")
    void shouldGetAnalyticsSummary() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/summary")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEvaluations").value(3))
                .andExpect(jsonPath("$.data.enabledEvaluations").value(1))
                .andExpect(jsonPath("$.data.disabledEvaluations").value(2))
                .andExpect(jsonPath("$.data.averageLatencyMs").isNumber());
    }

    @Test
    @DisplayName("Super Admin can get feature specific analytics")
    void shouldGetFeatureDetailAnalytics() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/features/" + flag1.getId())
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.featureKey").value("AI_SMART_RESUME"))
                .andExpect(jsonPath("$.data.totalEvaluations").value(3))
                .andExpect(jsonPath("$.data.enabledEvaluations").value(1));
    }

    @Test
    @DisplayName("Super Admin can get timeseries data")
    void shouldGetTimeSeries() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/timeseries")
                        .param("granularity", "HOURLY")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", isA(java.util.List.class)));
    }

    @Test
    @DisplayName("Super Admin can get operational health")
    void shouldGetOperationalHealth() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/health")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("HEALTHY"))
                .andExpect(jsonPath("$.data.totalEvaluationsRecorded").isNumber());
    }

    @Test
    @DisplayName("Super Admin can get top features")
    void shouldGetTopFeatures() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/top-features")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].featureKey").value("AI_SMART_RESUME"))
                .andExpect(jsonPath("$.data[0].totalEvaluations").value(3));
    }

    @Test
    @DisplayName("Super Admin can get dependency failures")
    void shouldGetDependencyFailures() throws Exception {
        mockMvc.perform(get("/api/super-admin/feature-analytics/dependencies")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalBlockedEvaluations").value(1))
                .andExpect(jsonPath("$.data.frequentFailures", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("Company Admin can access tenant-isolated company analytics summary")
    void shouldGetCompanyAnalyticsSummary() throws Exception {
        mockMvc.perform(get("/api/company/feature-analytics/summary")
                        .header("Authorization", "Bearer " + companyAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEvaluations").value(3))
                .andExpect(jsonPath("$.data.enabledEvaluations").value(1));
    }
}
