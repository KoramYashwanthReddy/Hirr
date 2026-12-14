package com.hyrrapp.modules.admin.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class PlatformAdminSecurityTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private User platformAdmin;
    private User superAdmin;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        userRepository.deleteAll();

        platformAdmin = userRepository.save(User.builder()
                .firstName("Platform").lastName("Admin").email("admin@hyrrapp.com")
                .password("password").role(Role.ADMIN).active(true).build());

        superAdmin = userRepository.save(User.builder()
                .firstName("Super").lastName("Admin").email("superadmin@hyrrapp.com")
                .password("password").role(Role.SUPER_ADMIN).active(true).build());
    }

    @Test
    @DisplayName("ADMIN can access platform admin endpoints /api/admin/users")
    void testAdminCanAccessAdminEndpoints() throws Exception {
        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(platformAdmin));

        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("ADMIN cannot access SUPER_ADMIN restricted destructive endpoints")
    void testAdminCannotAccessSuperAdminEndpoints() throws Exception {
        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(platformAdmin));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/super-admin/users/999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
