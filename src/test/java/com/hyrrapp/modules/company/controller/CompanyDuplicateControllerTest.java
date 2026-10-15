package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyDuplicateCheckRequest;
import com.hyrrapp.modules.company.dto.DuplicateResolutionRequest;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyDuplicateInvestigationRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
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

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 21: Company Duplicate Controller REST & Security Tests")
public class CompanyDuplicateControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private CompanyDuplicateInvestigationRepository investigationRepository;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;
    private String userToken;
    private String ownerToken;

    private User adminUser;
    private User regularUser;
    private User ownerUser;
    private Company existingCompany;
    private Company candidateCompany;
    private CompanyDuplicateInvestigation testInvestigation;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        adminUser = userRepository.save(User.builder()
                .firstName("Admin")
                .lastName("Reviewer")
                .name("Admin Reviewer")
                .email("admin-dup-" + suffix + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        regularUser = userRepository.save(User.builder()
                .firstName("Job")
                .lastName("Seeker")
                .name("Job Seeker")
                .email("user-dup-" + suffix + "@gmail.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        ownerUser = userRepository.save(User.builder()
                .firstName("Company")
                .lastName("Owner")
                .name("Company Owner")
                .email("owner-dup-" + suffix + "@company.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        adminToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
        userToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));
        ownerToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerUser));

        existingCompany = companyRepository.save(Company.builder()
                .name("Existing Tech Corp " + suffix)
                .domain("existingtech" + suffix + ".com")
                .businessRegistrationNo("REG-" + suffix)
                .taxIdEin("TAX-" + suffix)
                .country("India")
                .build());

        candidateCompany = companyRepository.save(Company.builder()
                .name("Candidate Tech Corp " + suffix)
                .domain("candidatetech" + suffix + ".com")
                .businessRegistrationNo("REG-" + suffix)
                .taxIdEin("TAX-" + suffix)
                .country("India")
                .build());

        testInvestigation = investigationRepository.save(CompanyDuplicateInvestigation.builder()
                .investigationNumber("DUP-INV-" + suffix)
                .candidateCompany(candidateCompany)
                .matchedCompany(existingCompany)
                .confidence(DuplicateMatchConfidence.EXACT_IDENTIFIER_MATCH)
                .status(DuplicateInvestigationStatus.DETECTED)
                .matchScore(80.0)
                .matchedIdentifiers("business_registration_no")
                .matchReasons("Exact registration number match")
                .build());
    }

    @org.junit.jupiter.api.AfterEach
    public void tearDown() {
        investigationRepository.deleteAll();
    }

    @Test
    @DisplayName("Public duplicate check: clean input returns canProceed = true, no conflict")
    void testPublicDuplicateCheckClean() throws Exception {
        CompanyDuplicateCheckRequest req = CompanyDuplicateCheckRequest.builder()
                .companyName("Unique Brand New Organization " + UUID.randomUUID())
                .domain("uniquepath" + UUID.randomUUID() + ".io")
                .registrationNumber("UNQ-REG-" + UUID.randomUUID())
                .taxId("UNQ-TAX-" + UUID.randomUUID())
                .country("India")
                .build();

        mockMvc.perform(post("/api/v1/company-verification/check-duplicates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasConflict").value(false))
                .andExpect(jsonPath("$.data.canProceed").value(true))
                .andExpect(jsonPath("$.data.matchConfidence").value("NO_MATCH"));
    }

    @Test
    @DisplayName("Anti-enumeration: anonymous check with matching regNo blocks but conceals internal case number")
    void testAntiEnumerationAnonymousCheck() throws Exception {
        CompanyDuplicateCheckRequest req = CompanyDuplicateCheckRequest.builder()
                .companyName("Attacker Corp")
                .domain("attacker.com")
                .registrationNumber(existingCompany.getBusinessRegistrationNo())
                .taxId("DIFF-TAX")
                .country("India")
                .build();

        mockMvc.perform(post("/api/v1/company-verification/check-duplicates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasConflict").value(true))
                .andExpect(jsonPath("$.data.canProceed").value(false))
                .andExpect(jsonPath("$.data.matchConfidence").value("EXACT_IDENTIFIER_MATCH"))
                .andExpect(jsonPath("$.data.existingCaseNumber").doesNotExist()) // Masked for third parties!
                .andExpect(jsonPath("$.data.matchReasons").doesNotExist());
    }

    @Test
    @DisplayName("Security: Unauthenticated access to /api/admin/verifications/duplicates is 401 Unauthorized")
    void testUnauthenticatedAdminQueueAccess() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/duplicates"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Security: Regular USER role on /api/admin/verifications/duplicates is 403 Forbidden")
    void testNonAdminQueueAccessForbidden() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/duplicates")
                        .header("Authorization", userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin queue: SUPER_ADMIN retrieves paged investigations with 200 OK")
    void testAdminQueueSuccess() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/duplicates")
                        .header("Authorization", adminToken)
                        .param("status", "DETECTED")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.content[0].investigationNumber").isNotEmpty());
    }

    @Test
    @DisplayName("Admin detail: SUPER_ADMIN retrieves side-by-side comparison with permitted actions")
    void testAdminInvestigationDetails() throws Exception {
        mockMvc.perform(get("/api/admin/verifications/duplicates/" + testInvestigation.getId())
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.investigationNumber").value(testInvestigation.getInvestigationNumber()))
                .andExpect(jsonPath("$.data.candidateCompanyName").value(candidateCompany.getName()))
                .andExpect(jsonPath("$.data.matchedCompanyName").value(existingCompany.getName()))
                .andExpect(jsonPath("$.data.permittedActions", hasItem("MARK_CONFIRMED_DUPLICATE")))
                .andExpect(jsonPath("$.data.permittedActions", hasItem("MARK_FALSE_POSITIVE")));
    }

    @Test
    @DisplayName("Admin resolve: records resolution action and transitions status")
    void testAdminResolveInvestigation() throws Exception {
        DuplicateResolutionRequest request = DuplicateResolutionRequest.builder()
                .action(DuplicateResolutionAction.MARK_FALSE_POSITIVE)
                .notes("Verified legitimate subsidiary with separate legal incorporation.")
                .build();

        mockMvc.perform(post("/api/admin/verifications/duplicates/" + testInvestigation.getId() + "/resolve")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.newStatus").value("NOT_A_DUPLICATE"))
                .andExpect(jsonPath("$.data.actionTaken").value("MARK_FALSE_POSITIVE"));
    }

    @Test
    @DisplayName("Idempotency: Replaying resolution with same Idempotency-Key returns cached replay")
    void testResolutionIdempotencyReplayAndConflict() throws Exception {
        String idempKey = "idemp-res-" + UUID.randomUUID();

        // Create a dedicated investigation for this test
        CompanyDuplicateInvestigation inv = investigationRepository.save(CompanyDuplicateInvestigation.builder()
                .investigationNumber("DUP-INV-IDEMP-" + UUID.randomUUID().toString().substring(0, 6))
                .candidateCompany(candidateCompany)
                .matchedCompany(existingCompany)
                .confidence(DuplicateMatchConfidence.STRONG_MATCH)
                .status(DuplicateInvestigationStatus.DETECTED)
                .matchScore(65.0)
                .build());

        DuplicateResolutionRequest request = DuplicateResolutionRequest.builder()
                .action(DuplicateResolutionAction.DISMISS)
                .notes("Dismissed duplicate review")
                .build();

        // 1st request -> executes and succeeds
        mockMvc.perform(post("/api/admin/verifications/duplicates/" + inv.getId() + "/resolve")
                        .header("Authorization", adminToken)
                        .header("Idempotency-Key", idempKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newStatus").value("DISMISSED"));

        // 2nd request with exact same key + payload -> returns cached replay (200 OK)
        mockMvc.perform(post("/api/admin/verifications/duplicates/" + inv.getId() + "/resolve")
                        .header("Authorization", adminToken)
                        .header("Idempotency-Key", idempKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("idempotent replay")))
                .andExpect(jsonPath("$.data.newStatus").value("DISMISSED"));

        // 3rd request with same key + different payload -> returns 409 Conflict
        DuplicateResolutionRequest conflictingRequest = DuplicateResolutionRequest.builder()
                .action(DuplicateResolutionAction.MARK_CONFIRMED_DUPLICATE)
                .notes("Different notes indicating a conflict")
                .build();

        mockMvc.perform(post("/api/admin/verifications/duplicates/" + inv.getId() + "/resolve")
                        .header("Authorization", adminToken)
                        .header("Idempotency-Key", idempKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(conflictingRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already been used with a different request payload")));
    }
}
