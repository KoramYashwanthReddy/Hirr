package com.hyrrapp.modules.superadmin.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.dto.CreateAdminRequest;
import com.hyrrapp.modules.superadmin.dto.UpdateStatusRequest;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class SuperAdminControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SuperAdminAuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User superAdminUser;
    private User adminUser;
    private User regularUser;

    private String superAdminToken;
    private String adminToken;
    private String userToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        auditLogRepository.deleteAll();
        userRepository.deleteAll();

        superAdminUser = userRepository.save(User.builder()
                .name("Super Admin User")
                .email("superadmin@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        adminUser = userRepository.save(User.builder()
                .name("Admin User")
                .email("admin@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.ADMIN)
                .active(true)
                .build());

        regularUser = userRepository.save(User.builder()
                .name("Regular User")
                .email("user@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());

        superAdminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(superAdminUser));
        adminToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
        userToken = tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));
    }

    @Test
    @DisplayName("GET /api/super-admin/dashboard - Should allow access for SUPER_ADMIN")
    void getDashboard_SuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/super-admin/dashboard")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalUsers").value(3))
                .andExpect(jsonPath("$.data.totalAdmins").value(1));
    }

    @Test
    @DisplayName("GET /api/super-admin/dashboard - Should forbid access for ADMIN")
    void getDashboard_Admin_Forbidden() throws Exception {
        mockMvc.perform(get("/api/super-admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/super-admin/dashboard - Should forbid access for USER")
    void getDashboard_User_Forbidden() throws Exception {
        mockMvc.perform(get("/api/super-admin/dashboard")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/super-admin/admins - Should return list of admins for SUPER_ADMIN")
    void getAdmins_SuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/super-admin/admins")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].email").value("admin@hyrrapp.com"));
    }

    @Test
    @DisplayName("POST /api/super-admin/admins - Should create new admin for SUPER_ADMIN")
    void createAdmin_SuperAdmin_Success() throws Exception {
        CreateAdminRequest request = new CreateAdminRequest();
        request.setName("New Admin");
        request.setEmail("newadmin@hyrrapp.com");
        request.setPassword("SecurePass123!");

        mockMvc.perform(post("/api/super-admin/admins")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("newadmin@hyrrapp.com"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"));

        User created = userRepository.findByEmail("newadmin@hyrrapp.com").orElse(null);
        assertThat(created).isNotNull();
        assertThat(created.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @DisplayName("GET /api/super-admin/users - Should return user list for SUPER_ADMIN")
    void getUsers_SuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/super-admin/users")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("PATCH /api/super-admin/users/{id}/status - Should toggle user active status")
    void updateUserStatus_SuperAdmin_Success() throws Exception {
        UpdateStatusRequest request = new UpdateStatusRequest();
        request.setActive(false);

        mockMvc.perform(patch("/api/super-admin/users/" + regularUser.getId() + "/status")
                        .header("Authorization", "Bearer " + superAdminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.active").value(false));

        User updated = userRepository.findById(regularUser.getId()).orElseThrow();
        assertThat(updated.isActive()).isFalse();
    }

    @Test
    @DisplayName("GET /api/super-admin/audit-logs - Should return audit logs for SUPER_ADMIN")
    void getAuditLogs_SuperAdmin_Success() throws Exception {
        mockMvc.perform(get("/api/super-admin/audit-logs")
                        .header("Authorization", "Bearer " + superAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
