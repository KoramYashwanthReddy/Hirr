package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CreateDepartmentRequest;
import com.hyrrapp.modules.company.entity.DepartmentStatus;
import com.hyrrapp.modules.company.entity.WorkMode;
import com.hyrrapp.modules.company.repository.DepartmentRepository;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "spring.sql.init.mode=never",
    "app.redis.enabled=false"
})
class DepartmentControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private User testOwner;
    private Company testCompany;
    private String jwtToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        departmentRepository.deleteAll();
        companyMemberRepository.deleteAll();
        companyRepository.deleteAll();
        userRepository.deleteAll();

        testOwner = User.builder()
                .firstName("Koram")
                .lastName("Bhupal Reddy")
                .name("Koram Bhupal Reddy")
                .email("deptowner@careertrack.io")
                .password(passwordEncoder.encode("Secret123!"))
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build();
        testOwner = userRepository.save(testOwner);

        testCompany = Company.builder()
                .name("Google")
                .domain("google.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build();
        testCompany = companyRepository.save(testCompany);

        com.hyrrapp.modules.company.entity.CompanyMember member = com.hyrrapp.modules.company.entity.CompanyMember.builder()
                .user(testOwner)
                .company(testCompany)
                .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                .build();
        companyMemberRepository.save(member);

        UserPrincipal principal = UserPrincipal.create(testOwner);
        jwtToken = jwtTokenProvider.generateTokenFromUserDetails(principal);
    }

    @Test
    @DisplayName("POST /api/company/departments - Successfully create department with all form fields")
    void testCreateDepartmentSuccess() throws Exception {
        CreateDepartmentRequest req = CreateDepartmentRequest.builder()
                .name("Engineering & Technology")
                .code("ENG")
                .description("Core software development and technology operations")
                .division("Software Division")
                .costCenter("CC-102")
                .status(DepartmentStatus.ACTIVE)
                .hiringQuota(15)
                .budgetCode("BUD-ENG-2026")
                .location("Hyderabad HQ")
                .workMode(WorkMode.HYBRID)
                .visibleToTeamMembers(true)
                .restrictJobCreation(false)
                .build();

        mockMvc.perform(post("/api/company/departments")
                        .header("Authorization", "Bearer " + jwtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.name", is("Engineering & Technology")))
                .andExpect(jsonPath("$.data.code", is("ENG")))
                .andExpect(jsonPath("$.data.description", is("Core software development and technology operations")))
                .andExpect(jsonPath("$.data.division", is("Software Division")))
                .andExpect(jsonPath("$.data.costCenter", is("CC-102")))
                .andExpect(jsonPath("$.data.hiringQuota", is(15)))
                .andExpect(jsonPath("$.data.budgetCode", is("BUD-ENG-2026")))
                .andExpect(jsonPath("$.data.workMode", is("HYBRID")))
                .andExpect(jsonPath("$.data.visibleToTeamMembers", is(true)))
                .andExpect(jsonPath("$.data.restrictJobCreation", is(false)));
    }

    @Test
    @DisplayName("POST /api/company/departments - Fails when creating department with duplicate code")
    void testCreateDepartmentDuplicateCodeFails() throws Exception {
        CreateDepartmentRequest firstReq = CreateDepartmentRequest.builder()
                .name("Engineering")
                .code("ENG")
                .build();

        mockMvc.perform(post("/api/company/departments")
                        .header("Authorization", "Bearer " + jwtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(firstReq)))
                .andExpect(status().isCreated());

        CreateDepartmentRequest secondReq = CreateDepartmentRequest.builder()
                .name("Enterprise Engineering")
                .code("ENG")
                .build();

        mockMvc.perform(post("/api/company/departments")
                        .header("Authorization", "Bearer " + jwtToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success", is(false)));
    }

    @Test
    @DisplayName("GET /api/company/departments/check-code - Returns code availability status")
    void testCheckCodeAvailability() throws Exception {
        mockMvc.perform(get("/api/company/departments/check-code")
                        .header("Authorization", "Bearer " + jwtToken)
                        .param("code", "ENG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.available", is(true)));
    }
}
