package com.hyrrapp.modules.search.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
import com.hyrrapp.modules.recommendation.repository.UserSavedJobRepository;
import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.search.dto.JobSearchResultDto;
import com.hyrrapp.modules.search.service.impl.JobSearchServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrustedJobSearchCardVerificationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserSavedJobRepository userSavedJobRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyVerificationRepository companyVerificationRepository;

    @InjectMocks
    private JobSearchServiceImpl jobSearchService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jobSearchService, "companyRepository", companyRepository);
        ReflectionTestUtils.setField(jobSearchService, "companyVerificationRepository", companyVerificationRepository);
    }

    @Test
    @DisplayName("Verified company displays Verified badge, profile link, and public logo")
    void testVerifiedCompanyDisplaysVerifiedBadgeAndIdentity() {
        JobPosting job = JobPosting.builder()
                .id(101L)
                .title("Senior Cloud Architect")
                .company("Acme Global")
                .companyId(10L)
                .location("Bengaluru, India")
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        Company company = Company.builder()
                .id(10L)
                .name("Acme Global")
                .domain("acmeglobal.com")
                .logoUrl("https://cdn.example.com/logos/acme.png")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .deleted(false)
                .build();

        CompanyVerification verification = CompanyVerification.builder()
                .id(1L)
                .company(company)
                .status(VerificationStatus.APPROVED)
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));
        when(companyRepository.findAllById(anyCollection()))
                .thenReturn(List.of(company));
        when(companyVerificationRepository.findByCompanyIdIn(anyCollection()))
                .thenReturn(List.of(verification));

        JobSearchCriteria criteria = new JobSearchCriteria();
        criteria.setQuery("Cloud");

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(criteria, null);

        assertNotNull(response);
        assertEquals(1, response.getContent().size());
        JobSearchResultDto dto = response.getContent().get(0);

        assertTrue(dto.getIsCompanyVerified());
        assertEquals("VERIFIED", dto.getEmployerVerificationStatus());
        assertEquals("Verified Employer", dto.getTrustBadgeLabel());
        assertEquals("https://cdn.example.com/logos/acme.png", dto.getCompanyLogoUrl());
        assertEquals("/app/user/view-company/view-company.html?companyId=10", dto.getCompanyProfileUrl());
        assertTrue(dto.getBadges().stream().anyMatch(b -> "verified".equals(b.getType())));

        // Zero N+1 verification: findAllById and findByCompanyIdIn called at most once
        verify(companyRepository, times(1)).findAllById(anyCollection());
        verify(companyVerificationRepository, times(1)).findByCompanyIdIn(anyCollection());
    }

    @Test
    @DisplayName("Pending company suppresses Verified badge and sets status PENDING")
    void testPendingCompanySuppressesVerifiedBadge() {
        JobPosting job = JobPosting.builder()
                .id(102L)
                .title("Frontend Developer")
                .company("Beta Startups")
                .companyId(20L)
                .location("Remote")
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        Company company = Company.builder()
                .id(20L)
                .name("Beta Startups")
                .status("ACTIVE")
                .verificationStatus("SUBMITTED")
                .deleted(false)
                .build();

        CompanyVerification verification = CompanyVerification.builder()
                .id(2L)
                .company(company)
                .status(VerificationStatus.UNDER_REVIEW)
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));
        when(companyRepository.findAllById(anyCollection()))
                .thenReturn(List.of(company));
        when(companyVerificationRepository.findByCompanyIdIn(anyCollection()))
                .thenReturn(List.of(verification));

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), null);

        assertNotNull(response);
        JobSearchResultDto dto = response.getContent().get(0);

        assertFalse(dto.getIsCompanyVerified());
        assertEquals("PENDING", dto.getEmployerVerificationStatus());
        assertNull(dto.getTrustBadgeLabel());
        assertTrue(dto.getBadges().stream().noneMatch(b -> "verified".equals(b.getType())));
    }

    @Test
    @DisplayName("Suspended company suppresses Verified badge even if previously approved")
    void testSuspendedCompanySuppressesVerifiedBadge() {
        JobPosting job = JobPosting.builder()
                .id(103L)
                .title("Backend Engineer")
                .company("Compromised Corp")
                .companyId(30L)
                .location("Hyderabad, India")
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        Company company = Company.builder()
                .id(30L)
                .name("Compromised Corp")
                .status("SUSPENDED") // suspended!
                .verificationStatus("APPROVED") // previously approved
                .deleted(false)
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));
        when(companyRepository.findAllById(anyCollection()))
                .thenReturn(List.of(company));
        when(companyVerificationRepository.findByCompanyIdIn(anyCollection()))
                .thenReturn(Collections.emptyList());

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), null);

        assertNotNull(response);
        JobSearchResultDto dto = response.getContent().get(0);

        assertFalse(dto.getIsCompanyVerified());
        assertEquals("SUSPENDED", dto.getEmployerVerificationStatus());
        assertNull(dto.getTrustBadgeLabel());
        assertTrue(dto.getBadges().stream().noneMatch(b -> "verified".equals(b.getType())));
    }

    @Test
    @DisplayName("Rejected company suppresses Verified badge and sets status REJECTED")
    void testRejectedCompanySuppressesVerifiedBadge() {
        JobPosting job = JobPosting.builder()
                .id(104L)
                .title("QA Analyst")
                .company("Fake Co")
                .companyId(40L)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        Company company = Company.builder()
                .id(40L)
                .name("Fake Co")
                .status("ACTIVE")
                .verificationStatus("REJECTED")
                .deleted(false)
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));
        when(companyRepository.findAllById(anyCollection()))
                .thenReturn(List.of(company));
        when(companyVerificationRepository.findByCompanyIdIn(anyCollection()))
                .thenReturn(Collections.emptyList());

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), null);

        assertNotNull(response);
        JobSearchResultDto dto = response.getContent().get(0);

        assertFalse(dto.getIsCompanyVerified());
        assertEquals("REJECTED", dto.getEmployerVerificationStatus());
        assertNull(dto.getTrustBadgeLabel());
    }

    @Test
    @DisplayName("Job without companyId defaults safely to UNVERIFIED and no badge")
    void testJobWithoutCompanyIdDefaultsSafely() {
        JobPosting job = JobPosting.builder()
                .id(105L)
                .title("Contractor")
                .company("Independent Employer")
                .companyId(null)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findListCards(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(job)));

        PageResponse<JobSearchResultDto> response = jobSearchService.searchJobs(new JobSearchCriteria(), null);

        assertNotNull(response);
        JobSearchResultDto dto = response.getContent().get(0);

        assertFalse(dto.getIsCompanyVerified());
        assertEquals("UNVERIFIED", dto.getEmployerVerificationStatus());
        assertNull(dto.getTrustBadgeLabel());
        assertNull(dto.getCompanyLogoUrl());
        assertNull(dto.getCompanyProfileUrl());
    }

    @Test
    @DisplayName("getJobById populates company identity and verification status accurately")
    void testGetJobByIdPopulatesCompanyIdentity() {
        JobPosting job = JobPosting.builder()
                .id(106L)
                .title("Staff Data Engineer")
                .company("Data Flow Inc")
                .companyId(60L)
                .createdAt(LocalDateTime.now())
                .status("ACTIVE")
                .build();

        Company company = Company.builder()
                .id(60L)
                .name("Data Flow Inc")
                .logoUrl("https://cdn.example.com/logos/dataflow.png")
                .status("ACTIVE")
                .verificationStatus("APPROVED")
                .verification("VERIFIED")
                .deleted(false)
                .build();

        when(jobPostingRepository.findById(106L)).thenReturn(Optional.of(job));
        when(companyRepository.findById(60L)).thenReturn(Optional.of(company));
        when(companyVerificationRepository.findByCompanyId(60L)).thenReturn(Optional.empty());

        JobSearchResultDto dto = jobSearchService.getJobById(106L, null);

        assertNotNull(dto);
        assertTrue(dto.getIsCompanyVerified());
        assertEquals("VERIFIED", dto.getEmployerVerificationStatus());
        assertEquals("Verified Employer", dto.getTrustBadgeLabel());
        assertEquals("https://cdn.example.com/logos/dataflow.png", dto.getCompanyLogoUrl());
        assertEquals("/app/user/view-company/view-company.html?companyId=60", dto.getCompanyProfileUrl());
    }
}

