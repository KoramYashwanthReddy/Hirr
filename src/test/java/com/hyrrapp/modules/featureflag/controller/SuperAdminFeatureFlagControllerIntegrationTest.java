package com.hyrrapp.modules.featureflag.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.CreateFeatureFlagRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureFlagRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureFlagStatusRequest;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagEnvironmentConfigRepository;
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
class SuperAdminFeatureFlagControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private FeatureFlagRepository featureFlagRepository;

    @Autowired
    private FeatureFlagEnvironmentConfigRepository environmentConfigRepository;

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

    private String superAdminToken;
    private String adminToken;
    private String companyOwnerToken;
    private String recruiterToken;
    private String hiringManagerToken;
    private String interviewerToken;
    private String userToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        auditLogRepository.deleteAll();
        environmentConfigRepository.deleteAllInBatch();
        featureFlagRepository.deleteAll();
        userRepository.deleteAll();

        // 1. Super Admin
        User superAdmin = userRepository.save(User.builder()
                .name("Super Admin")
                .email("superadmin@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());
        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdmin));

        // 2. Admin
        User admin = userRepository.save(User.builder()
                .name("Platform Admin")
                .email("admin@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.ADMIN)
                .active(true)
                .build());
        adminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(admin));

        // 3. Company Owner
        User companyOwner = userRepository.save(User.builder()
                .name("Company Owner")
                .email("owner@company.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());
        companyOwnerToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyOwner));

        // 4. Recruiter
        User recruiter = userRepository.save(User.builder()
                .name("Recruiter User")
                .email("recruiter@company.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());
        recruiterToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiter));

        // 5. Hiring Manager
        User hm = userRepository.save(User.builder()
                .name("Hiring Manager")
                .email("hm@company.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.HIRING_MANAGER)
                .active(true)
                .build());
        hiringManagerToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(hm));

        // 6. Interviewer
        User interviewer = userRepository.save(User.builder()
                .name("Interviewer")
                .email("interviewer@company.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.INTERVIEWER)
                .active(true)
                .build());
        interviewerToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(interviewer));

        // 7. Standard User
        User regularUser = userRepository.save(User.builder()
                .name("Normal User")
                .email("user@candidate.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());
        userToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));
    }

    // =========================================================================
    // ACCEPTANCE TEST 1: CREATE FEATURE FLAG
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 1: Super Admin creates feature flag - Validated, Persisted, Audited")
    void createFeatureFlag_SuperAdmin_Success() throws Exception {
        CreateFeatureFlagRequest request = CreateFeatureFlagRequest.builder()
                .name("AI Resume Parser")
                .flagKey("AI_RESUME_PARSER")
                .description("Automatic resume parser")
                .category("AI & Automation")
                .owner("Recruitment Team")
                .enabled(false) // Default to disabled
                .build();

        mockMvc.perform(post("/api/super-admin/features")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("AI Resume Parser"))
                .andExpect(jsonPath("$.data.flagKey").value("AI_RESUME_PARSER"))
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.status").value("Disabled"));

        assertThat(featureFlagRepository.existsByFlagKey("AI_RESUME_PARSER")).isTrue();
        assertThat(auditLogRepository.count()).isGreaterThanOrEqualTo(1);
    }

    // =========================================================================
    // ACCEPTANCE TEST 2: DUPLICATE KEY REJECTION
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 2: Duplicate key submission rejected with 409 Conflict")
    void createFeatureFlag_DuplicateKey_Rejected() throws Exception {
        // Pre-create flag
        featureFlagRepository.save(FeatureFlag.builder()
                .name("AI Resume Parser")
                .flagKey("AI_RESUME_PARSER")
                .category("AI & Automation")
                .enabled(false)
                .status(FeatureFlagStatus.DISABLED)
                .build());

        CreateFeatureFlagRequest duplicateRequest = CreateFeatureFlagRequest.builder()
                .name("Duplicate Flag")
                .flagKey("AI_RESUME_PARSER")
                .category("AI & Automation")
                .build();

        mockMvc.perform(post("/api/super-admin/features")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));

        assertThat(featureFlagRepository.count()).isEqualTo(1);
    }

    // =========================================================================
    // ACCEPTANCE TEST 3: UPDATE METADATA
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 3: Super Admin edits metadata - Persisted and Preserved")
    void updateFeatureFlag_SuperAdmin_Success() throws Exception {
        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Initial Name")
                .flagKey("TEST_KEY_EDIT")
                .description("Initial description")
                .category("AI & Automation")
                .owner("Team A")
                .enabled(false)
                .status(FeatureFlagStatus.DISABLED)
                .version(0L)
                .build());

        UpdateFeatureFlagRequest updateRequest = UpdateFeatureFlagRequest.builder()
                .name("Updated Feature Name")
                .description("Updated description for feature")
                .category("Integrations")
                .owner("Team B")
                .version(0L)
                .build();

        mockMvc.perform(put("/api/super-admin/features/" + flag.getId())
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Updated Feature Name"))
                .andExpect(jsonPath("$.data.category").value("Integrations"))
                .andExpect(jsonPath("$.data.flagKey").value("TEST_KEY_EDIT")); // Immutable key preserved

        FeatureFlag reloaded = featureFlagRepository.findById(flag.getId()).orElseThrow();
        assertThat(reloaded.getName()).isEqualTo("Updated Feature Name");
        assertThat(reloaded.getDescription()).isEqualTo("Updated description for feature");
    }

    // =========================================================================
    // ACCEPTANCE TEST 4: ENABLE AND DISABLE LIFECYCLE
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 4: Enable and Disable transitions work correctly and persist")
    void toggleFeatureFlagStatus_Lifecycle() throws Exception {
        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Toggle Feature")
                .flagKey("TOGGLE_FEATURE")
                .category("Recruitment")
                .enabled(false)
                .status(FeatureFlagStatus.DISABLED)
                .build());

        // 1. Enable flag via status patch
        UpdateFeatureFlagStatusRequest enableReq = UpdateFeatureFlagStatusRequest.builder()
                .enabled(true)
                .reason("Activating feature for general rollout")
                .build();

        mockMvc.perform(patch("/api/super-admin/features/" + flag.getId() + "/status")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(enableReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.status").value("Enabled"));

        FeatureFlag afterEnable = featureFlagRepository.findById(flag.getId()).orElseThrow();
        assertThat(afterEnable.isEnabled()).isTrue();
        assertThat(afterEnable.getStatus()).isEqualTo(FeatureFlagStatus.ACTIVE);

        // 2. Disable flag via toggle endpoint
        mockMvc.perform(put("/api/super-admin/features/" + flag.getId() + "/toggle")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "Disabled"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.status").value("Disabled"));

        FeatureFlag afterDisable = featureFlagRepository.findById(flag.getId()).orElseThrow();
        assertThat(afterDisable.isEnabled()).isFalse();
        assertThat(afterDisable.getStatus()).isEqualTo(FeatureFlagStatus.DISABLED);
    }

    // =========================================================================
    // ACCEPTANCE TEST 5: AUTHORIZATION ENFORCEMENT
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 5: Only SUPER_ADMIN allowed; ADMIN and other roles are FORBIDDEN (403)")
    void securityAuthorization_DeniedForNonSuperAdmins() throws Exception {
        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Secured Flag")
                .flagKey("SECURED_FLAG")
                .category("System")
                .enabled(false)
                .status(FeatureFlagStatus.DISABLED)
                .build());

        // ADMIN role -> 403 Forbidden
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // COMPANY_OWNER role -> 403 Forbidden
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + companyOwnerToken))
                .andExpect(status().isForbidden());

        // RECRUITER role -> 403 Forbidden
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + recruiterToken))
                .andExpect(status().isForbidden());

        // HIRING_MANAGER role -> 403 Forbidden
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + hiringManagerToken))
                .andExpect(status().isForbidden());

        // INTERVIEWER role -> 403 Forbidden
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + interviewerToken))
                .andExpect(status().isForbidden());

        // Normal USER role -> 403 Forbidden
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Unauthenticated -> 401 Unauthorized
        mockMvc.perform(get("/api/super-admin/features"))
                .andExpect(status().isUnauthorized());

        // Direct mutation attempt by ADMIN -> 403 Forbidden
        mockMvc.perform(post("/api/super-admin/features")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateFeatureFlagRequest.builder()
                                .name("Unauthorized Flag")
                                .flagKey("UNAUTH_FLAG")
                                .category("System")
                                .build())))
                .andExpect(status().isForbidden());

        // SUPER_ADMIN role -> 200 OK
        mockMvc.perform(get("/api/super-admin/features")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk());
    }

    // =========================================================================
    // ACCEPTANCE TEST 6: SEARCH, FILTER, AND PAGINATION
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 6: Search, filter, and pagination return accurate results")
    void searchFilterPagination_Success() throws Exception {
        featureFlagRepository.save(FeatureFlag.builder().name("Smart Job Matching").flagKey("SMART_JOB_MATCHING").category("AI & Automation").enabled(true).status(FeatureFlagStatus.ACTIVE).build());
        featureFlagRepository.save(FeatureFlag.builder().name("Resume Builder V2").flagKey("RESUME_BUILDER_V2").category("Candidate Tools").enabled(true).status(FeatureFlagStatus.ACTIVE).build());
        featureFlagRepository.save(FeatureFlag.builder().name("Company Verification V2").flagKey("COMPANY_VERIFICATION_V2").category("Security & Verification").enabled(false).status(FeatureFlagStatus.DISABLED).build());

        // 1. Search by key keyword "MATCHING"
        mockMvc.perform(get("/api/super-admin/features?search=MATCHING")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].flagKey").value("SMART_JOB_MATCHING"));

        // 2. Filter by category "Candidate Tools"
        mockMvc.perform(get("/api/super-admin/features?category=Candidate Tools")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].flagKey").value("RESUME_BUILDER_V2"));

        // 3. Filter by status "Disabled"
        mockMvc.perform(get("/api/super-admin/features?status=Disabled")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].flagKey").value("COMPANY_VERIFICATION_V2"));

        // 4. Pagination (page 0, size 2)
        mockMvc.perform(get("/api/super-admin/features?page=0&size=2")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    // =========================================================================
    // ACCEPTANCE TEST 7: ARCHIVAL LIFECYCLE
    // =========================================================================
    @Test
    @DisplayName("ACCEPTANCE 7: Archival marks flag as ARCHIVED and prevents activation")
    void archiveFeatureFlag_Success() throws Exception {
        FeatureFlag flag = featureFlagRepository.save(FeatureFlag.builder()
                .name("Legacy Feature")
                .flagKey("LEGACY_FEATURE")
                .category("System")
                .enabled(true)
                .status(FeatureFlagStatus.ACTIVE)
                .build());

        // Archive flag
        mockMvc.perform(post("/api/super-admin/features/" + flag.getId() + "/archive")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Deprecated feature retiring"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("Archived"))
                .andExpect(jsonPath("$.data.enabled").value(false));

        FeatureFlag archivedFlag = featureFlagRepository.findById(flag.getId()).orElseThrow();
        assertThat(archivedFlag.getStatus()).isEqualTo(FeatureFlagStatus.ARCHIVED);
        assertThat(archivedFlag.isEnabled()).isFalse();
        assertThat(archivedFlag.getArchivedAt()).isNotNull();

        // Attempting to enable an archived flag directly must be rejected
        mockMvc.perform(patch("/api/super-admin/features/" + flag.getId() + "/status")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(UpdateFeatureFlagStatusRequest.builder()
                                .enabled(true)
                                .build())))
                .andExpect(status().isBadRequest());
    }

    // =========================================================================
    // SUMMARY STATS & HISTORY TESTS
    // =========================================================================
    @Test
    @DisplayName("Statistics endpoint returns real DB totals")
    void getFeatureFlagStats_ReturnsAccurateMetrics() throws Exception {
        featureFlagRepository.save(FeatureFlag.builder().name("F1").flagKey("K1").category("C").enabled(true).status(FeatureFlagStatus.ACTIVE).build());
        featureFlagRepository.save(FeatureFlag.builder().name("F2").flagKey("K2").category("C").enabled(false).status(FeatureFlagStatus.DISABLED).build());
        featureFlagRepository.save(FeatureFlag.builder().name("F3").flagKey("K3").category("C").enabled(false).status(FeatureFlagStatus.ARCHIVED).build());

        mockMvc.perform(get("/api/super-admin/features/stats")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalFlags").value(3))
                .andExpect(jsonPath("$.data.enabledFlags").value(1))
                .andExpect(jsonPath("$.data.disabledFlags").value(1))
                .andExpect(jsonPath("$.data.archivedFlags").value(1));
    }

    @Test
    @DisplayName("Audit History endpoint returns recorded events for flag")
    void getFeatureFlagHistory_ReturnsAuditTrail() throws Exception {
        // Create flag via API to generate an audit log entry
        CreateFeatureFlagRequest req = CreateFeatureFlagRequest.builder()
                .name("Audit Track Flag")
                .flagKey("AUDIT_TRACK_FLAG")
                .category("AI & Automation")
                .build();

        String resJson = mockMvc.perform(post("/api/super-admin/features")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Long createdId = objectMapper.readTree(resJson).path("data").path("id").asLong();

        // Query history
        mockMvc.perform(get("/api/super-admin/features/" + createdId + "/history")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].action").value("FEATURE_FLAG_CREATED"))
                .andExpect(jsonPath("$.data[0].actorEmail").value("superadmin@hyrrapp.com"));
    }

    @Test
    @DisplayName("Validation Error - Invalid key and blank name returns 400 Bad Request")
    void createFeatureFlag_ValidationErrors_Returns400() throws Exception {
        CreateFeatureFlagRequest invalidReq = CreateFeatureFlagRequest.builder()
                .name("") // blank name
                .flagKey("invalid-key-with-dashes!") // invalid pattern
                .category("") // blank category
                .build();

        mockMvc.perform(post("/api/super-admin/features")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
