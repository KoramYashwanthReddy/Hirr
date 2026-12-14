package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOwnershipTransferRepository;
import com.hyrrapp.modules.company.service.*;
import com.hyrrapp.modules.company.service.impl.CompanyProfileServiceImpl;
import com.hyrrapp.modules.company.service.impl.CompanyTeamServiceImpl;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CompanyOwnerAndAdminProfileIntegrationTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyAccessPolicyService accessPolicyService;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private CompanyActivityLogService activityLogService;

    @Mock
    private EmailCommunicationService emailCommunicationService;

    @Mock
    private CompanyOwnershipTransferRepository ownershipTransferRepository;

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    private CompanyProfileService companyProfileService;
    private CompanyTeamService companyTeamService;
    private CompanyOwnershipTransferService ownershipTransferService;
    private CompanyManagementController companyManagementController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal adminPrincipal;
    private UserPrincipal otherCompanyAdminPrincipal;

    private User ownerUser;
    private User adminUser;

    private Company testCompany;

    private CompanyMember ownerMember;
    private CompanyMember adminMember;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        companyProfileService = new CompanyProfileServiceImpl(
                companyRepository,
                companyMemberRepository,
                userRepository,
                accessPolicyService,
                jobPostingRepository,
                jobApplicationRepository,
                interviewRepository
        );

        companyTeamService = new CompanyTeamServiceImpl(
                companyMemberRepository,
                null,
                companyRepository,
                userRepository,
                jobApplicationRepository,
                interviewRepository,
                jobPostingRepository,
                passwordEncoder,
                activityLogService,
                emailCommunicationService
        );

        ownershipTransferService = new CompanyOwnershipTransferService(
                ownershipTransferRepository,
                companyMemberRepository,
                companyRepository,
                emailCommunicationService,
                superAdminAuditLogService
        );

        companyManagementController = new CompanyManagementController(
                companyRepository,
                companyTeamService,
                companyMemberRepository,
                userRepository,
                null,
                null,
                null,
                accessPolicyService,
                ownershipTransferService,
                null,
                null,
                null,
                null,
                null,
                jobPostingRepository,
                jobApplicationRepository,
                interviewRepository,
                companyProfileService,
                null
        );

        ownerPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("owner@acme.com")
                .role(Role.COMPANY_OWNER)
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("admin@acme.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        otherCompanyAdminPrincipal = UserPrincipal.builder()
                .id(999L)
                .email("admin@other.com")
                .role(Role.COMPANY_ADMIN)
                .build();

        ownerUser = User.builder()
                .id(101L)
                .email("owner@acme.com")
                .name("Alice Owner")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .build();

        adminUser = User.builder()
                .id(102L)
                .email("admin@acme.com")
                .name("Bob Admin")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .build();

        testCompany = Company.builder()
                .id(100L)
                .name("Acme Corporation")
                .legalRegisteredName("Acme Corporation Private Limited")
                .domain("acme.com")
                .website("https://acme.com")
                .industry("Enterprise Software")
                .companySize("51-200")
                .email("contact@acme.com")
                .phone("+1-555-0199")
                .address("100 Tech Blvd, Suite 400")
                .city("San Francisco")
                .state("California")
                .country("United States")
                .postalCode("94105")
                .businessRegistrationNo("C12345678")
                .taxIdEin("94-1234567")
                .foundedYear(2021)
                .companyType("Private")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .deleted(false)
                .membersCount(12)
                .createdAt(LocalDateTime.now().minusYears(2))
                .updatedAt(LocalDateTime.now().minusDays(3))
                .build();

        ownerMember = CompanyMember.builder()
                .id(1L)
                .user(ownerUser)
                .company(testCompany)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Chief Executive Officer")
                .department("Executive")
                .phone("+1-555-0101")
                .about("Founder & CEO")
                .skills("Executive Leadership, Strategy")
                .joinedAt(LocalDateTime.now().minusYears(2))
                .build();

        adminMember = CompanyMember.builder()
                .id(2L)
                .user(adminUser)
                .company(testCompany)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Head of Operations")
                .department("Operations")
                .phone("+1-555-0102")
                .about("Operations Lead")
                .skills("Operations, HR Management")
                .joinedAt(LocalDateTime.now().minusYears(1))
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(companyManagementController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(AuthenticationPrincipal.class);
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        String mockUser = webRequest.getHeader("X-Mock-User");
                        if ("ADMIN".equalsIgnoreCase(mockUser)) return adminPrincipal;
                        if ("OTHER_ADMIN".equalsIgnoreCase(mockUser)) return otherCompanyAdminPrincipal;
                        return ownerPrincipal;
                    }
                })
                .build();
    }

    // =========================================================================
    // SECTION 1: CANONICAL COMPANY PROFILE RETRIEVAL & ROLE CAPABILITIES
    // =========================================================================

    @Test
    @DisplayName("Company Owner can retrieve company profile via canonical profile endpoint")
    void testOwnerCanRetrieveCanonicalProfile() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(12L);

        mockMvc.perform(get("/api/company/100/profile")
                        .header("X-Mock-User", "OWNER")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(100))
                .andExpect(jsonPath("$.data.name").value("Acme Corporation"))
                .andExpect(jsonPath("$.data.legalRegisteredName").value("Acme Corporation Private Limited"))
                .andExpect(jsonPath("$.data.industry").value("Enterprise Software"))
                .andExpect(jsonPath("$.data.companySize").value("51-200"))
                .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));
    }

    @Test
    @DisplayName("Company Admin can retrieve company profile via canonical profile endpoint")
    void testAdminCanRetrieveCanonicalProfile() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(12L);

        mockMvc.perform(get("/api/company/100/profile")
                        .header("X-Mock-User", "ADMIN")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(100))
                .andExpect(jsonPath("$.data.name").value("Acme Corporation"))
                .andExpect(jsonPath("$.data.city").value("San Francisco"))
                .andExpect(jsonPath("$.data.verificationStatus").value("APPROVED"));
    }

    // =========================================================================
    // SECTION 2: CANONICAL COMPANY PROFILE UPDATES & PERSISTENCE
    // =========================================================================

    @Test
    @DisplayName("Company Owner can update all canonical company profile fields and all persist")
    void testOwnerCanUpdateAllCanonicalProfileFields() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(12L);

        UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder()
                .name("Acme Global Inc.")
                .legalRegisteredName("Acme Global Technologies Inc.")
                .tagline("Empowering Enterprise Recruitment with AI")
                .description("Next-generation recruitment and hiring automation platform.")
                .industry("Artificial Intelligence & SaaS")
                .companySize("201-500")
                .foundedYear(2022)
                .companyType("Public")
                .website("https://acmeglobal.io")
                .email("hr@acmeglobal.io")
                .phone("+1-555-9876")
                .address("500 Howard Street, Floor 12")
                .city("San Francisco")
                .state("California")
                .country("United States")
                .postalCode("94105")
                .businessRegistrationNo("DEL-987654321")
                .taxIdEin("94-9876543")
                .linkedinUrl("https://linkedin.com/company/acmeglobal")
                .twitterUrl("https://x.com/acmeglobal")
                .instagramUrl("https://instagram.com/acmeglobal")
                .youtubeUrl("https://youtube.com/@acmeglobal")
                .githubUrl("https://github.com/acmeglobal")
                .facebookUrl("https://facebook.com/acmeglobal")
                .primaryBrandColor("#3B82F6")
                .secondaryBrandColor("#1E293B")
                .build();

        mockMvc.perform(put("/api/company/100/profile")
                        .header("X-Mock-User", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Acme Global Inc."))
                .andExpect(jsonPath("$.data.legalRegisteredName").value("Acme Global Technologies Inc."))
                .andExpect(jsonPath("$.data.tagline").value("Empowering Enterprise Recruitment with AI"))
                .andExpect(jsonPath("$.data.description").value("Next-generation recruitment and hiring automation platform."))
                .andExpect(jsonPath("$.data.industry").value("Artificial Intelligence & SaaS"))
                .andExpect(jsonPath("$.data.companySize").value("201-500"))
                .andExpect(jsonPath("$.data.foundedYear").value(2022))
                .andExpect(jsonPath("$.data.companyType").value("Public"))
                .andExpect(jsonPath("$.data.website").value("https://acmeglobal.io"))
                .andExpect(jsonPath("$.data.email").value("hr@acmeglobal.io"))
                .andExpect(jsonPath("$.data.businessRegistrationNo").value("DEL-987654321"))
                .andExpect(jsonPath("$.data.taxIdEin").value("94-9876543"))
                .andExpect(jsonPath("$.data.linkedinUrl").value("https://linkedin.com/company/acmeglobal"))
                .andExpect(jsonPath("$.data.primaryBrandColor").value("#3B82F6"))
                .andExpect(jsonPath("$.data.secondaryBrandColor").value("#1E293B"));

        verify(companyRepository).save(argThat(c ->
                "Acme Global Inc.".equals(c.getName()) &&
                "Acme Global Technologies Inc.".equals(c.getLegalRegisteredName()) &&
                "Empowering Enterprise Recruitment with AI".equals(c.getTagline()) &&
                "DEL-987654321".equals(c.getBusinessRegistrationNo()) &&
                "94-9876543".equals(c.getTaxIdEin()) &&
                "#3B82F6".equals(c.getPrimaryBrandColor())
        ));
    }

    @Test
    @DisplayName("Company Admin can update canonical company profile with real persisted fields")
    void testAdminCanUpdateCanonicalProfile() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(12L);

        UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder()
                .name("Acme Corp Updated")
                .industry("Cloud Computing")
                .website("https://cloud.acme.com")
                .description("Updated enterprise cloud solutions.")
                .phone("+1-555-8888")
                .build();

        mockMvc.perform(put("/api/company/100/profile")
                        .header("X-Mock-User", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Acme Corp Updated"))
                .andExpect(jsonPath("$.data.industry").value("Cloud Computing"))
                .andExpect(jsonPath("$.data.website").value("https://cloud.acme.com"))
                .andExpect(jsonPath("$.data.description").value("Updated enterprise cloud solutions."))
                .andExpect(jsonPath("$.data.phone").value("+1-555-8888"));

        verify(companyRepository).save(argThat(c ->
                "Acme Corp Updated".equals(c.getName()) &&
                "Cloud Computing".equals(c.getIndustry()) &&
                "Updated enterprise cloud solutions.".equals(c.getDescription())
        ));
    }

    @Test
    @DisplayName("Partial updates preserve omitted fields without wiping existing data")
    void testPartialUpdatePreservesOmittedFields() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(12L);

        // Submit ONLY description update
        UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder()
                .description("New updated mission statement only.")
                .build();

        mockMvc.perform(put("/api/company/100/profile")
                        .header("X-Mock-User", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("New updated mission statement only."))
                // Original fields must NOT be nullified
                .andExpect(jsonPath("$.data.name").value("Acme Corporation"))
                .andExpect(jsonPath("$.data.legalRegisteredName").value("Acme Corporation Private Limited"))
                .andExpect(jsonPath("$.data.businessRegistrationNo").value("C12345678"))
                .andExpect(jsonPath("$.data.postalCode").value("94105"));
    }

    // =========================================================================
    // SECTION 3: IDOR & CROSS-COMPANY ACCESS CONTROLS
    // =========================================================================

    @Test
    @DisplayName("Cross-company access / IDOR attempt is denied (HTTP 403 AccessDenied)")
    void testIdorCrossCompanyAccessIsForbidden() throws Exception {
        doThrow(new AccessDeniedException("Access denied: You do not have permission to manage this company"))
                .when(accessPolicyService).enforceCompanyMembership(100L,
                        CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        UpdateCompanyProfileRequest maliciousReq = UpdateCompanyProfileRequest.builder()
                .name("Hacked Name")
                .build();

        mockMvc.perform(put("/api/company/100/profile")
                        .header("X-Mock-User", "OTHER_ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(maliciousReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        verify(companyRepository, never()).save(any());
    }

    @Test
    @DisplayName("Inactive or suspended membership prevents profile modifications")
    void testInactiveMembershipCannotModifyProfile() throws Exception {
        doThrow(new AccessDeniedException("Access denied: Inactive membership cannot modify company profile"))
                .when(accessPolicyService).enforceCompanyMembership(100L,
                        CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        UpdateCompanyProfileRequest updateReq = UpdateCompanyProfileRequest.builder()
                .name("Should Fail")
                .build();

        mockMvc.perform(put("/api/company/100/profile")
                        .header("X-Mock-User", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        verify(companyRepository, never()).save(any());
    }

    // =========================================================================
    // SECTION 4: COMPANY OWNER PROFILE (OWNER-PROFILE ENDPOINTS)
    // =========================================================================

    @Test
    @DisplayName("Company Owner can retrieve owner profile via /api/company/owner-profile")
    void testCompanyOwnerCanRetrieveOwnerProfile() throws Exception {
        when(userRepository.findById(101L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(ownerMember));

        mockMvc.perform(get("/api/company/owner-profile")
                        .header("X-Mock-User", "OWNER")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Alice Owner"))
                .andExpect(jsonPath("$.data.email").value("owner@acme.com"))
                .andExpect(jsonPath("$.data.title").value("Chief Executive Officer"))
                .andExpect(jsonPath("$.data.department").value("Executive"))
                .andExpect(jsonPath("$.data.role").value("COMPANY_OWNER"))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corporation"));
    }

    @Test
    @DisplayName("Company Owner can update owner profile with all fields including title, bio, and skills")
    void testCompanyOwnerCanUpdateOwnerProfile() throws Exception {
        when(userRepository.findById(101L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByUserId(101L)).thenReturn(List.of(ownerMember));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(companyMemberRepository.save(any(CompanyMember.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateCompanyOwnerProfileRequest req = UpdateCompanyOwnerProfileRequest.builder()
                .name("Alice Owner, Ph.D.")
                .phone("+1-555-7777")
                .title("Chief Executive Officer & Founder")
                .department("Executive Leadership")
                .location("San Francisco, CA")
                .linkedinUrl("https://linkedin.com/in/aliceowner")
                .experience("15+ years enterprise leadership")
                .bio("Seasoned entrepreneur building future of hiring.")
                .skills(List.of("Venture Capital", "Product Strategy", "AI Systems"))
                .build();

        mockMvc.perform(put("/api/company/owner-profile")
                        .header("X-Mock-User", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Alice Owner, Ph.D."))
                .andExpect(jsonPath("$.data.title").value("Chief Executive Officer & Founder"))
                .andExpect(jsonPath("$.data.department").value("Executive Leadership"))
                .andExpect(jsonPath("$.data.location").value("San Francisco, CA"))
                .andExpect(jsonPath("$.data.experience").value("15+ years enterprise leadership"))
                .andExpect(jsonPath("$.data.bio").value("Seasoned entrepreneur building future of hiring."))
                .andExpect(jsonPath("$.data.skills[0]").value("Venture Capital"));

        verify(companyMemberRepository).save(argThat(m ->
                "Chief Executive Officer & Founder".equals(m.getTitle()) &&
                "Seasoned entrepreneur building future of hiring.".equals(m.getAbout()) &&
                m.getSkills().contains("Venture Capital")
        ));
    }

    @Test
    @DisplayName("Company Admin is denied access to /api/company/owner-profile (AccessDeniedException 403)")
    void testCompanyAdminDeniedAccessToOwnerProfile() throws Exception {
        when(userRepository.findById(102L)).thenReturn(Optional.of(adminUser));
        // Admin user has only COMPANY_ADMIN membership, not COMPANY_OWNER
        when(companyMemberRepository.findByUserId(102L)).thenReturn(List.of(adminMember));

        mockMvc.perform(get("/api/company/owner-profile")
                        .header("X-Mock-User", "ADMIN")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
    }

    // =========================================================================
    // SECTION 5: OWNERSHIP GOVERNANCE & SENSITIVE OPERATION BOUNDARIES
    // =========================================================================

    @Test
    @DisplayName("Company Owner can initiate ownership transfer to an eligible team member")
    void testCompanyOwnerCanInitiateOwnershipTransfer() throws Exception {
        when(userRepository.findById(101L)).thenReturn(Optional.of(ownerUser));
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 101L)).thenReturn(Optional.of(ownerMember));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 102L)).thenReturn(Optional.of(adminMember));
        when(ownershipTransferRepository.findByCompanyIdAndStatus(100L, OwnershipTransferStatus.PENDING)).thenReturn(List.of());

        CompanyOwnershipTransfer savedTransfer = CompanyOwnershipTransfer.builder()
                .id(501L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(adminUser)
                .token("transfer-token-abc")
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .createdAt(LocalDateTime.now())
                .build();

        when(ownershipTransferRepository.save(any(CompanyOwnershipTransfer.class))).thenReturn(savedTransfer);

        OwnershipTransferRequest req = new OwnershipTransferRequest();
        req.setProposedOwnerUserId(102L);

        mockMvc.perform(post("/api/company/100/ownership-transfer")
                        .header("X-Mock-User", "OWNER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyName").value("Acme Corporation"))
                .andExpect(jsonPath("$.data.currentOwnerEmail").value("owner@acme.com"))
                .andExpect(jsonPath("$.data.proposedOwnerEmail").value("admin@acme.com"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    @DisplayName("Company Admin cannot initiate ownership transfer (UnauthorizedException 401/403)")
    void testCompanyAdminCannotInitiateOwnershipTransfer() throws Exception {
        when(userRepository.findById(102L)).thenReturn(Optional.of(adminUser));
        when(companyRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(testCompany));
        // Admin user is NOT COMPANY_OWNER
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 102L)).thenReturn(Optional.of(adminMember));

        OwnershipTransferRequest req = new OwnershipTransferRequest();
        req.setProposedOwnerUserId(101L);

        mockMvc.perform(post("/api/company/100/ownership-transfer")
                        .header("X-Mock-User", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Company Admin cannot cancel ownership transfer")
    void testCompanyAdminCannotCancelOwnershipTransfer() throws Exception {
        when(userRepository.findById(102L)).thenReturn(Optional.of(adminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 102L)).thenReturn(Optional.of(adminMember));

        mockMvc.perform(post("/api/company/100/ownership-transfer/cancel")
                        .header("X-Mock-User", "ADMIN")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Both Company Owner and Company Admin can view active ownership transfer details")
    void testOwnerAndAdminCanViewActiveOwnershipTransfer() throws Exception {
        CompanyOwnershipTransfer activeTransfer = CompanyOwnershipTransfer.builder()
                .id(501L)
                .company(testCompany)
                .currentOwner(ownerUser)
                .proposedOwner(adminUser)
                .token("transfer-token-abc")
                .status(OwnershipTransferStatus.PENDING)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .createdAt(LocalDateTime.now())
                .build();

        // 1. Verify Company Owner can view
        when(userRepository.findById(101L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 101L)).thenReturn(Optional.of(ownerMember));
        when(ownershipTransferRepository.findFirstByCompanyIdAndStatusOrderByCreatedAtDesc(100L, OwnershipTransferStatus.PENDING))
                .thenReturn(Optional.of(activeTransfer));

        mockMvc.perform(get("/api/company/100/ownership-transfer/active")
                        .header("X-Mock-User", "OWNER")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.proposedOwnerName").value("Bob Admin"));

        // 2. Verify Company Admin can view
        when(userRepository.findById(102L)).thenReturn(Optional.of(adminUser));
        when(companyMemberRepository.findByCompanyIdAndUserId(100L, 102L)).thenReturn(Optional.of(adminMember));

        mockMvc.perform(get("/api/company/100/ownership-transfer/active")
                        .header("X-Mock-User", "ADMIN")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.proposedOwnerName").value("Bob Admin"));
    }

    // =========================================================================
    // SECTION 6: COMPANY VERIFICATION STATE REFLECTS PERSISTED DATA
    // =========================================================================

    @Test
    @DisplayName("Company verification status accurately reflects persisted entity state across DTO responses")
    void testVerificationStatusReflectsPersistedState() throws Exception {
        // Test with PENDING verification status
        testCompany.setVerificationStatus("PENDING");

        doNothing().when(accessPolicyService).enforceCompanyMembership(100L);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(5L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(12L);

        mockMvc.perform(get("/api/company/100/profile")
                        .header("X-Mock-User", "OWNER")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("PENDING"));

        // Test with REJECTED verification status
        testCompany.setVerificationStatus("REJECTED");
        mockMvc.perform(get("/api/company/100/profile")
                        .header("X-Mock-User", "OWNER")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.verificationStatus").value("REJECTED"));
    }
}
