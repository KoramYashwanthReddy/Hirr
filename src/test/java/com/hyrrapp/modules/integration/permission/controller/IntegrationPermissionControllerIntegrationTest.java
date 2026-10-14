package com.hyrrapp.modules.integration.permission.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.permission.dto.UpdateRoleIntegrationPermissionsRequest;
import com.hyrrapp.modules.integration.permission.model.IntegrationPermission;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IntegrationPermissionControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private UserPrincipal adminPrincipal;

    private User companyAdminUser;
    private UserPrincipal companyAdminPrincipal;

    private User unaffiliatedUser;
    private UserPrincipal unaffiliatedPrincipal;

    private Company companyA;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        companyA = companyRepository.save(Company.builder()
                .name("Acme Integrations " + suffix)
                .domain("acme-" + suffix + ".com")
                .build());

        adminUser = userRepository.save(User.builder()
                .firstName("Platform")
                .lastName("Admin")
                .email("admin-" + suffix + "@hyrrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.SUPER_ADMIN)
                .enabled(true)
                .build());
        adminPrincipal = UserPrincipal.create(adminUser);

        companyAdminUser = userRepository.save(User.builder()
                .firstName("Company")
                .lastName("Admin")
                .email("company-admin-" + suffix + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());
        companyAdminPrincipal = UserPrincipal.create(companyAdminUser);

        companyMemberRepository.save(CompanyMember.builder()
                .user(companyAdminUser)
                .company(companyA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        unaffiliatedUser = userRepository.save(User.builder()
                .firstName("Unaffiliated")
                .lastName("Candidate")
                .email("user-" + suffix + "@candidate.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());
        unaffiliatedPrincipal = UserPrincipal.create(unaffiliatedUser);
    }

    @Test
    @DisplayName("GET /api/v1/integrations/permissions/definitions returns all canonical definitions")
    void testGetPermissionDefinitions() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/permissions/definitions")
                        .with(user(companyAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThan(10))))
                .andExpect(jsonPath("$.data[?(@.name == 'INTEGRATION_CATALOG_READ')]").exists())
                .andExpect(jsonPath("$.data[?(@.name == 'INTEGRATION_PLATFORM_ADMIN')].platformRestricted").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/permissions/definitions unauthenticated returns 401")
    void testGetPermissionDefinitionsUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/permissions/definitions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/v1/integrations/permissions/roles returns roles for company admin")
    void testGetCompanyRolePermissionsSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/permissions/roles")
                        .param("companyId", companyA.getId().toString())
                        .with(user(companyAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(5))))
                .andExpect(jsonPath("$.data[?(@.role == 'SUPER_ADMIN')].configurable").value(false))
                .andExpect(jsonPath("$.data[?(@.role == 'COMPANY_OWNER')].configurable").value(false))
                .andExpect(jsonPath("$.data[?(@.role == 'RECRUITER')].configurable").value(true));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/permissions/roles forbidden for user from different tenant")
    void testGetCompanyRolePermissionsForbiddenForUnaffiliatedUser() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/permissions/roles")
                        .param("companyId", companyA.getId().toString())
                        .with(user(unaffiliatedPrincipal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PUT /api/v1/integrations/permissions/roles updates role permissions and strips platform permissions")
    void testUpdateRolePermissionsSuccess() throws Exception {
        UpdateRoleIntegrationPermissionsRequest request = UpdateRoleIntegrationPermissionsRequest.builder()
                .role(CompanyRole.RECRUITER)
                .permissions(Set.of(
                        IntegrationPermission.INTEGRATION_INSTANCE_READ,
                        IntegrationPermission.INTEGRATION_CONNECT,
                        IntegrationPermission.INTEGRATION_TEST,
                        IntegrationPermission.INTEGRATION_PLATFORM_ADMIN // Privilege escalation attempt
                ))
                .reason("Configured recruiter permissions for recruiting team")
                .build();

        mockMvc.perform(put("/api/v1/integrations/permissions/roles")
                        .param("companyId", companyA.getId().toString())
                        .with(user(companyAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.role").value("RECRUITER"))
                .andExpect(jsonPath("$.data.permissions", hasItem("INTEGRATION_INSTANCE_READ")))
                .andExpect(jsonPath("$.data.permissions", hasItem("INTEGRATION_CONNECT")))
                // Ensure platform-restricted permission was stripped
                .andExpect(jsonPath("$.data.permissions", not(hasItem("INTEGRATION_PLATFORM_ADMIN"))));
    }

    @Test
    @DisplayName("PUT /api/v1/integrations/permissions/roles rejects modifying COMPANY_OWNER role")
    void testUpdateCompanyOwnerRoleRejected() throws Exception {
        UpdateRoleIntegrationPermissionsRequest request = UpdateRoleIntegrationPermissionsRequest.builder()
                .role(CompanyRole.COMPANY_OWNER)
                .permissions(Set.of(IntegrationPermission.INTEGRATION_INSTANCE_READ))
                .reason("Unauthorized attempt")
                .build();

        mockMvc.perform(put("/api/v1/integrations/permissions/roles")
                        .param("companyId", companyA.getId().toString())
                        .with(user(companyAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }
}
