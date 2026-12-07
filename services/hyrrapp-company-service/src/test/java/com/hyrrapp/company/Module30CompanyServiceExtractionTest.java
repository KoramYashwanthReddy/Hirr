package com.hyrrapp.company;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.company.dto.CompanyDtos.*;
import com.hyrrapp.company.dto.WorkspaceDtos.*;
import com.hyrrapp.company.entity.*;
import com.hyrrapp.company.repository.*;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = CompanyServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 30 — Company & Workspace Service Extraction & Certification")
class Module30CompanyServiceExtractionTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository memberRepository;

    @Autowired
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private WorkspaceMemberRepository workspaceMemberRepository;

    @Autowired
    private CompanyInvitationRepository invitationRepository;

    @Autowired
    private CompanyAuditEventRepository auditEventRepository;

    private MockMvc mockMvc;
    private SecretKey signingKey;

    private static final String TEST_SECRET = "HIRRAPP_IDENTITY_SUPER_SECRET_SIGNING_KEY_MINIMUM_256_BITS_LONG_VALUE";

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        byte[] keyBytes = TEST_SECRET.getBytes(StandardCharsets.UTF_8);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        auditEventRepository.deleteAll();
        workspaceMemberRepository.deleteAll();
        workspaceRepository.deleteAll();
        invitationRepository.deleteAll();
        memberRepository.deleteAll();
        companyRepository.deleteAll();
    }

    private String generateToken(Long userId, String email, String role) {
        return Jwts.builder()
                .subject(email)
                .issuer("hyrrapp")
                .audience().add("hyrrapp-api").and()
                .id(UUID.randomUUID().toString())
                .claim("typ", "USER")
                .claim("userId", userId)
                .claim("role", role)
                .claim("credentialVersion", 0)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 10 * 60 * 1000))
                .signWith(signingKey)
                .compact();
    }

    @Test
    @DisplayName("AC-28: Protected Database Rule - Confirm PostgreSQL port 5432 is strictly protected and not contacted")
    void testProtectedDatabaseRule_Port5432NotContacted() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            String url = connection.getMetaData().getURL();
            assertThat(url).contains("jdbc:h2:mem:company_db");
            assertThat(url).doesNotContain(":5432");
            assertThat(url).doesNotContain("postgresql");
        }
    }

    @Test
    @DisplayName("AC-08 & AC-09: Company Creation & Default Workspace Provisioning - Creator assigned COMPANY_OWNER and default workspace provisioned")
    void testCompanyCreationAndDefaultWorkspaceProvisioning() throws Exception {
        Long creatorUserId = 1001L;
        String token = generateToken(creatorUserId, "founder@acme.com", "USER");

        CreateCompanyRequest request = CreateCompanyRequest.builder()
                .name("Acme Corporation")
                .domain("acme.com")
                .industry("Technology")
                .companySize("50-200")
                .website("https://acme.com")
                .build();

        mockMvc.perform(post("/api/company")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Acme Corporation"))
                .andExpect(jsonPath("$.data.domain").value("acme.com"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Verify company persistence
        Company savedCompany = companyRepository.findByDomainIgnoreCaseAndDeletedFalse("acme.com").orElse(null);
        assertThat(savedCompany).isNotNull();

        // Verify creator assigned as COMPANY_OWNER
        CompanyMember owner = memberRepository.findByCompanyIdAndUserId(savedCompany.getId(), creatorUserId).orElse(null);
        assertThat(owner).isNotNull();
        assertThat(owner.getRole()).isEqualTo(CompanyRole.COMPANY_OWNER);
        assertThat(owner.getStatus()).isEqualTo("ACTIVE");

        // Verify default workspace auto-created
        Workspace defaultWorkspace = workspaceRepository.findByCompanyIdAndIsDefaultTrue(savedCompany.getId()).orElse(null);
        assertThat(defaultWorkspace).isNotNull();
        assertThat(defaultWorkspace.getName()).isEqualTo("Default Workspace");
        assertThat(defaultWorkspace.getSlug()).isEqualTo("default");

        // Verify creator assigned as WORKSPACE_ADMIN
        WorkspaceMember wsMember = workspaceMemberRepository.findByWorkspaceIdAndUserId(defaultWorkspace.getId(), creatorUserId).orElse(null);
        assertThat(wsMember).isNotNull();
        assertThat(wsMember.getRole()).isEqualTo(WorkspaceRole.WORKSPACE_ADMIN);
    }

    @Test
    @DisplayName("AC-08: Duplicate Domain Rejected - Duplicate company registration returns HTTP 409 Conflict")
    void testDuplicateCompanyDomainRejected() throws Exception {
        Long user1 = 1001L;
        String token = generateToken(user1, "founder@acme.com", "USER");

        CreateCompanyRequest request = CreateCompanyRequest.builder()
                .name("Acme Corp")
                .domain("acme.com")
                .build();

        mockMvc.perform(post("/api/company")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        // Attempt second registration with same domain
        mockMvc.perform(post("/api/company")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));
    }

    @Test
    @DisplayName("AC-11 & AC-12: Multi-Tenant Boundary Enforcement - User from Company A cannot view or modify Company B")
    void testMultiTenantBoundaryEnforcement() throws Exception {
        // Create Company A with Owner 1001
        Company companyA = companyRepository.save(Company.builder().name("Company A").domain("comp-a.com").status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(companyA.getId()).userId(1001L).role(CompanyRole.COMPANY_OWNER).status("ACTIVE").build());

        // Create Company B with Owner 2001
        Company companyB = companyRepository.save(Company.builder().name("Company B").domain("comp-b.com").status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(companyB.getId()).userId(2001L).role(CompanyRole.COMPANY_OWNER).status("ACTIVE").build());

        // User 1001 attempts to read Company B
        String user1001Token = generateToken(1001L, "user1@comp-a.com", "USER");

        mockMvc.perform(get("/api/company/" + companyB.getId())
                        .header("Authorization", "Bearer " + user1001Token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // User 1001 attempts to update Company B profile
        UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder().name("Hacked Name").build();
        mockMvc.perform(put("/api/company/" + companyB.getId())
                        .header("Authorization", "Bearer " + user1001Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("AC-11 & AC-13: RBAC Authorization - RECRUITER attempting privileged operation is rejected with HTTP 403")
    void testRbacPermissionRejection() throws Exception {
        Company company = companyRepository.save(Company.builder().name("Stark Tech").domain("stark.com").status("ACTIVE").build());

        // User 1001 is Owner, User 1002 is Recruiter
        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1001L).role(CompanyRole.COMPANY_OWNER).status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1002L).role(CompanyRole.RECRUITER).status("ACTIVE").build());

        String recruiterToken = generateToken(1002L, "recruiter@stark.com", "USER");

        // Recruiter attempts to update company profile
        UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder().name("New Stark Tech").build();
        mockMvc.perform(put("/api/company/" + company.getId())
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Recruiter attempts ownership transfer
        OwnershipTransferRequest transferReq = OwnershipTransferRequest.builder().newOwnerUserId(1002L).build();
        mockMvc.perform(post("/api/company/" + company.getId() + "/ownership-transfer")
                        .header("Authorization", "Bearer " + recruiterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transferReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("AC-13: Ownership Transfer - Owner successfully transfers ownership to active member")
    void testOwnershipTransferLifecycle() throws Exception {
        Company company = companyRepository.save(Company.builder().name("Wayne Enterprises").domain("wayne.com").status("ACTIVE").build());

        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1001L).role(CompanyRole.COMPANY_OWNER).status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1002L).role(CompanyRole.COMPANY_ADMIN).status("ACTIVE").build());

        String ownerToken = generateToken(1001L, "bruce@wayne.com", "USER");
        OwnershipTransferRequest transferReq = OwnershipTransferRequest.builder().newOwnerUserId(1002L).build();

        mockMvc.perform(post("/api/company/" + company.getId() + "/ownership-transfer")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(transferReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // Verify roles updated
        CompanyMember formerOwner = memberRepository.findByCompanyIdAndUserId(company.getId(), 1001L).get();
        CompanyMember newOwner = memberRepository.findByCompanyIdAndUserId(company.getId(), 1002L).get();

        assertThat(formerOwner.getRole()).isEqualTo(CompanyRole.COMPANY_ADMIN);
        assertThat(newOwner.getRole()).isEqualTo(CompanyRole.COMPANY_OWNER);
    }

    @Test
    @DisplayName("AC-14: Invitations Lifecycle - Invite creation, token hashing, and member acceptance")
    void testInvitationsLifecycle() throws Exception {
        Company company = companyRepository.save(Company.builder().name("Cyberdyne").domain("cyberdyne.com").status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1001L).role(CompanyRole.COMPANY_OWNER).status("ACTIVE").build());

        String ownerToken = generateToken(1001L, "owner@cyberdyne.com", "USER");

        InviteMemberRequest inviteReq = InviteMemberRequest.builder()
                .email("miles@cyberdyne.com")
                .role(CompanyRole.HIRING_MANAGER)
                .department("R&D")
                .jobTitle("Director")
                .build();

        // 1. Create invitation
        var mvcResult = mockMvc.perform(post("/api/company/" + company.getId() + "/invitations")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(inviteReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value("miles@cyberdyne.com"))
                .andReturn();

        String rawToken = objectMapper.readTree(mvcResult.getResponse().getContentAsString())
                .path("data").path("invitationToken").asText();
        assertThat(rawToken).isNotBlank();

        // 2. Accept invitation as User 1005
        String inviteeToken = generateToken(1005L, "miles@cyberdyne.com", "USER");
        mockMvc.perform(post("/api/company/invitations/" + rawToken + "/accept")
                        .header("Authorization", "Bearer " + inviteeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(1005L))
                .andExpect(jsonPath("$.data.role").value("HIRING_MANAGER"));

        // Verify member activated in DB
        CompanyMember member = memberRepository.findByCompanyIdAndUserId(company.getId(), 1005L).orElse(null);
        assertThat(member).isNotNull();
        assertThat(member.getRole()).isEqualTo(CompanyRole.HIRING_MANAGER);
        assertThat(member.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("AC-10: Workspace Lifecycle - Creation, update, and member assignment")
    void testWorkspaceLifecycleAndMembership() throws Exception {
        Company company = companyRepository.save(Company.builder().name("Oscorp").domain("oscorp.com").status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1001L).role(CompanyRole.COMPANY_OWNER).status("ACTIVE").build());
        memberRepository.save(CompanyMember.builder().companyId(company.getId()).userId(1002L).role(CompanyRole.RECRUITER).status("ACTIVE").build());

        String ownerToken = generateToken(1001L, "norman@oscorp.com", "USER");

        // 1. Create workspace
        CreateWorkspaceRequest wsReq = CreateWorkspaceRequest.builder()
                .name("Bio-Engineering")
                .slug("bio-engineering")
                .description("Genetics research recruiting workspace")
                .maxMembers(20)
                .build();

        var wsResult = mockMvc.perform(post("/api/v1/workspaces/company/" + company.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(wsReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("Bio-Engineering"))
                .andReturn();

        long workspaceId = objectMapper.readTree(wsResult.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 2. Assign Recruiter 1002 to workspace
        AddWorkspaceMemberRequest addMemberReq = AddWorkspaceMemberRequest.builder()
                .userId(1002L)
                .role(WorkspaceRole.RECRUITER)
                .build();

        mockMvc.perform(post("/api/v1/workspaces/" + workspaceId + "/members")
                        .header("Authorization", "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(addMemberReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.userId").value(1002L))
                .andExpect(jsonPath("$.data.role").value("RECRUITER"));

        // 3. List workspace members
        mockMvc.perform(get("/api/v1/workspaces/" + workspaceId + "/members")
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2)); // Owner + Recruiter
    }

    @Test
    @DisplayName("AC-16 & AC-17: Internal S2S Authentication - HMAC validation and caller allowlist for internal calls")
    void testInternalServiceAuthenticationAndAllowlist() throws Exception {
        Company company = companyRepository.save(Company.builder().name("Initech").domain("initech.com").status("ACTIVE").build());

        // 1. Valid S2S call with approved caller 'jobs' and correct key
        mockMvc.perform(get("/internal/v1/company/" + company.getId() + "/validate")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "jobs")
                        .header("X-Tenant-ID", "SYSTEM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true))
                .andExpect(jsonPath("$.data.name").value("Initech"));

        // 2. Missing key rejected with HTTP 401
        mockMvc.perform(get("/internal/v1/company/" + company.getId() + "/validate")
                        .header("X-Caller-Service", "jobs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED_INTERNAL_CALL"));

        // 3. Unapproved caller rejected with HTTP 403
        mockMvc.perform(get("/internal/v1/company/" + company.getId() + "/validate")
                        .header("X-Internal-Service-Key", "internal-service-secret-key-min-32-chars-long")
                        .header("X-Caller-Service", "evil-untrusted-agent"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN_CALLER"));
    }

    @Test
    @DisplayName("AC-04 & AC-07: Persistence Coupling Elimination - Verify zero cross-service JPA references to other domains")
    void testZeroCrossServicePersistenceCoupling() {
        List<Class<?>> companyEntities = List.of(
                Company.class,
                CompanyMember.class,
                CompanyInvitation.class,
                Workspace.class,
                WorkspaceMember.class,
                CompanyAuditEvent.class
        );

        for (Class<?> clazz : companyEntities) {
            for (Field field : clazz.getDeclaredFields()) {
                String typeName = field.getType().getName();
                assertThat(typeName)
                        .as("Entity " + clazz.getSimpleName() + " field " + field.getName() + " must not couple to external domains")
                        .doesNotContain("com.hyrrapp.modules.auth")
                        .doesNotContain("com.hyrrapp.identity")
                        .doesNotContain("com.hyrrapp.modules.jobs")
                        .doesNotContain("com.hyrrapp.modules.application")
                        .doesNotContain("com.hyrrapp.modules.billing")
                        .doesNotContain("com.hyrrapp.modules.interview");
            }
        }
    }
}
