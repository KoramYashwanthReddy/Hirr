package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.SwitchCompanyContextRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.impl.CompanyContextServiceImpl;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CompanyActiveContextManagementTest {

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserPreferenceRepository userPreferenceRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    private CompanyContextServiceImpl contextService;
    private CompanyManagementController controller;
    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    private User user;
    private UserPrincipal userPrincipal;
    private Company companyAlpha;
    private Company companyBeta;
    private Company companySuspended;
    private CompanyMember memberAlpha;
    private CompanyMember memberBeta;
    private CompanyMember memberSuspended;
    private UserPreference preference;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        contextService = new CompanyContextServiceImpl(
                companyMemberRepository,
                companyRepository,
                userPreferenceRepository,
                cacheInvalidationService
        );

        controller = new CompanyManagementController(
                companyRepository,
                null,
                companyMemberRepository,
                userRepository,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                contextService
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return parameter.hasParameterAnnotation(AuthenticationPrincipal.class)
                                && UserPrincipal.class.isAssignableFrom(parameter.getParameterType());
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter,
                                                  ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest,
                                                  WebDataBinderFactory binderFactory) {
                        return userPrincipal;
                    }
                })
                .build();

        user = User.builder()
                .id(1L)
                .name("Koram Yashwanth Reddy")
                .email("koram@hirrapp.com")
                .role(Role.USER)
                .active(true)
                .build();

        userPrincipal = UserPrincipal.create(user);

        companyAlpha = Company.builder()
                .id(100L)
                .name("Alpha Corp")
                .domain("alphacorp.com")
                .logoUrl("https://static.hirrapp.com/alpha-logo.png")
                .status("ACTIVE")
                .deleted(false)
                .build();

        companyBeta = Company.builder()
                .id(200L)
                .name("Beta Solutions")
                .domain("betasolutions.com")
                .logoUrl("https://static.hirrapp.com/beta-logo.png")
                .status("ACTIVE")
                .deleted(false)
                .build();

        companySuspended = Company.builder()
                .id(300L)
                .name("Suspended Tech")
                .domain("suspended.com")
                .status("SUSPENDED")
                .deleted(false)
                .build();

        memberAlpha = CompanyMember.builder()
                .id(10L)
                .user(user)
                .company(companyAlpha)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Chief Executive Officer")
                .department("Executive")
                .workEmail("yashwanth@alphacorp.com")
                .permissions("ALL")
                .joinedAt(LocalDateTime.now().minusMonths(6))
                .build();

        memberBeta = CompanyMember.builder()
                .id(20L)
                .user(user)
                .company(companyBeta)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .title("Senior Tech Recruiter")
                .department("Talent Acquisition")
                .workEmail("yashwanth@betasolutions.com")
                .permissions("RECRUITMENT")
                .joinedAt(LocalDateTime.now().minusMonths(2))
                .build();

        memberSuspended = CompanyMember.builder()
                .id(30L)
                .user(user)
                .company(companySuspended)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .joinedAt(LocalDateTime.now().minusMonths(1))
                .build();

        preference = UserPreference.builder()
                .id(1L)
                .user(user)
                .activeCompanyId(null)
                .build();
    }

    @Test
    @DisplayName("GET /api/company/active-context - Single eligible active company resolves successfully")
    void testGetActiveContext_SingleActiveMembership() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberAlpha));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));
        when(userPreferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));

        mockMvc.perform(get("/api/company/active-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hasEligibleMemberships").value(true))
                .andExpect(jsonPath("$.data.availableCompaniesCount").value(1))
                .andExpect(jsonPath("$.data.companyId").value(100))
                .andExpect(jsonPath("$.data.companyName").value("Alpha Corp"))
                .andExpect(jsonPath("$.data.companyLogoUrl").value("https://static.hirrapp.com/alpha-logo.png"))
                .andExpect(jsonPath("$.data.role").value("COMPANY_OWNER"))
                .andExpect(jsonPath("$.data.membershipStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.data.title").value("Chief Executive Officer"))
                .andExpect(jsonPath("$.data.department").value("Executive"));

        verify(userPreferenceRepository, atLeastOnce()).save(any(UserPreference.class));
    }

    @Test
    @DisplayName("GET /api/company/active-context - Saved active preference is respected among multiple memberships")
    void testGetActiveContext_SavedPreferenceRespected() throws Exception {
        preference.setActiveCompanyId(200L); // saved preference points to Beta Solutions
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberAlpha, memberBeta));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));

        mockMvc.perform(get("/api/company/active-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasEligibleMemberships").value(true))
                .andExpect(jsonPath("$.data.availableCompaniesCount").value(2))
                .andExpect(jsonPath("$.data.companyId").value(200))
                .andExpect(jsonPath("$.data.companyName").value("Beta Solutions"))
                .andExpect(jsonPath("$.data.role").value("RECRUITER"))
                .andExpect(jsonPath("$.data.title").value("Senior Tech Recruiter"));
    }

    @Test
    @DisplayName("GET /api/company/active-context - Invalid saved preference recovers deterministically")
    void testGetActiveContext_InvalidPreference_RecoversDeterministically() throws Exception {
        preference.setActiveCompanyId(999L); // orphaned / revoked company ID
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberAlpha, memberBeta));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));
        when(userPreferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));

        mockMvc.perform(get("/api/company/active-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasEligibleMemberships").value(true))
                .andExpect(jsonPath("$.data.companyId").value(100)) // Recovered to Alpha Corp (COMPANY_OWNER priority)
                .andExpect(jsonPath("$.data.companyName").value("Alpha Corp"));

        assertEquals(100L, preference.getActiveCompanyId());
        verify(userPreferenceRepository, atLeastOnce()).save(preference);
    }

    @Test
    @DisplayName("GET /api/company/active-context - Zero eligible memberships returns empty context cleanly")
    void testGetActiveContext_ZeroEligibleMemberships() throws Exception {
        CompanyMember pendingMember = CompanyMember.builder()
                .id(50L)
                .user(user)
                .company(companyAlpha)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.PENDING)
                .build();

        preference.setActiveCompanyId(100L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(pendingMember));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));
        when(userPreferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));

        mockMvc.perform(get("/api/company/active-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasEligibleMemberships").value(false))
                .andExpect(jsonPath("$.data.availableCompaniesCount").value(0))
                .andExpect(jsonPath("$.data.companyId").doesNotExist());

        assertNull(preference.getActiveCompanyId());
    }

    @Test
    @DisplayName("GET /api/company/active-context - Suspended company is excluded from eligible memberships")
    void testGetActiveContext_SuspendedCompanyExcluded() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberSuspended));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));

        mockMvc.perform(get("/api/company/active-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasEligibleMemberships").value(false))
                .andExpect(jsonPath("$.data.availableCompaniesCount").value(0));
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Valid switch updates preference and invalidates user cache")
    void testSwitchActiveContext_Success() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyRepository.findById(200L)).thenReturn(Optional.of(companyBeta));
        when(companyMemberRepository.findByCompanyIdAndUserId(200L, 1L)).thenReturn(Optional.of(memberBeta));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));
        when(userPreferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberAlpha, memberBeta));

        SwitchCompanyContextRequest request = SwitchCompanyContextRequest.builder()
                .companyId(200L)
                .build();

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(200))
                .andExpect(jsonPath("$.data.companyName").value("Beta Solutions"))
                .andExpect(jsonPath("$.data.role").value("RECRUITER"))
                .andExpect(jsonPath("$.data.title").value("Senior Tech Recruiter"));

        assertEquals(200L, preference.getActiveCompanyId());
        verify(userPreferenceRepository).save(preference);
        verify(cacheInvalidationService).invalidateUserDashboard(1L);
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects company where user has no membership")
    void testSwitchActiveContext_NoMembership_ThrowsUnauthorized() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyRepository.findById(999L)).thenReturn(Optional.of(Company.builder().id(999L).name("Unknown Corp").status("ACTIVE").deleted(false).build()));
        when(companyMemberRepository.findByCompanyIdAndUserId(999L, 1L)).thenReturn(Optional.empty());

        SwitchCompanyContextRequest request = SwitchCompanyContextRequest.builder()
                .companyId(999L)
                .build();

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        verify(userPreferenceRepository, never()).save(any());
        verify(cacheInvalidationService, never()).invalidateUserDashboard(any());
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects company where membership is not ACTIVE")
    void testSwitchActiveContext_InactiveMembership_ThrowsUnauthorized() throws Exception {
        CompanyMember inactiveMember = CompanyMember.builder()
                .id(40L)
                .user(user)
                .company(companyBeta)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.SUSPENDED)
                .build();

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyRepository.findById(200L)).thenReturn(Optional.of(companyBeta));
        when(companyMemberRepository.findByCompanyIdAndUserId(200L, 1L)).thenReturn(Optional.of(inactiveMember));

        SwitchCompanyContextRequest request = SwitchCompanyContextRequest.builder()
                .companyId(200L)
                .build();

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());

        verify(userPreferenceRepository, never()).save(any());
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects switch to suspended company")
    void testSwitchActiveContext_SuspendedCompany_ThrowsBadRequest() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyRepository.findById(300L)).thenReturn(Optional.of(companySuspended));

        SwitchCompanyContextRequest request = SwitchCompanyContextRequest.builder()
                .companyId(300L)
                .build();

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects company not yet eligible for tenant access")
    void testSwitchActiveContext_PendingCompany_ThrowsBadRequest() throws Exception {
        Company pendingCompany = Company.builder()
                .id(400L).name("Pending Corp").domain("pending.example")
                .status("PENDING").deleted(false).build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyRepository.findById(400L)).thenReturn(Optional.of(pendingCompany));

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyId\":400}"))
                .andExpect(status().isBadRequest());

        verify(companyMemberRepository, never()).findByCompanyIdAndUserId(any(), any());
        verify(userPreferenceRepository, never()).save(any());
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects disabled account before tenant resolution")
    void testSwitchActiveContext_DisabledAccount_ThrowsUnauthorized() throws Exception {
        user.setEnabled(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyId\":200}"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(companyRepository, companyMemberRepository, userPreferenceRepository, cacheInvalidationService);
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects non-existent company")
    void testSwitchActiveContext_NonExistentCompany_ThrowsNotFound() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyRepository.findById(888L)).thenReturn(Optional.empty());

        SwitchCompanyContextRequest request = SwitchCompanyContextRequest.builder()
                .companyId(888L)
                .build();

        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /api/company/active-context - Rejects null companyId")
    void testSwitchActiveContext_NullCompanyId_ThrowsBadRequest() throws Exception {
        mockMvc.perform(put("/api/company/active-context")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyId\": null}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("DELETE /api/company/active-context - Clears active company context")
    void testClearActiveContext_Success() throws Exception {
        preference.setActiveCompanyId(100L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));
        when(userPreferenceRepository.save(any(UserPreference.class))).thenAnswer(i -> i.getArgument(0));

        mockMvc.perform(delete("/api/company/active-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertNull(preference.getActiveCompanyId());
        verify(userPreferenceRepository).save(preference);
    }

    @Test
    @DisplayName("GET /api/company/my-memberships - Returns memberships with isCurrentContext and logo flags")
    void testGetMyMemberships_IncludesContextFlags() throws Exception {
        preference.setActiveCompanyId(200L); // Beta Solutions active
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberAlpha, memberBeta, memberSuspended));
        when(userPreferenceRepository.findByUserId(1L)).thenReturn(Optional.of(preference));

        mockMvc.perform(get("/api/company/my-memberships"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)))
                // Alpha Corp
                .andExpect(jsonPath("$.data[0].companyId").value(100))
                .andExpect(jsonPath("$.data[0].companyName").value("Alpha Corp"))
                .andExpect(jsonPath("$.data[0].companyLogoUrl").value("https://static.hirrapp.com/alpha-logo.png"))
                .andExpect(jsonPath("$.data[0].isCurrentContext").value(false))
                .andExpect(jsonPath("$.data[0].isEligibleForWorkspace").value(true))
                // Beta Solutions (active context)
                .andExpect(jsonPath("$.data[1].companyId").value(200))
                .andExpect(jsonPath("$.data[1].companyName").value("Beta Solutions"))
                .andExpect(jsonPath("$.data[1].companyLogoUrl").value("https://static.hirrapp.com/beta-logo.png"))
                .andExpect(jsonPath("$.data[1].isCurrentContext").value(true))
                .andExpect(jsonPath("$.data[1].isEligibleForWorkspace").value(true))
                // Suspended Tech (not eligible)
                .andExpect(jsonPath("$.data[2].companyId").value(300))
                .andExpect(jsonPath("$.data[2].isCurrentContext").value(false))
                .andExpect(jsonPath("$.data[2].isEligibleForWorkspace").value(false));
    }

    @Test
    @DisplayName("Company resource endpoints reject an explicit company ID without active membership")
    void explicitForeignCompanyCannotBeResolvedForInterviewResources() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(companyMemberRepository.findByUserId(1L)).thenReturn(List.of(memberAlpha));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> controller.getCompanyInterviewStats("200", null, userPrincipal));
    }
}
