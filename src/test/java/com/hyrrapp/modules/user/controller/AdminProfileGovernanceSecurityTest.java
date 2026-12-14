package com.hyrrapp.modules.user.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.AuditLogResponse;
import com.hyrrapp.modules.user.dto.governance.ReviewCorrectionRequestDto;
import com.hyrrapp.modules.user.dto.governance.ReviewDeletionRequestDto;
import com.hyrrapp.modules.user.dto.UpdateUserStatusRequest;
import com.hyrrapp.modules.user.entity.CorrectionRequestStatus;
import com.hyrrapp.modules.user.entity.DeletionRequestStatus;
import com.hyrrapp.modules.user.entity.UserCorrectionRequest;
import com.hyrrapp.modules.user.entity.UserDeletionRequest;
import com.hyrrapp.modules.user.repository.UserCorrectionRequestRepository;
import com.hyrrapp.modules.user.repository.UserDeletionRequestRepository;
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

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class AdminProfileGovernanceSecurityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserCorrectionRequestRepository correctionRequestRepository;

    @Autowired
    private UserDeletionRequestRepository deletionRequestRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        correctionRequestRepository.deleteAll();
        deletionRequestRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String name, String email, String password, Role role, boolean active) {
        User user = User.builder()
                .name(name)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role(role)
                .active(active)
                .build();
        return userRepository.save(user);
    }

    private String generateToken(User user) {
        UserPrincipal principal = UserPrincipal.create(user);
        return jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("ROLE USER should be rejected with 403 on administration and governance endpoints")
    void testUserCannotAccessAdminOrSuperAdminEndpoints() throws Exception {
        User regularUser = createUser("Regular User", "user@test.com", "Password123!", Role.USER, true);
        String token = generateToken(regularUser);

        // Access to admin user management
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        // Access to governance overview
        mockMvc.perform(get("/api/admin/governance/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        // Access to super-admin dashboard
        mockMvc.perform(get("/api/super-admin/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ROLE ADMIN should be rejected with 403 when attempting role elevation (PATCH /role)")
    void testAdminCannotChangeUserRole() throws Exception {
        User admin = createUser("Admin User", "admin@test.com", "Password123!", Role.ADMIN, true);
        User target = createUser("Target User", "target@test.com", "Password123!", Role.USER, true);
        String adminToken = generateToken(admin);

        java.util.Map<String, String> req = java.util.Map.of(
                "role", "ADMIN",
                "approvedRequestId", "req-123",
                "stepUpAuthToken", "step-up-token",
                "reason", "Unauthorized role elevation attempt"
        );

        mockMvc.perform(patch("/api/admin/users/" + target.getId() + "/role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ROLE ADMIN should be rejected with 403 when attempting user impersonation (/impersonate)")
    void testAdminCannotImpersonateUser() throws Exception {
        User admin = createUser("Admin User", "admin@test.com", "Password123!", Role.ADMIN, true);
        User target = createUser("Target User", "target@test.com", "Password123!", Role.USER, true);
        String adminToken = generateToken(admin);

        mockMvc.perform(post("/api/admin/users/" + target.getId() + "/impersonate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ROLE ADMIN should be rejected with 403 when attempting permanent purge (/purge)")
    void testAdminCannotPurgeUser() throws Exception {
        User admin = createUser("Admin User", "admin@test.com", "Password123!", Role.ADMIN, true);
        User target = createUser("Target User", "target@test.com", "Password123!", Role.USER, true);
        String adminToken = generateToken(admin);

        mockMvc.perform(delete("/api/admin/users/" + target.getId() + "/purge")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Hierarchical Protection: ADMIN cannot deactivate or delete SUPER_ADMIN accounts")
    void testAdminCannotMutateSuperAdminAccount() throws Exception {
        User admin = createUser("Admin User", "admin@test.com", "Password123!", Role.ADMIN, true);
        User superAdmin = createUser("Super Admin", "superadmin@test.com", "Password123!", Role.SUPER_ADMIN, true);
        String adminToken = generateToken(admin);

        // Attempt deactivate
        UpdateUserStatusRequest statusReq = new UpdateUserStatusRequest();
        statusReq.setActive(false);

        mockMvc.perform(put("/api/admin/users/" + superAdmin.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isForbidden());

        // Attempt reset password
        mockMvc.perform(post("/api/admin/users/" + superAdmin.getId() + "/reset-password")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // Attempt delete
        mockMvc.perform(delete("/api/admin/users/" + superAdmin.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("SUPER_ADMIN role changes require approval evidence and cannot impersonate another SUPER_ADMIN")
    void testSuperAdminPrivilegesAndRestrictions() throws Exception {
        User superAdmin = createUser("Super Admin", "superadmin@test.com", "Password123!", Role.SUPER_ADMIN, true);
        User target = createUser("Target User", "target@test.com", "Password123!", Role.USER, true);
        User anotherSuperAdmin = createUser("Super Admin 2", "superadmin2@test.com", "Password123!", Role.SUPER_ADMIN, true);
        String superAdminToken = generateToken(superAdmin);

        // A role name alone cannot bypass approval, step-up, and independent review.
        java.util.Map<String, String> req = java.util.Map.of(
                "role", "ADMIN"
        );

        mockMvc.perform(patch("/api/admin/users/" + target.getId() + "/role")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.findById(target.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);

        // 2. Impersonating another SUPER_ADMIN is rejected
        mockMvc.perform(post("/api/admin/users/" + anotherSuperAdmin.getId() + "/impersonate")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Governance Overview and Data Correction review works for authorized administrative staff")
    void testGovernanceOverviewAndCorrectionReview() throws Exception {
        User admin = createUser("Admin User", "admin@test.com", "Password123!", Role.ADMIN, true);
        User target = createUser("Target User", "target@test.com", "Password123!", Role.USER, true);
        String adminToken = generateToken(admin);

        // Create correction request
        UserCorrectionRequest correction = UserCorrectionRequest.builder()
                .user(target)
                .fieldName("name")
                .currentValue("Target User")
                .requestedValue("Updated Target User")
                .reason("Name typo correction")
                .status(CorrectionRequestStatus.PENDING)
                .build();
        correction = correctionRequestRepository.save(correction);

        // 1. Get Overview Metrics
        mockMvc.perform(get("/api/admin/governance/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalUsers").exists())
                .andExpect(jsonPath("$.data.pendingCorrections").value(1));

        // 2. Review Correction (Approve)
        ReviewCorrectionRequestDto reviewDto = new ReviewCorrectionRequestDto();
        reviewDto.setStatus(CorrectionRequestStatus.APPROVED);
        reviewDto.setReviewNotes("Verified government ID and name update approved");

        mockMvc.perform(post("/api/admin/governance/corrections/" + correction.getId() + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        // Verify user name in repository is updated
        User updatedUser = userRepository.findById(target.getId()).orElseThrow();
        assertThat(updatedUser.getName()).isEqualTo("Updated Target User");
    }

    @Test
    @DisplayName("Only SUPER_ADMIN can execute account deletions immediately (EXECUTE_NOW)")
    void testEarlyDeletionPermissions() throws Exception {
        User admin = createUser("Admin User", "admin@test.com", "Password123!", Role.ADMIN, true);
        User superAdmin = createUser("Super Admin", "superadmin@test.com", "Password123!", Role.SUPER_ADMIN, true);
        User target = createUser("Target User", "target@test.com", "Password123!", Role.USER, true);

        UserDeletionRequest deletionReq = UserDeletionRequest.builder()
                .user(target)
                .status(DeletionRequestStatus.SCHEDULED)
                .reason("GDPR request")
                .gracePeriodEndsAt(LocalDateTime.now().plusDays(30))
                .build();
        deletionReq = deletionRequestRepository.save(deletionReq);

        ReviewDeletionRequestDto reviewDto = new ReviewDeletionRequestDto();
        reviewDto.setAction("EXECUTE_NOW");
        reviewDto.setReason("Urgent regulatory compliance execution");

        // ADMIN attempting EXECUTE_NOW is rejected with 403
        String adminToken = generateToken(admin);
        mockMvc.perform(post("/api/admin/governance/deletions/" + deletionReq.getId() + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reviewDto)))
                .andExpect(status().isForbidden());

        // Cancel is allowed for ADMIN
        ReviewDeletionRequestDto cancelDto = new ReviewDeletionRequestDto();
        cancelDto.setAction("CANCEL");
        cancelDto.setReason("User withdrew deletion request");

        mockMvc.perform(post("/api/admin/governance/deletions/" + deletionReq.getId() + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cancelDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("AuditLogResponse properly masks sensitive Bearer tokens and passwords")
    void testAuditLogMasking() {
        String sensitiveDetails = "User login with Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.t-ID and password=SecretPassword123!";
        String masked = AuditLogResponse.maskSensitiveDetails(sensitiveDetails);

        assertThat(masked).doesNotContain("Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.e30.t-ID");
        assertThat(masked).contains("Bearer [REDACTED]");
        assertThat(masked).contains("[REDACTED]");
    }
}
