package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateTargetingRuleRequest;
import com.hyrrapp.modules.featureflag.dto.TargetingPreviewRequest;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagTargetingRuleRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminTargetingRuleControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureFlagTargetingRuleRepository ruleRepository;

    @Autowired
    private com.hyrrapp.modules.featureflag.repository.FeatureFlagRolloutRepository rolloutRepository;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private EnvironmentRepository environmentRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository configRepository;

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
    private FeatureFlag testFlag;
    private Environment testEnv;
    private Company testCompany;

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
        companyRepository.deleteAll();

        // 1. Super Admin User
        User superAdmin = User.builder()
                .firstName("Super")
                .lastName("Admin")
                .email("superadmin_targeting@hyrrapp.com")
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
                .email("user_targeting@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build();
        userRepository.save(normalUser);
        normalUserToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(normalUser));

        // 3. Test Feature & Environment
        testFlag = featureFlagRepository.save(FeatureFlag.builder()
                .name("AI Candidate Matcher")
                .flagKey("AI_CANDIDATE_MATCHER")
                .category("AI")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build());

        testEnv = environmentRepository.save(Environment.builder()
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .isDefault(true)
                .build());

        configRepository.save(FeatureFlagEnvironmentConfig.builder()
                .featureFlag(testFlag)
                .environment(testEnv)
                .enabled(true)
                .build());

        testCompany = companyRepository.save(Company.builder()
                .name("Acme Corp")
                .domain("acme.com")
                .build());
    }

    @Test
    @DisplayName("GET targeting-rules requires Super Admin (401 unauthenticated, 403 normal user)")
    void testSecurityGuards() throws Exception {
        String url = String.format("/api/super-admin/features/%d/environments/%d/targeting-rules",
                testFlag.getId(), testEnv.getId());

        mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(url).header("Authorization", "Bearer " + normalUserToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST targeting-rules allows Super Admin to create valid company rule")
    void testCreateRule_SuperAdmin_Success() throws Exception {
        String url = String.format("/api/super-admin/features/%d/environments/%d/targeting-rules",
                testFlag.getId(), testEnv.getId());

        CreateTargetingRuleRequest req = CreateTargetingRuleRequest.builder()
                .name("Acme Corp Early Access")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference(String.valueOf(testCompany.getId()))
                .effect(TargetingEffect.INCLUDE)
                .priority(10)
                .build();

        mockMvc.perform(post(url)
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Acme Corp Early Access"))
                .andExpect(jsonPath("$.data.subjectDisplayName").value("Acme Corp"));
    }

    @Test
    @DisplayName("POST targeting-preview returns live deterministic evaluation")
    void testPreviewTargeting() throws Exception {
        String createUrl = String.format("/api/super-admin/features/%d/environments/%d/targeting-rules",
                testFlag.getId(), testEnv.getId());

        // Create rule targeting testCompany
        CreateTargetingRuleRequest ruleReq = CreateTargetingRuleRequest.builder()
                .name("Acme Inclusion")
                .subjectType(TargetingSubjectType.COMPANY)
                .subjectReference(String.valueOf(testCompany.getId()))
                .effect(TargetingEffect.INCLUDE)
                .build();

        mockMvc.perform(post(createUrl)
                .header("Authorization", "Bearer " + superAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(ruleReq)))
                .andExpect(status().isCreated());

        String previewUrl = String.format("/api/super-admin/features/%d/environments/%d/targeting-preview",
                testFlag.getId(), testEnv.getId());

        TargetingPreviewRequest previewReq = TargetingPreviewRequest.builder()
                .companyId(testCompany.getId())
                .build();

        mockMvc.perform(post(previewUrl)
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(previewReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.outcome").value("ENABLED"));
    }
}
