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

    @Autowired(required = false)
    private com.hyrrapp.modules.company.repository.CompanyDuplicateInvestigationRepository duplicateInvestigationRepository;

    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        if (duplicateInvestigationRepository != null) {
            duplicateInvestigationRepository.deleteAll();
        }
        companyMemberRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        companyA = companyRepository.save(Company.builder().name("TechStax").domain("techstax.com").build());
        companyB = companyRepository.save(Company.builder().name("AcmeCorp").domain("acme.com").build());
    }

    @Test
    @DisplayName("COMPANY_OWNER can access team list of their company")
    void testCompanyOwnerCanAccessTeam() throws Exception {
        User owner = userRepository.save(User.builder()
                .firstName("Owner").lastName("User").email("owner@techstax.com")
                .password("password").role(Role.COMPANY_OWNER).active(true).build());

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
