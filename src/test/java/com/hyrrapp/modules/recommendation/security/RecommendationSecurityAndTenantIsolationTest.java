package com.hyrrapp.modules.recommendation.security;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 36: Recommendation Security, RBAC & Multi-Tenant Isolation Tests")
class RecommendationSecurityAndTenantIsolationTest {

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

    private User jobSeeker;
    private User recruiter;
    private User interviewer;
    private User companyOwnerA;
    private User companyOwnerB;
    private User superAdmin;

    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String namespace = UUID.randomUUID().toString().replace("-", "").substring(0, 8);

        // 1. Setup Companies (Tenants)
        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp " + namespace)
                .domain("acme-" + namespace + ".com")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Global " + namespace)
                .domain("betaglobal-" + namespace + ".com")
                .build());

        // 2. Setup Users across Roles
        jobSeeker = userRepository.save(User.builder()
                .firstName("Alice").lastName("JobSeeker")
                .email("alice.seeker+" + namespace + "@example.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        recruiter = userRepository.save(User.builder()
                .firstName("Rachel").lastName("Recruiter")
                .email("rachel.recruiter+" + namespace + "@acme.com")
                .password("encoded_pass")
                .role(Role.RECRUITER)
                .active(true)
                .build());

        interviewer = userRepository.save(User.builder()
                .firstName("Ian").lastName("Interviewer")
                .email("ian.interviewer+" + namespace + "@acme.com")
                .password("encoded_pass")
                .role(Role.INTERVIEWER)
                .active(true)
                .build());

        companyOwnerA = userRepository.save(User.builder()
                .firstName("Oscar").lastName("OwnerA")
                .email("oscar.owner+" + namespace + "@acme.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        companyOwnerB = userRepository.save(User.builder()
                .firstName("Bob").lastName("OwnerB")
                .email("bob.owner+" + namespace + "@betaglobal.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        superAdmin = userRepository.save(User.builder()
                .firstName("Sam").lastName("SuperAdmin")
                .email("sam.superadmin+" + namespace + "@platform.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        // 3. Setup Tenant Memberships
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(companyOwnerA)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(companyOwnerB)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiter)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());
    }

    private String tokenFor(User user) {
        return jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));
    }

    @Test
    @DisplayName("1. Anonymous request to recommendation feed must be rejected with 401")
    void testAnonymousAccessDenied() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("2. Anonymous request to company intelligence must be rejected with 401")
    void testAnonymousCompanyIntelligenceDenied() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyA.getId() + "/intelligence")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("3. Job Seeker (ROLE_USER) can access personal job recommendations")
    void testJobSeekerCanAccessPersonalJobFeed() throws Exception {
        String token = tokenFor(jobSeeker);

        mockMvc.perform(get("/api/v1/recommendations/jobs")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("4. Job Seeker (ROLE_USER) is strictly forbidden from accessing company intelligence (403)")
    void testJobSeekerDeniedCompanyIntelligence() throws Exception {
        String token = tokenFor(jobSeeker);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyA.getId() + "/intelligence")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("5. Interviewer (ROLE_INTERVIEWER) is forbidden from accessing company-wide hiring intelligence (403)")
    void testInterviewerDeniedCompanyIntelligence() throws Exception {
        String token = tokenFor(interviewer);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyA.getId() + "/intelligence")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("6. Recruiter (ROLE_RECRUITER) is forbidden from accessing company-owner intelligence (403)")
    void testRecruiterDeniedCompanyIntelligence() throws Exception {
        String token = tokenFor(recruiter);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyA.getId() + "/intelligence")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("7. Tenant Isolation: Company Owner A CANNOT access Company B hiring intelligence (403)")
    void testCrossTenantAccessDenied() throws Exception {
        String tokenOwnerA = tokenFor(companyOwnerA);

        // Attempt cross-tenant breach: Owner A -> Company B
        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyB.getId() + "/intelligence")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("8. Tenant Authorized: Company Owner A can access their own Company A hiring intelligence (200)")
    void testAuthorizedCompanyOwnerAccess() throws Exception {
        String tokenOwnerA = tokenFor(companyOwnerA);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyA.getId() + "/intelligence")
                        .header("Authorization", "Bearer " + tokenOwnerA)
                        .header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(companyA.getId()));
    }

    @Test
    @DisplayName("9. Super Admin platform oversight: Super Admin can access Company A intelligence (200)")
    void testSuperAdminAccessPlatformOversight() throws Exception {
        String tokenSuperAdmin = tokenFor(superAdmin);

        mockMvc.perform(get("/api/v1/recommendations/unified/company/" + companyA.getId() + "/intelligence")
                        .header("Authorization", "Bearer " + tokenSuperAdmin)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }
}
