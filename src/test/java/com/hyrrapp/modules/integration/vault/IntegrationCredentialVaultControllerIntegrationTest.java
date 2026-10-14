package com.hyrrapp.modules.integration.vault;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.IntegrationAuthType;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.repository.IntegrationInstanceRepository;
import com.hyrrapp.modules.integration.repository.IntegrationProviderRepository;
import com.hyrrapp.modules.integration.vault.dto.CredentialMetadataDto;
import com.hyrrapp.modules.integration.vault.dto.StoreCredentialRequest;
import com.hyrrapp.modules.integration.vault.model.CredentialType;
import com.hyrrapp.modules.integration.vault.repository.IntegrationCredentialRepository;
import com.hyrrapp.modules.integration.vault.service.IntegrationCredentialVaultService;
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

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IntegrationCredentialVaultControllerIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private IntegrationProviderRepository providerRepository;

    @Autowired
    private IntegrationInstanceRepository instanceRepository;

    @Autowired
    private IntegrationCredentialRepository credentialRepository;

    @Autowired
    private IntegrationCredentialVaultService vaultService;

    private User adminUser;
    private User recruiterUser;
    private Company company;
    private IntegrationInstance instance;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        String uuid = UUID.randomUUID().toString().substring(0, 8);
        adminUser = userRepository.save(User.builder()
                .email("vault-admin-" + uuid + "@hyrrapp.com")
                .password("Password123!")
                .firstName("Vault")
                .lastName("Admin")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        recruiterUser = userRepository.save(User.builder()
                .email("vault-recruiter-" + uuid + "@acme.com")
                .password("Password123!")
                .firstName("Jane")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .active(true)
                .build());

        company = companyRepository.save(Company.builder()
                .name("Acme Vault Corp " + uuid)
                .domain("vault" + uuid + ".com")
                .status("ACTIVE")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        IntegrationProvider provider = providerRepository.findByProviderId("slack")
                .orElseGet(() -> providerRepository.save(IntegrationProvider.builder()
                        .providerId("slack")
                        .name("Slack Notifications")
                        .category(IntegrationCategory.COMMUNICATIONS)
                        .authType(IntegrationAuthType.API_KEY)
                        .supportedScopes("COMPANY")
                        .status("ACTIVE")
                        .build()));

        instance = instanceRepository.save(IntegrationInstance.builder()
                .instanceKey("inst-test-vault-" + uuid)
                .providerId("slack")
                .name("Acme Vault Slack")
                .scope(IntegrationScope.COMPANY)
                .companyId(company.getId())
                .status(IntegrationLifecycleState.CONNECTED)
                .createdBy(adminUser.getEmail())
                .updatedBy(adminUser.getEmail())
                .build());
    }

    @Test
    @DisplayName("POST /api/v1/integrations/instances/{id}/credentials should securely store credentials and return only metadata")
    void testStoreCredentialsEndpoint() throws Exception {
        StoreCredentialRequest req = StoreCredentialRequest.builder()
                .credentialType(CredentialType.API_KEY)
                .credentials(Map.of("apiKey", "xoxb-real-secret-12345"))
                .build();

        mockMvc.perform(post("/api/v1/integrations/instances/{id}/credentials", instance.getId())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(
                                com.hyrrapp.modules.auth.security.UserPrincipal.create(adminUser)
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.instanceId").value(instance.getId()))
                .andExpect(jsonPath("$.data.credentialType").value("API_KEY"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.present").value(true))
                // Crucial security verification: raw secret or cipher MUST NOT appear in API response!
                .andExpect(jsonPath("$.data.apiKey").doesNotExist())
                .andExpect(jsonPath("$.data.encryptedPayload").doesNotExist())
                .andExpect(jsonPath("$.data.nonce").doesNotExist());

        // Verify DB contains ciphertext, not plaintext
        var stored = credentialRepository.findByInstanceId(instance.getId()).orElse(null);
        assertThat(stored).isNotNull();
        assertThat(stored.getEncryptedPayload()).isNotBlank();
        assertThat(stored.getEncryptedPayload()).doesNotContain("xoxb-real-secret-12345");
    }

    @Test
    @DisplayName("GET /api/v1/integrations/instances/{id}/credentials should return safe non-secret metadata")
    void testGetCredentialMetadataEndpoint() throws Exception {
        // Pre-store credential
        vaultService.storeCredential(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(adminUser),
                instance.getId(),
                StoreCredentialRequest.builder()
                        .credentialType(CredentialType.API_KEY)
                        .credentials(Map.of("apiKey", "secret-token-xyz"))
                        .build()
        );

        mockMvc.perform(get("/api/v1/integrations/instances/{id}/credentials", instance.getId())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(
                                com.hyrrapp.modules.auth.security.UserPrincipal.create(adminUser)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.present").value(true))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.keyVersion").value("v1"))
                .andExpect(jsonPath("$.data.apiKey").doesNotExist())
                .andExpect(jsonPath("$.data.encryptedPayload").doesNotExist());
    }

    @Test
    @DisplayName("Unauthenticated request to vault endpoints should be rejected with 401")
    void testUnauthenticatedAccessRejected() throws Exception {
        mockMvc.perform(get("/api/v1/integrations/instances/{id}/credentials", instance.getId()))
                .andExpect(status().isUnauthorized());
    }
}
