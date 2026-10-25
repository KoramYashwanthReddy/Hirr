package com.hyrrapp.modules.integration.consent.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.integration.consent.dto.ApproveConsentRequest;
import com.hyrrapp.modules.integration.consent.dto.CreateConsentRequest;
import com.hyrrapp.modules.integration.consent.dto.RejectConsentRequest;
import com.hyrrapp.modules.integration.consent.dto.RevokeConsentRequest;
import com.hyrrapp.modules.integration.consent.entity.IntegrationConsent;
import com.hyrrapp.modules.integration.consent.model.AuthorizationMethod;
import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import com.hyrrapp.modules.integration.consent.repository.IntegrationConsentRepository;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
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

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IntegrationConsentControllerIntegrationTest {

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
    private IntegrationInstanceRepository instanceRepository;

    @Autowired
    private IntegrationConsentRepository consentRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    private User adminUser;
    private UserPrincipal adminPrincipal;

    private User companyAAdminUser;
    private UserPrincipal companyAAdminPrincipal;

    private User companyBUser;
    private UserPrincipal companyBPrincipal;

    private Company companyA;
    private Company companyB;

    private IntegrationInstance instanceA;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String suffix = UUID.randomUUID().toString().substring(0, 8);

        companyA = companyRepository.save(Company.builder()
                .name("Company A " + suffix)
                .domain("comp-a-" + suffix + ".com")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Company B " + suffix)
                .domain("comp-b-" + suffix + ".com")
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

        companyAAdminUser = userRepository.save(User.builder()
                .firstName("AdminA")
                .lastName("User")
                .email("admina-" + suffix + "@compa.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());
        companyAAdminPrincipal = UserPrincipal.create(companyAAdminUser);

        companyMemberRepository.save(CompanyMember.builder()
                .user(companyAAdminUser)
                .company(companyA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyBUser = userRepository.save(User.builder()
                .firstName("UserB")
                .lastName("Other")
                .email("userb-" + suffix + "@compb.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());
        companyBPrincipal = UserPrincipal.create(companyBUser);

        companyMemberRepository.save(CompanyMember.builder()
                .user(companyBUser)
                .company(companyB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        instanceA = instanceRepository.save(IntegrationInstance.builder()
                .instanceKey("inst-key-" + suffix)
                .providerId("github")
                .name("Company A GitHub")
                .scope(IntegrationScope.COMPANY)
                .companyId(companyA.getId())
                .userId(companyAAdminUser.getId())
                .createdBy(companyAAdminUser.getEmail())
                .status(IntegrationLifecycleState.CONNECTED)
                .enabled(true)
                .build());
    }

    // ─── Helper: save a consent record directly ───────────────────────────────

    private IntegrationConsent saveConsent(ConsentStatus status, String scopes) {
        IntegrationConsent.IntegrationConsentBuilder b = IntegrationConsent.builder()
                .instanceId(instanceA.getId())
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(companyA.getId())
                .userId(companyAAdminUser.getId())
                .requestingUserId(companyAAdminUser.getId())
                .requestedScopes(scopes)
                .status(status)
                .authorizationMethod(AuthorizationMethod.OAUTH2_PKCE);
        if (status == ConsentStatus.APPROVED || status == ConsentStatus.REVOKED) {
            b.grantedScopes(scopes).approvedAt(LocalDateTime.now());
        }
        return consentRepository.save(b.build());
    }

    // ─── Tests ───────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/v1/integrations/consents/requests creates a pending consent request")
    void testCreateConsentRequest() throws Exception {
        CreateConsentRequest request = CreateConsentRequest.builder()
                .instanceId(instanceA.getId())
                .requestedScopes(Set.of("repo", "read:user"))
                .accessPurpose("Sync code for technical evaluation")
                .authorizationMethod(AuthorizationMethod.OAUTH2_PKCE)
                .expiresInDays(30)
                .build();

        mockMvc.perform(post("/api/v1/integrations/consents/requests")
                        .with(user(companyAAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.providerId").value("github"))
                .andExpect(jsonPath("$.data.companyId").value(companyA.getId().intValue()))
                .andExpect(jsonPath("$.data.requestedScopes", hasSize(2)));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/consents/requests lists visible consent requests")
    void testListConsentRequests() throws Exception {
        saveConsent(ConsentStatus.PENDING, "repo");

        mockMvc.perform(get("/api/v1/integrations/consents/requests")
                        .param("companyId", companyA.getId().toString())
                        .with(user(companyAAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content", hasSize(greaterThanOrEqualTo(1))));
    }

    @Test
    @DisplayName("POST /api/v1/integrations/consents/requests/{id}/approve approves pending consent")
    void testApproveConsent() throws Exception {
        IntegrationConsent consent = saveConsent(ConsentStatus.PENDING, "repo,read:user");

        ApproveConsentRequest approveReq = ApproveConsentRequest.builder()
                .approvedScopes(Set.of("repo", "read:user"))
                .build();

        mockMvc.perform(post("/api/v1/integrations/consents/requests/{id}/approve", consent.getId())
                        .with(user(companyAAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approveReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.grantedScopes", hasSize(2)));
    }

    @Test
    @DisplayName("POST /api/v1/integrations/consents/requests/{id}/approve rejects cross-tenant approval (Company B cannot approve Company A)")
    void testApproveConsentCrossTenantForbidden() throws Exception {
        IntegrationConsent consent = saveConsent(ConsentStatus.PENDING, "repo");

        ApproveConsentRequest approveReq = ApproveConsentRequest.builder()
                .approvedScopes(Set.of("repo"))
                .build();

        mockMvc.perform(post("/api/v1/integrations/consents/requests/{id}/approve", consent.getId())
                        .with(user(companyBPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(approveReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/consents/requests/{id}/reject rejects consent request")
    void testRejectConsent() throws Exception {
        IntegrationConsent consent = saveConsent(ConsentStatus.PENDING, "repo");

        RejectConsentRequest rejectReq = RejectConsentRequest.builder()
                .reason("Denied by compliance audit")
                .build();

        mockMvc.perform(post("/api/v1/integrations/consents/requests/{id}/reject", consent.getId())
                        .with(user(companyAAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejectReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectionReason").value("Denied by compliance audit"));
    }

    @Test
    @DisplayName("POST /api/v1/integrations/consents/requests/{id}/revoke revokes approved consent")
    void testRevokeConsent() throws Exception {
        IntegrationConsent consent = saveConsent(ConsentStatus.APPROVED, "repo");

        RevokeConsentRequest revokeReq = RevokeConsentRequest.builder()
                .reason("Access no longer required")
                .attemptProviderRevocation(false)
                .build();

        mockMvc.perform(post("/api/v1/integrations/consents/requests/{id}/revoke", consent.getId())
                        .with(user(companyAAdminPrincipal))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(revokeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("REVOKED"))
                .andExpect(jsonPath("$.data.revocationReason").value("Access no longer required"));
    }

    @Test
    @DisplayName("GET /api/v1/integrations/consents/instances/{instanceId}/status returns authorization status")
    void testGetInstanceConsentStatus() throws Exception {
        IntegrationConsent consent = consentRepository.save(IntegrationConsent.builder()
                .instanceId(instanceA.getId())
                .providerId("github")
                .scope(IntegrationScope.COMPANY)
                .companyId(companyA.getId())
                .userId(companyAAdminUser.getId())
                .requestingUserId(companyAAdminUser.getId())
                .requestedScopes("repo")
                .grantedScopes("repo")
                .status(ConsentStatus.APPROVED)
                .authorizationMethod(AuthorizationMethod.OAUTH2_PKCE)
                .approvedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusDays(30))
                .build());

        mockMvc.perform(get("/api/v1/integrations/consents/instances/{instanceId}/status", instanceA.getId())
                        .with(user(companyAAdminPrincipal)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.authorized").value(true))
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.effectiveScopes", hasItem("repo")));
    }

    @Test
    @DisplayName("Unauthenticated requests return 401 Unauthorized")
    void testUnauthenticatedAccess() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/consents/requests"))
                .andExpect(status().isUnauthorized());
    }
}
