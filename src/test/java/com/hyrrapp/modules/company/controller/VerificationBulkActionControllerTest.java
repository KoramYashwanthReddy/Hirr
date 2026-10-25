package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.BulkActionRequest;
import com.hyrrapp.modules.company.dto.BulkExportRequest;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationBulkActionType;
import com.hyrrapp.modules.company.entity.VerificationBulkOperation;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkItemResultRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkOperationRepository;
import com.hyrrapp.modules.email.repository.EmailMessageRepository;
import com.hyrrapp.modules.notification.repository.NotificationRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class VerificationBulkActionControllerTest {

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
    private VerificationBulkOperationRepository bulkOperationRepository;

    @Autowired
    private VerificationBulkItemResultRepository bulkItemResultRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;
    private String ownerToken;
    private String userToken;

    private User adminUser;
    private User reviewerUser;
    private User ownerUser;
    private User regularUser;
    private Company company1;
    private Company company2;
    private CompanyVerificationCase app1;
    private CompanyVerificationCase app2;

    @BeforeEach
    public void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        adminUser = userRepository.save(User.builder()
                .firstName("Super")
                .lastName("Admin")
                .name("Super Admin")
                .email("admin-bulk-" + UUID.randomUUID() + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        reviewerUser = userRepository.save(User.builder()
                .firstName("Reviewer")
                .lastName("Admin")
                .name("Reviewer Admin")
                .email("reviewer-bulk-" + UUID.randomUUID() + "@hyrrapp.com")
                .password("encoded_pass")
                .role(Role.ADMIN)
                .active(true)
                .build());

        ownerUser = userRepository.save(User.builder()
                .firstName("Company")
                .lastName("Owner")
                .name("Company Owner")
                .email("owner-bulk-" + UUID.randomUUID() + "@corp.com")
                .password("encoded_pass")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        regularUser = userRepository.save(User.builder()
                .firstName("Regular")
                .lastName("User")
                .name("Regular User")
                .email("user-bulk-" + UUID.randomUUID() + "@gmail.com")
                .password("encoded_pass")
                .role(Role.USER)
                .active(true)
                .build());

        adminToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(adminUser));
        ownerToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(ownerUser));
        userToken = "Bearer " + tokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));

        String namespace = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        company1 = companyRepository.save(Company.builder()
                .name("Bulk Company 1 " + namespace)
                .domain("bulk1-" + namespace + ".com")
                .country("India")
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus("UNDER_REVIEW")
                .build());

        company2 = companyRepository.save(Company.builder()
                .name("Bulk Company 2 " + namespace)
                .domain("bulk2-" + namespace + ".com")
                .country("India")
                .status("UNDER_VERIFICATION")
                .verification("PENDING")
                .verificationStatus("UNDER_REVIEW")
                .build());

        app1 = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-" + UUID.randomUUID().toString().substring(0, 8))
                .company(company1)
                .ownerUser(ownerUser)
                .status(VerificationCaseStatus.SUBMITTED)
                .build());

        app2 = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-" + UUID.randomUUID().toString().substring(0, 8))
                .company(company2)
                .ownerUser(ownerUser)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build());
    }

    @AfterEach
    public void cleanupOwnFixtures() {
        List<User> testUsers = java.util.Arrays.asList(adminUser, reviewerUser, ownerUser, regularUser)
                .stream().filter(java.util.Objects::nonNull).toList();
        for (User testUser : testUsers) {
            if (testUser.getId() != null) {
                for (VerificationBulkOperation operation : bulkOperationRepository
                        .findByInitiatedBy_IdOrderByCreatedAtDesc(testUser.getId())) {
                    bulkItemResultRepository.deleteAll(bulkItemResultRepository.findByBulkOperationId(operation.getId()));
                    bulkOperationRepository.delete(operation);
                }
            }
        }
        caseRepository.deleteAllById(java.util.Arrays.asList(app1, app2).stream()
                .filter(java.util.Objects::nonNull)
                .map(CompanyVerificationCase::getId)
                .filter(java.util.Objects::nonNull)
                .toList());
        if (company1 != null && company1.getId() != null) {
            companyMemberRepository.deleteAll(companyMemberRepository.findByCompanyId(company1.getId()));
        }
        if (company2 != null && company2.getId() != null) {
            companyMemberRepository.deleteAll(companyMemberRepository.findByCompanyId(company2.getId()));
        }
        companyRepository.deleteAll(java.util.Arrays.asList(company1, company2).stream()
                .filter(java.util.Objects::nonNull).toList());
        for (User testUser : testUsers) {
            if (testUser.getId() != null) {
                emailMessageRepository.deleteAll(emailMessageRepository
                        .findByUserId(testUser.getId(), Pageable.unpaged()).getContent());
                notificationRepository.deleteAll(notificationRepository
                        .findByUserId(testUser.getId(), Pageable.unpaged()).getContent());
            }
        }
        userRepository.deleteAll(testUsers);
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/bulk-actions without auth returns 401")
    public void testBulkActionUnauthenticatedReturns401() throws Exception {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(app1.getId()))
                .targetReviewerUserId(reviewerUser.getId())
                .build();

        mockMvc.perform(post("/api/v1/company-verification/bulk-actions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/bulk-actions with COMPANY_OWNER returns 403 Forbidden")
    public void testBulkActionCompanyOwnerReturns403() throws Exception {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(app1.getId()))
                .targetReviewerUserId(reviewerUser.getId())
                .build();

        mockMvc.perform(post("/api/v1/company-verification/bulk-actions")
                        .header("Authorization", ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/bulk-actions with regular USER returns 403 Forbidden")
    public void testBulkActionUserReturns403() throws Exception {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(app1.getId()))
                .targetReviewerUserId(reviewerUser.getId())
                .build();

        mockMvc.perform(post("/api/v1/company-verification/bulk-actions")
                        .header("Authorization", userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/bulk-actions with invalid payload returns 400 Bad Request")
    public void testBulkActionInvalidPayloadReturns400() throws Exception {
        // Missing action and empty caseIds
        BulkActionRequest request = BulkActionRequest.builder()
                .caseIds(List.of())
                .build();

        mockMvc.perform(post("/api/v1/company-verification/bulk-actions")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/bulk-actions executes ASSIGN_REVIEWER successfully")
    public void testBulkActionAssignReviewerSuccess() throws Exception {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(app1.getId(), app2.getId()))
                .targetReviewerUserId(reviewerUser.getId())
                .notes("Bulk reviewer assignment test")
                .build();

        mockMvc.perform(post("/api/v1/company-verification/bulk-actions")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.action", is("ASSIGN_REVIEWER")))
                .andExpect(jsonPath("$.data.totalItems", is(2)))
                .andExpect(jsonPath("$.data.successfulItems", is(2)))
                .andExpect(jsonPath("$.data.failedItems", is(0)));
    }

    @Test
    @DisplayName("GET /api/v1/company-verification/bulk-actions/{operationId} returns 404 for unknown operation")
    public void testGetBulkOperationUnknownReturns404() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/bulk-actions/9999999")
                        .header("Authorization", adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/v1/company-verification/bulk-actions/reviewers returns active reviewers")
    public void testGetEligibleReviewersSuccess() throws Exception {
        mockMvc.perform(get("/api/v1/company-verification/bulk-actions/reviewers")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data", not(empty())));
    }

    @Test
    @DisplayName("POST /api/v1/company-verification/bulk-actions/export returns CSV stream")
    public void testBulkExportCsvSuccess() throws Exception {
        BulkExportRequest exportRequest = BulkExportRequest.builder()
                .caseIds(List.of(app1.getId(), app2.getId()))
                .build();

        mockMvc.perform(post("/api/v1/company-verification/bulk-actions/export")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(exportRequest)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("verification_cases_export.csv")))
                .andExpect(content().string(containsString("Case Number,Company Name,Legal Name,Domain,Country,Status,Current Stage,Priority,Submitted At,Assigned Reviewer")));
    }

    @Test
    @DisplayName("Alias route /api/admin/verifications/bulk-actions functions identically")
    public void testAdminAliasRouteSuccess() throws Exception {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(app1.getId()))
                .targetReviewerUserId(reviewerUser.getId())
                .build();

        mockMvc.perform(post("/api/admin/verifications/bulk-actions")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.action", is("ASSIGN_REVIEWER")))
                .andExpect(jsonPath("$.data.totalItems", is(1)))
                .andExpect(jsonPath("$.data.successfulItems", is(1)))
                .andExpect(jsonPath("$.data.failedItems", is(0)));
    }
}
