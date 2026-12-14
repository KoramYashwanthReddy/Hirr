package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateCompanyProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.CompanyProfileService;
import com.hyrrapp.modules.company.service.impl.CompanyProfileServiceImpl;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
class CanonicalCompanyProfileManagementTest {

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
    private ProfileIdentityService profileIdentityService;

    private CompanyProfileService companyProfileService;
    private CompanyManagementController companyManagementController;
    private CompanyViewController companyViewController;

    private MockMvc managementMockMvc;
    private MockMvc publicMockMvc;
    private ObjectMapper objectMapper;

    private UserPrincipal ownerPrincipal;
    private UserPrincipal recruiterPrincipal;
    private User ownerUser;
    private User recruiterUser;
    private Company testCompany;
    private CompanyMember ownerMember;
    private CompanyMember recruiterMember;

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

        companyManagementController = new CompanyManagementController(
                companyRepository,
                null,
                companyMemberRepository,
                userRepository,
                null,
                null,
                null,
                accessPolicyService,
                null,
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

        companyViewController = new CompanyViewController(
                companyRepository,
                jobPostingRepository,
                profileIdentityService
        );

        ownerPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("owner@acme.com")
                .role(Role.COMPANY_OWNER)
                .build();

        recruiterPrincipal = UserPrincipal.builder()
                .id(20L)
                .email("recruiter@acme.com")
                .role(Role.RECRUITER)
                .build();

        ownerUser = User.builder()
                .id(10L)
                .email("owner@acme.com")
                .name("Alice Owner")
                .role(Role.COMPANY_OWNER)
                .enabled(true)
                .build();

        recruiterUser = User.builder()
                .id(20L)
                .email("recruiter@acme.com")
                .name("Bob Recruiter")
                .role(Role.RECRUITER)
                .enabled(true)
                .build();

        testCompany = Company.builder()
                .id(100L)
                .name("Acme Innovations")
                .legalRegisteredName("Acme Innovations Private Limited")
                .domain("acme.com")
                .website("https://acme.com")
                .industry("Enterprise Software")
                .companySize("51 - 200 employees")
                .email("contact@acme.com")
                .phone("+91 98765 00000")
                .address("100 Feet Road, Indiranagar")
                .city("Bangalore")
                .state("Karnataka")
                .country("India")
                .postalCode("560038")
                .businessRegistrationNo("U72200KA2024PTC184920")
                .taxIdEin("29AAACH1234F1Z5")
                .foundedYear(2024)
                .companyType("Private Limited")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .deleted(false)
                .membersCount(5)
                .createdAt(LocalDateTime.now().minusMonths(6))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        ownerMember = CompanyMember.builder()
                .id(1L)
                .user(ownerUser)
                .company(testCompany)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        recruiterMember = CompanyMember.builder()
                .id(2L)
                .user(recruiterUser)
                .company(testCompany)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build();

        managementMockMvc = MockMvcBuilders.standaloneSetup(companyManagementController)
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
                        String role = webRequest.getHeader("X-Mock-Role");
                        if ("RECRUITER".equalsIgnoreCase(role)) return recruiterPrincipal;
                        return ownerPrincipal;
                    }
                })
                .build();

        publicMockMvc = MockMvcBuilders.standaloneSetup(companyViewController)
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
                        return null;
                    }
                })
                .build();
    }

    @Test
    @DisplayName("GET /api/company/my-company returns canonical profile for authenticated company owner")
    void testGetMyCompanyProfile_Success() throws Exception {
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByUserId(10L)).thenReturn(List.of(ownerMember));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(8L);
        when(companyMemberRepository.countByCompanyIdAndStatus(100L, com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)).thenReturn(5L);

        managementMockMvc.perform(get("/api/company/my-company")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(100))
                .andExpect(jsonPath("$.data.name").value("Acme Innovations"))
                .andExpect(jsonPath("$.data.legalRegisteredName").value("Acme Innovations Private Limited"))
                .andExpect(jsonPath("$.data.postalCode").value("560038"))
                .andExpect(jsonPath("$.data.businessRegistrationNo").value("U72200KA2024PTC184920"))
                .andExpect(jsonPath("$.data.taxIdEin").value("29AAACH1234F1Z5"))
                .andExpect(jsonPath("$.data.activeJobsCount").value(8))
                .andExpect(jsonPath("$.data.teamMembersCount").value(5));
    }

    @Test
    @DisplayName("GET /api/company/my-company throws 404 when user has no active company membership")
    void testGetMyCompanyProfile_NoMembership_ThrowsNotFound() throws Exception {
        when(userRepository.findById(10L)).thenReturn(Optional.of(ownerUser));
        when(companyMemberRepository.findByUserId(10L)).thenReturn(List.of());

        managementMockMvc.perform(get("/api/company/my-company")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/profile returns profile for authorized member")
    void testGetCompanyProfileById_Authorized() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(8L);

        managementMockMvc.perform(get("/api/company/100/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(100))
                .andExpect(jsonPath("$.data.domain").value("acme.com"))
                .andExpect(jsonPath("$.data.city").value("Bangalore"))
                .andExpect(jsonPath("$.data.state").value("Karnataka"))
                .andExpect(jsonPath("$.data.country").value("India"))
                .andExpect(jsonPath("$.data.postalCode").value("560038"));
    }

    @Test
    @DisplayName("GET /api/company/{companyId}/profile rejects cross-tenant IDOR access")
    void testGetCompanyProfileById_IDOR_Rejection() throws Exception {
        doThrow(new UnauthorizedException("Access denied: no active membership for this company"))
                .when(accessPolicyService).enforceCompanyMembership(200L);

        managementMockMvc.perform(get("/api/company/200/profile")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/profile updates canonical fields and persists to DB")
    void testUpdateCompanyProfile_AuthorizedOwner_PersistsFields() throws Exception {
        doNothing().when(accessPolicyService).enforceCompanyMembership(100L,
                CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);
        when(companyRepository.findById(100L)).thenReturn(Optional.of(testCompany));
        when(companyRepository.save(any(Company.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateCompanyProfileRequest req = UpdateCompanyProfileRequest.builder()
                .name("Acme Global Technologies")
                .legalRegisteredName("Acme Global Technologies Pvt Ltd")
                .tagline("Empowering Global Innovation")
                .description("Updated enterprise overview")
                .industry("Artificial Intelligence")
                .companySize("201 - 500 employees")
                .foundedYear(2023)
                .address("Outer Ring Road, Bellandur")
                .city("Bengaluru")
                .state("Karnataka")
                .country("India")
                .postalCode("560103")
                .businessRegistrationNo("U72200KA2023PTC999999")
                .taxIdEin("29AAACH9999F1Z9")
                .website("https://acmeglobal.com")
                .email("info@acmeglobal.com")
                .phone("+91 99999 88888")
                .linkedinUrl("https://linkedin.com/company/acmeglobal")
                .build();

        managementMockMvc.perform(put("/api/company/100/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Acme Global Technologies"))
                .andExpect(jsonPath("$.data.legalRegisteredName").value("Acme Global Technologies Pvt Ltd"))
                .andExpect(jsonPath("$.data.industry").value("Artificial Intelligence"))
                .andExpect(jsonPath("$.data.postalCode").value("560103"))
                .andExpect(jsonPath("$.data.businessRegistrationNo").value("U72200KA2023PTC999999"))
                .andExpect(jsonPath("$.data.taxIdEin").value("29AAACH9999F1Z9"));

        verify(companyRepository).save(argThat(c ->
                "Acme Global Technologies".equals(c.getName()) &&
                "560103".equals(c.getPostalCode()) &&
                "U72200KA2023PTC999999".equals(c.getBusinessRegistrationNo()) &&
                "29AAACH9999F1Z9".equals(c.getTaxIdEin())
        ));
    }

    @Test
    @DisplayName("PUT /api/company/{companyId}/profile rejects unauthorized member roles (e.g. Recruiter)")
    void testUpdateCompanyProfile_RecruiterRole_Forbidden() throws Exception {
        doThrow(new AccessDeniedException("Access denied: only Company Owners and Admins may edit company profile"))
                .when(accessPolicyService).enforceCompanyMembership(100L,
                        CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN);

        UpdateCompanyProfileRequest req = UpdateCompanyProfileRequest.builder()
                .name("Malicious Company Name")
                .build();

        managementMockMvc.perform(put("/api/company/100/profile")
                        .header("X-Mock-Role", "RECRUITER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));

        verify(companyRepository, never()).save(any());
    }

    @Test
    @DisplayName("Public CompanyViewController: GET /api/companies/public/{id} throws 404 for missing company with no fabricated defaults")
    void testPublicCompanyView_MissingCompany_ThrowsNotFound() throws Exception {
        when(companyRepository.findById(999L)).thenReturn(Optional.empty());

        publicMockMvc.perform(get("/api/companies/public/999")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Public CompanyViewController: GET /api/companies/public/search returns empty list without fabricated tech giants")
    void testPublicCompanyView_Search_ReturnsEmptyWhenNoMatch() throws Exception {
        when(companyRepository.findAll()).thenReturn(List.of(testCompany));

        publicMockMvc.perform(get("/api/companies/public/search?query=NonExistentEnterprise")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }
}
