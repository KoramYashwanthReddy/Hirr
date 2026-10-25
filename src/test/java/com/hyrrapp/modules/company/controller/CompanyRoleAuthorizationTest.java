package com.hyrrapp.modules.company.controller;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class CompanyRoleAuthorizationTest {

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
    private JwtTokenProvider jwtTokenProvider;

    private Company companyA;
    private Company companyB;
    private final List<User> createdUsers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String namespace = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        companyA = companyRepository.save(Company.builder()
                .name("TechStax " + namespace)
                .domain("techstax-" + namespace + ".com")
                .build());
        companyB = companyRepository.save(Company.builder()
                .name("AcmeCorp " + namespace)
                .domain("acme-" + namespace + ".com")
                .build());
        createdUsers.clear();
    }

    @AfterEach
    void cleanUpOwnFixtures() {
        if (companyA != null && companyA.getId() != null) {
            companyMemberRepository.deleteAll(companyMemberRepository.findByCompanyId(companyA.getId()));
        }
        if (companyB != null && companyB.getId() != null) {
            companyMemberRepository.deleteAll(companyMemberRepository.findByCompanyId(companyB.getId()));
        }
        userRepository.deleteAll(createdUsers);
        if (companyA != null) companyRepository.delete(companyA);
        if (companyB != null) companyRepository.delete(companyB);
    }

    @Test
    @DisplayName("COMPANY_OWNER can access team list of their company")
    void testCompanyOwnerCanAccessTeam() throws Exception {
        User owner = userRepository.save(User.builder()
                .firstName("Owner").lastName("User").email("owner@techstax.com")
                .password("password").role(Role.COMPANY_OWNER).active(true).build());
        createdUsers.add(owner);

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(owner).role(CompanyRole.COMPANY_OWNER).status(CompanyMemberStatus.ACTIVE).build());

        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(owner));

        mockMvc.perform(get("/api/company/" + companyA.getId() + "/team")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Prevent Cross-Company Access: User from Company B cannot access Company A team")
    void testCrossCompanyAccessDenied() throws Exception {
        User userB = userRepository.save(User.builder()
                .firstName("UserB").lastName("Acme").email("userb@acme.com")
                .password("password").role(Role.RECRUITER).active(true).build());
        createdUsers.add(userB);

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(userB).role(CompanyRole.RECRUITER).status(CompanyMemberStatus.ACTIVE).build());

        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(userB));

        mockMvc.perform(get("/api/company/" + companyA.getId() + "/team")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Role Escalation Prevention: COMPANY_ADMIN cannot invite a COMPANY_OWNER")
    void testRoleEscalationPrevented() throws Exception {
        User admin = userRepository.save(User.builder()
                .firstName("CompAdmin").lastName("User").email("admin@techstax.com")
                .password("password").role(Role.COMPANY_ADMIN).active(true).build());
        createdUsers.add(admin);

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(admin).role(CompanyRole.COMPANY_ADMIN).status(CompanyMemberStatus.ACTIVE).build());

        String token = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(admin));

        String body = """
            {
                "email": "newowner@techstax.com",
                "firstName": "New",
                "lastName": "Owner",
                "role": "COMPANY_OWNER"
            }
            """;

        mockMvc.perform(post("/api/company/" + companyA.getId() + "/team/invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }
}
