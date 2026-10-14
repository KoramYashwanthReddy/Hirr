package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.dto.FollowStatusResponse;
import com.hyrrapp.modules.follow.entity.TargetType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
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

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class CompanyProfileFollowIntegrationTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ProfileIdentityService profileIdentityService;

    @InjectMocks
    private CompanyViewController companyViewController;

    private MockMvc mockMvc;
    private UserPrincipal testViewer;

    @BeforeEach
    void setUp() {
        testViewer = UserPrincipal.builder()
                .id(20L)
                .email("viewer@example.com")
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(companyViewController)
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
                        String authHeader = webRequest.getHeader("X-Mock-Auth");
                        if ("true".equalsIgnoreCase(authHeader)) {
                            return testViewer;
                        }
                        return null;
                    }
                })
                .build();
    }

    @Test
    @DisplayName("GET /api/companies/public/{companyId} returns company profile with viewer follow metrics")
    void testGetCompanyById_AuthenticatedViewer() throws Exception {
        Company company = Company.builder()
                .id(101L)
                .name("Acme Corporation")
                .legalRegisteredName("Acme Corp LLC")
                .deleted(false)
                .status("ACTIVE")
                .build();

        when(companyRepository.findById(101L)).thenReturn(Optional.of(company));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(101L, "ACTIVE")).thenReturn(5L);
        when(profileIdentityService.isProfileEligible(ProfileType.COMPANY, 101L)).thenReturn(true);

        FollowStatusResponse followStatus = FollowStatusResponse.builder()
                .isFollowing(true)
                .followerCount(150L)
                .followingCount(25L)
                .targetType(TargetType.COMPANY)
                .targetId(101L)
                .build();

        when(profileIdentityService.resolveViewerStatus(eq(testViewer), eq(ProfileType.COMPANY), eq(101L)))
                .thenReturn(followStatus);

        mockMvc.perform(get("/api/companies/public/101")
                        .header("X-Mock-Auth", "true")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(101))
                .andExpect(jsonPath("$.data.name").value("Acme Corporation"))
                .andExpect(jsonPath("$.data.profileType").value("COMPANY"))
                .andExpect(jsonPath("$.data.followEligible").value(true))
                .andExpect(jsonPath("$.data.isFollowing").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(150));
    }

    @Test
    @DisplayName("GET /api/companies/public/{companyId} returns company profile for anonymous viewer with isFollowing false")
    void testGetCompanyById_AnonymousViewer() throws Exception {
        Company company = Company.builder()
                .id(102L)
                .name("Tech Corp")
                .deleted(false)
                .status("ACTIVE")
                .build();

        when(companyRepository.findById(102L)).thenReturn(Optional.of(company));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(102L, "ACTIVE")).thenReturn(3L);
        when(profileIdentityService.isProfileEligible(ProfileType.COMPANY, 102L)).thenReturn(true);

        FollowStatusResponse followStatus = FollowStatusResponse.builder()
                .isFollowing(false)
                .followerCount(88L)
                .followingCount(0L)
                .targetType(TargetType.COMPANY)
                .targetId(102L)
                .build();

        when(profileIdentityService.resolveViewerStatus(eq(null), eq(ProfileType.COMPANY), eq(102L)))
                .thenReturn(followStatus);

        mockMvc.perform(get("/api/companies/public/102")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(102))
                .andExpect(jsonPath("$.data.isFollowing").value(false))
                .andExpect(jsonPath("$.data.followerCount").value(88));
    }
}
