package com.hyrrapp.modules.company.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class PublicCompanyProfileAndCareersTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private ProfileIdentityService profileIdentityService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Company publishedCompany;
    private JobPosting activeJob;
    private UserPrincipal testUserPrincipal;

    @BeforeEach
    void setUp() {
        CompanyViewController controller = new CompanyViewController(
                companyRepository,
                jobPostingRepository,
                profileIdentityService
        );

        testUserPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("user@example.com")
                .role(Role.USER)
                .build();

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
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
                        String authHeader = webRequest.getHeader("X-Authenticated");
                        if ("true".equalsIgnoreCase(authHeader)) {
                            return testUserPrincipal;
                        }
                        return null; // Represents unauthenticated anonymous public visitor
                    }
                })
                .build();

        publishedCompany = Company.builder()
                .id(100L)
                .name("Acme Cloud Corp")
                .legalRegisteredName("Acme Cloud Corporation LLC")
                .domain("acmecloud.com")
                .website("https://acmecloud.com")
                .tagline("Next-generation cloud infrastructure")
                .description("Acme Cloud is an enterprise provider of high availability cloud computing.")
                .industry("Cloud Computing")
                .companySize("500-1000")
                .companyType("Privately Held")
                .foundedYear(2018)
                .address("100 Tech Boulevard")
                .city("San Francisco")
                .state("CA")
                .postalCode("94107")
                .country("United States")
                .email("careers@acmecloud.com")
                .phone("+1 415-555-0199")
                .logoUrl("/api/companies/public/assets/acme-logo.png")
                .bannerUrl("/api/companies/public/assets/acme-banner.jpg")
                .primaryBrandColor("#2563EB")
                .secondaryBrandColor("#0F172A")
                .socialLinkedin("https://linkedin.com/company/acmecloud")
                .socialTwitter("https://x.com/acmecloud")
                .socialGithub("https://github.com/acmecloud")
                .businessRegistrationNo("REG-999888")
                .taxIdEin("XX-XXXXXXX")
                .verificationStatus("VERIFIED")
                .status("ACTIVE")
                .deleted(false)
                .build();

        activeJob = JobPosting.builder()
                .id(200L)
                .companyId(100L)
                .company("Acme Cloud Corp")
                .title("Staff Cloud Architect")
                .subtitle("Distributed Systems")
                .department("Engineering")
                .location("San Francisco, CA / Remote")
                .employmentType("Full-time")
                .experienceLevel("Staff / Principal")
                .salaryRange("$180,000 - $240,000")
                .description("Lead core infrastructure scaling.")
                .responsibilities("Architect zero-downtime microservices.")
                .skills("Java, Kubernetes, Go, AWS")
                .openingsCount(2)
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should retrieve public company profile by ID with branding and isolated tax info")
    void testGetCompanyById_Success() throws Exception {
        when(companyRepository.findById(100L)).thenReturn(Optional.of(publishedCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(1L);

        mockMvc.perform(get("/api/companies/public/100")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.companyId").value(100))
                .andExpect(jsonPath("$.data.name").value("Acme Cloud Corp"))
                .andExpect(jsonPath("$.data.tagline").value("Next-generation cloud infrastructure"))
                .andExpect(jsonPath("$.data.industry").value("Cloud Computing"))
                .andExpect(jsonPath("$.data.logoUrl").value("/api/companies/public/assets/acme-logo.png"))
                .andExpect(jsonPath("$.data.bannerUrl").value("/api/companies/public/assets/acme-banner.jpg"))
                .andExpect(jsonPath("$.data.primaryBrandColor").value("#2563EB"))
                .andExpect(jsonPath("$.data.secondaryBrandColor").value("#0F172A"))
                .andExpect(jsonPath("$.data.verificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.activeJobsCount").value(1))
                .andExpect(jsonPath("$.data.taxIdEin").doesNotExist())
                .andExpect(jsonPath("$.data.businessRegistrationNo").doesNotExist());
    }

    @Test
    @DisplayName("Should retrieve public company profile by domain")
    void testGetCompanyByDomain_Success() throws Exception {
        when(companyRepository.findByDomain("acmecloud.com")).thenReturn(Optional.of(publishedCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(1L);

        mockMvc.perform(get("/api/companies/public/domain/acmecloud.com")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.domain").value("acmecloud.com"))
                .andExpect(jsonPath("$.data.name").value("Acme Cloud Corp"));
    }

    @Test
    @DisplayName("Should return 404 when company does not exist")
    void testGetCompanyById_NotFound() throws Exception {
        when(companyRepository.findById(999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/companies/public/999")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Should return 404 when company is deleted or suspended")
    void testGetCompanyById_DeletedOrSuspended() throws Exception {
        Company deletedCompany = Company.builder()
                .id(101L)
                .name("Deleted Co")
                .deleted(true)
                .status("DELETED")
                .build();
        when(companyRepository.findById(101L)).thenReturn(Optional.of(deletedCompany));

        mockMvc.perform(get("/api/companies/public/101")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());

        Company suspendedCompany = Company.builder()
                .id(102L)
                .name("Suspended Co")
                .deleted(false)
                .status("SUSPENDED")
                .build();
        when(companyRepository.findById(102L)).thenReturn(Optional.of(suspendedCompany));

        mockMvc.perform(get("/api/companies/public/102")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Should retrieve active published company jobs with filtering and pagination")
    void testGetCompanyJobs_Success() throws Exception {
        when(companyRepository.findById(100L)).thenReturn(Optional.of(publishedCompany));

        PageRequest pageRequest = PageRequest.of(0, 10);
        Page<JobPosting> jobsPage = new PageImpl<>(List.of(activeJob), pageRequest, 1);
        when(jobPostingRepository.findPublicCompanyJobs(eq(100L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(jobsPage);

        mockMvc.perform(get("/api/companies/public/100/jobs")
                        .param("query", "Staff")
                        .param("department", "Engineering")
                        .param("page", "0")
                        .param("size", "10")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content[0].id").value(200))
                .andExpect(jsonPath("$.data.content[0].title").value("Staff Cloud Architect"))
                .andExpect(jsonPath("$.data.content[0].department").value("Engineering"))
                .andExpect(jsonPath("$.data.content[0].employmentType").value("Full-time"))
                .andExpect(jsonPath("$.data.content[0].salaryRange").value("$180,000 - $240,000"))
                .andExpect(jsonPath("$.data.content[0].applyUrl").value("/app/user/job-detail/job-detail.html?id=200"));
    }

    @Test
    @DisplayName("Should return empty list gracefully when company has no active jobs")
    void testGetCompanyJobs_Empty() throws Exception {
        when(companyRepository.findById(100L)).thenReturn(Optional.of(publishedCompany));

        PageRequest pageRequest = PageRequest.of(0, 10);
        Page<JobPosting> emptyPage = new PageImpl<>(Collections.emptyList(), pageRequest, 0);
        when(jobPostingRepository.findPublicCompanyJobs(eq(100L), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(emptyPage);

        mockMvc.perform(get("/api/companies/public/100/jobs")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.empty").value(true));
    }

    @Test
    @DisplayName("Should retrieve careers page aggregate payload with featured role and filter options")
    void testGetCompanyCareers_Success() throws Exception {
        when(companyRepository.findById(100L)).thenReturn(Optional.of(publishedCompany));
        when(jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(100L, "ACTIVE")).thenReturn(1L);

        PageRequest pageRequest = PageRequest.of(0, 1);
        Page<JobPosting> latestJobs = new PageImpl<>(List.of(activeJob), pageRequest, 1);
        when(jobPostingRepository.findPublicCompanyJobs(eq(100L), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(latestJobs);

        when(jobPostingRepository.findByCompanyId(100L)).thenReturn(List.of(activeJob));

        mockMvc.perform(get("/api/companies/public/100/careers")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.company.name").value("Acme Cloud Corp"))
                .andExpect(jsonPath("$.data.featuredJob.title").value("Staff Cloud Architect"))
                .andExpect(jsonPath("$.data.totalActiveJobs").value(1))
                .andExpect(jsonPath("$.data.departments[0]").value("Engineering"))
                .andExpect(jsonPath("$.data.locations[0]").value("San Francisco, CA / Remote"))
                .andExpect(jsonPath("$.data.employmentTypes[0]").value("Full-time"));
    }
}
