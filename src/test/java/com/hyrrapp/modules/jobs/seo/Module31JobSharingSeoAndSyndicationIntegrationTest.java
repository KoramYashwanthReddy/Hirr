package com.hyrrapp.modules.jobs.seo;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.jobs.seo.dto.JobSeoMetadataDto;
import com.hyrrapp.modules.jobs.seo.service.JobSeoService;
import com.hyrrapp.modules.jobs.seo.service.JobSlugService;
import com.hyrrapp.modules.jobs.syndication.dto.JobSyndicationStatusDto;
import com.hyrrapp.modules.jobs.syndication.document.SyndicationSnapshot;
import com.hyrrapp.modules.jobs.syndication.store.PublicationJsonStore;
import com.hyrrapp.modules.jobs.syndication.service.JobSyndicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Module31JobSharingSeoAndSyndicationIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobSlugService jobSlugService;

    @Autowired
    private JobSeoService jobSeoService;

    @Autowired
    private JobSyndicationService jobSyndicationService;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private PublicationJsonStore syndicationRepo;

    @Autowired
    private ObjectMapper objectMapper;

    private User recruiterUser;
    private User otherRecruiterUser;
    private User candidateUser;
    private Company company;
    private Company otherCompany;
    private JobPosting publicJob;
    private JobPosting draftJob;
    private JobPosting closedJob;
    private JobPosting expiredJob;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        company = companyRepository.save(Company.builder()
                .name("Acme Tech Innovations")
                .domain("acme.example.com")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        otherCompany = companyRepository.save(Company.builder()
                .name("Stark Enterprises")
                .domain("stark.example.com")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        recruiterUser = userRepository.save(User.builder()
                .email("recruiter@acme.example.com")
                .password("encoded_pass")
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        otherRecruiterUser = userRepository.save(User.builder()
                .email("recruiter@stark.example.com")
                .password("encoded_pass")
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        candidateUser = userRepository.save(User.builder()
                .email("candidate@example.com")
                .password("encoded_pass")
                .role(Role.USER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(company)
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(otherCompany)
                .user(otherRecruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // 1. Active, approved, discoverable public job
        publicJob = jobPostingRepository.save(JobPosting.builder()
                .title("Lead Staff Software Engineer")
                .company("Acme Tech Innovations")
                .companyId(company.getId())
                .userId(recruiterUser.getId())
                .location("Bangalore, India")
                .workMode("Hybrid")
                .employmentType("FULL_TIME")
                .salaryMin(new BigDecimal("3500000.00"))
                .salaryMax(new BigDecimal("5000000.00"))
                .currency("INR")
                .payPeriod("ANNUAL")
                .isSalaryDisclosed(true)
                .description("Build enterprise cloud architectures and scalable backend services with Java 21.")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(2))
                .expiresAt(LocalDateTime.now().plusDays(28))
                .build());

        // 2. Draft job (Not discoverable)
        draftJob = jobPostingRepository.save(JobPosting.builder()
                .title("Confidential VP Engineering")
                .company("Acme Tech Innovations")
                .companyId(company.getId())
                .userId(recruiterUser.getId())
                .location("Remote")
                .status("DRAFT")
                .approvalStatus("PENDING")
                .description("Confidential executive role")
                .build());

        // 3. Closed job
        closedJob = jobPostingRepository.save(JobPosting.builder()
                .title("Senior Product Designer")
                .company("Acme Tech Innovations")
                .companyId(company.getId())
                .userId(recruiterUser.getId())
                .location("Bangalore, India")
                .status("CLOSED")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(7))
                .closedAt(LocalDateTime.now().minusDays(1))
                .description("Role filled successfully.")
                .build());

        // 4. Expired job
        expiredJob = jobPostingRepository.save(JobPosting.builder()
                .title("DevOps Engineer")
                .company("Acme Tech Innovations")
                .companyId(company.getId())
                .userId(recruiterUser.getId())
                .location("Remote")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now().minusDays(40))
                .expiresAt(LocalDateTime.now().minusDays(2))
                .description("Past deadline posting.")
                .build());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Phase 1: Slug Generation & URL Resolution Tests
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Slug Service: Generates clean, normalized, safe slugs")
    void testSlugGeneration() {
        String slug = jobSlugService.generateSlug("Lead Staff Engineer / Architect", "Acme Tech & Co.", "Bangalore, IN");
        assertEquals("lead-staff-engineer-architect-acme-tech-co-bangalore-in", slug);

        // Hostile / Unicode characters
        String hostileSlug = jobSlugService.generateSlug("Senior C++ & Python Developer <script>alert(1)</script>", "O'Reilly & Sons", "Zürich");
        assertFalse(hostileSlug.contains("<"));
        assertFalse(hostileSlug.contains(">"));
        assertFalse(hostileSlug.contains("'"));
        assertTrue(hostileSlug.contains("scriptalert1script"));
    }

    @Test
    @DisplayName("Slug Service: Accurately extracts numeric job ID from slug and direct ID")
    void testJobIdExtraction() {
        Optional<Long> id1 = jobSlugService.extractJobId("lead-staff-software-engineer-acme-12");
        assertTrue(id1.isPresent());
        assertEquals(12L, id1.get());

        Optional<Long> id2 = jobSlugService.extractJobId("42");
        assertTrue(id2.isPresent());
        assertEquals(42L, id2.get());

        Optional<Long> id3 = jobSlugService.extractJobId("invalid-slug-without-number");
        assertTrue(id3.isEmpty());
    }

    @Test
    @DisplayName("Public Route: 301 Redirect from numeric ID to Canonical Slug URL")
    void testCanonicalRedirect() throws Exception {
        String canonicalSlug = jobSlugService.generateSlug(publicJob.getTitle(), publicJob.getCompany(), publicJob.getLocation());
        String expectedPath = "/jobs/" + canonicalSlug + "-" + publicJob.getId();

        mockMvc.perform(get("/jobs/" + publicJob.getId()))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", expectedPath));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Phase 2: Public Job Detail Experience & Visibility Enforcement
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Public Job Page: Returns 200 HTML with pre-rendered SEO and JSON-LD for discoverable jobs")
    void testPublicJobPageRendering() throws Exception {
        String canonicalSlug = jobSlugService.generateSlug(publicJob.getTitle(), publicJob.getCompany(), publicJob.getLocation());
        String canonicalPath = "/jobs/" + canonicalSlug + "-" + publicJob.getId();

        mockMvc.perform(get(canonicalPath))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Lead Staff Software Engineer")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Acme Tech Innovations")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("application/ld+json")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("JobPosting")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("index, follow")));
    }

    @Test
    @DisplayName("Security & Privacy: Draft job returns 404 to anonymous visitors")
    void testDraftJobNotAccessiblePublicly() throws Exception {
        String canonicalSlug = jobSlugService.generateSlug(draftJob.getTitle(), draftJob.getCompany(), draftJob.getLocation());
        String path = "/jobs/" + canonicalSlug + "-" + draftJob.getId();

        mockMvc.perform(get(path))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Lifecycle: Closed job renders with Applications Closed banner and noindex")
    void testClosedJobRendersNotice() throws Exception {
        String canonicalSlug = jobSlugService.generateSlug(closedJob.getTitle(), closedJob.getCompany(), closedJob.getLocation());
        String path = "/jobs/" + canonicalSlug + "-" + closedJob.getId();

        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("This position is no longer accepting applications")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("noindex, follow")));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Phase 3 & 4: Technical SEO & Schema.org JobPosting JSON-LD Safety
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("SEO Service: JSON-LD neutralizes malicious script injection vectors")
    void testJsonLdInjectionResistance() {
        JobPosting hostileJob = jobPostingRepository.save(JobPosting.builder()
                .title("Hostile Role </script><script>alert('xss')</script>")
                .company("Evil Corp")
                .location("Nowhere")
                .description("Hacking attempt </script><script>alert(1)</script>")
                .status("ACTIVE")
                .approvalStatus("APPROVED")
                .publishedAt(LocalDateTime.now())
                .build());

        String jsonLd = jobSeoService.generateJobPostingJsonLd(hostileJob);
        assertNotNull(jsonLd);
        assertFalse(jsonLd.contains("</script>"));
        assertFalse(jsonLd.contains("</Script>"));
        assertTrue(jsonLd.contains("<\\/script>"));
    }

    @Test
    @DisplayName("SEO Service: Formats authoritative baseSalary, organization, and telecommute properly")
    void testJsonLdFieldsAccuracy() throws Exception {
        String jsonLd = jobSeoService.generateJobPostingJsonLd(publicJob);
        assertNotNull(jsonLd);

        var node = objectMapper.readTree(jsonLd);
        assertEquals("https://schema.org/", node.get("@context").asText());
        assertEquals("JobPosting", node.get("@type").asText());
        assertEquals("Lead Staff Software Engineer", node.get("title").asText());
        assertEquals("Acme Tech Innovations", node.get("hiringOrganization").get("name").asText());
        assertEquals("3500000.0", node.get("baseSalary").get("value").get("minValue").asText());
        assertEquals("5000000.0", node.get("baseSalary").get("value").get("maxValue").asText());
        assertEquals("INR", node.get("baseSalary").get("currency").asText());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Phase 5: XML Sitemap & Robots.txt
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Sitemap: Returns valid XML containing only active eligible jobs")
    void testSitemapGeneration() throws Exception {
        mockMvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<urlset")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("lead-staff-software-engineer")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("confidential-vp-engineering"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("past-deadline-posting"))));
    }

    @Test
    @DisplayName("Robots.txt: Serves directives referencing canonical sitemaps")
    void testRobotsTxt() throws Exception {
        mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("User-agent: *")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Allow: /jobs/")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sitemap: http://localhost:8080/sitemap.xml")));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Phase 7 & 8: External Job Syndication & Role-Based Management
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Syndication Feed: Public XML feed serves active jobs with valid CDATA escaping")
    void testSyndicationFeedXml() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/syndication/feed.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("<source>")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Lead Staff Software Engineer")));
    }

    @Test
    @DisplayName("Syndication Feed: Public JSON feed serves active jobs")
    void testSyndicationFeedJson() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/syndication/jobs.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[*].title", org.hamcrest.Matchers.hasItem("Lead Staff Software Engineer")));
    }

    @Test
    @DisplayName("Recruiter Management: Authorized recruiter can syndicate, retry, and remove syndication")
    void testRecruiterSyndicationLifecycle() {
        UserPrincipal principal = UserPrincipal.create(recruiterUser);

        // 1. Syndicate to GOOGLE_JOBS
        JobSyndicationStatusDto synResult = jobSyndicationService.syndicateJob(publicJob.getId(), "GOOGLE_JOBS", principal);
        assertNotNull(synResult);
        assertEquals("SYNCED", synResult.getStatus());
        assertEquals("GOOGLE_JOBS", synResult.getProvider());
        assertTrue(synResult.isEligible());

        // 2. Query status list
        List<JobSyndicationStatusDto> statuses = jobSyndicationService.getJobSyndicationStatuses(publicJob.getId(), principal);
        assertFalse(statuses.isEmpty());
        JobSyndicationStatusDto googleStatus = statuses.stream()
                .filter(s -> "GOOGLE_JOBS".equals(s.getProvider()))
                .findFirst().orElseThrow();
        assertEquals("SYNCED", googleStatus.getStatus());

        // 3. Retry syndication
        JobSyndicationStatusDto retryResult = jobSyndicationService.retrySyndication(publicJob.getId(), "GOOGLE_JOBS", principal);
        assertEquals("SYNCED", retryResult.getStatus());
        assertEquals(1, retryResult.getRetryCount());

        // 4. Remove syndication
        JobSyndicationStatusDto removeResult = jobSyndicationService.removeSyndication(publicJob.getId(), "GOOGLE_JOBS", principal);
        assertEquals("REMOVED", removeResult.getStatus());
    }

    @Test
    @DisplayName("Tenant Isolation: Recruiter cannot manage syndication of jobs belonging to another company")
    void testTenantIsolationOnSyndication() {
        UserPrincipal otherPrincipal = UserPrincipal.create(otherRecruiterUser);

        assertThrows(Exception.class, () -> {
            jobSyndicationService.syndicateJob(publicJob.getId(), "GOOGLE_JOBS", otherPrincipal);
        });
    }
}
