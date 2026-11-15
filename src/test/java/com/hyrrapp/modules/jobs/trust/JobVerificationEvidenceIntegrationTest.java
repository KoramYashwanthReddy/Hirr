package com.hyrrapp.modules.jobs.trust;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationRepository;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class JobVerificationEvidenceIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyVerificationRepository companyVerificationRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private UserRepository userRepository;

    private Company verifiedCompany;
    private Company unverifiedCompany;
    private User recruiterUser;
    private JobPosting verifiedJob;
    private JobPosting unverifiedJob;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // 1. Create a verified company
        verifiedCompany = new Company();
        verifiedCompany.setName("Acme Tech Innovations");
        verifiedCompany.setDomain("acmetech.io");
        verifiedCompany.setWebsite("https://acmetech.io");
        verifiedCompany = companyRepository.save(verifiedCompany);

        CompanyVerification cv = new CompanyVerification();
        cv.setCompany(verifiedCompany);
        cv.setStatus(VerificationStatus.APPROVED);
        cv.setEmailVerified(true);
        cv.setDomainMatched(true);
        cv.setWebsiteVerified(true);
        cv.setReviewedAt(LocalDateTime.now().minusDays(10));
        // Private fields that must never leak to candidate APIs
        cv.setRiskScore(12);
        cv.setRiskReasons("Internal verification passed cleanly");
        cv.setEmailVerificationToken("private-token-secret-xyz");
        companyVerificationRepository.save(cv);

        // 2. Create recruiter user
        recruiterUser = new User();
        recruiterUser.setName("Sarah Jenkins");
        recruiterUser.setFirstName("Sarah");
        recruiterUser.setLastName("Jenkins");
        recruiterUser.setEmail("sarah.jenkins@acmetech.io");
        recruiterUser.setPassword("hashed_pwd");
        recruiterUser.setRole(Role.RECRUITER);
        recruiterUser.setActive(true);
        recruiterUser.setCreatedAt(LocalDateTime.now().minusMonths(6));
        recruiterUser.setUpdatedAt(LocalDateTime.now());
        recruiterUser = userRepository.save(recruiterUser);

        // Active company member
        CompanyMember member = new CompanyMember();
        member.setCompany(verifiedCompany);
        member.setUser(recruiterUser);
        member.setRole(CompanyRole.RECRUITER);
        member.setStatus(CompanyMemberStatus.ACTIVE);
        member.setTitle("Senior Technical Recruiter");
        companyMemberRepository.save(member);

        // 3. Create job posting for verified company
        verifiedJob = new JobPosting();
        verifiedJob.setCompanyId(verifiedCompany.getId());
        verifiedJob.setUserId(recruiterUser.getId());
        verifiedJob.setPostedBy("sarah.jenkins@acmetech.io");
        verifiedJob.setTitle("Principal Cloud Architect");
        verifiedJob.setDescription("Lead cloud modernization for enterprise systems.");
        verifiedJob.setLocation("Remote");
        verifiedJob.setStatus("ACTIVE");
        verifiedJob.setApprovalStatus("APPROVED");
        verifiedJob.setPublishedAt(LocalDateTime.now().minusDays(3));
        verifiedJob = jobPostingRepository.save(verifiedJob);

        // 4. Create unverified company with pending verification and unverified job
        unverifiedCompany = new Company();
        unverifiedCompany.setName("Stealth Startup Labs");
        unverifiedCompany.setDomain("stealthstartup.io");
        unverifiedCompany.setWebsite("https://stealthstartup.io");
        unverifiedCompany = companyRepository.save(unverifiedCompany);

        CompanyVerification cvPending = new CompanyVerification();
        cvPending.setCompany(unverifiedCompany);
        cvPending.setStatus(VerificationStatus.UNDER_REVIEW);
        cvPending.setEmailVerified(false);
        cvPending.setDomainMatched(false);
        cvPending.setWebsiteVerified(false);
        cvPending.setRiskScore(45);
        cvPending.setRiskReasons("Domain ownership documentation pending verification");
        companyVerificationRepository.save(cvPending);

        unverifiedJob = new JobPosting();
        unverifiedJob.setCompanyId(unverifiedCompany.getId());
        unverifiedJob.setUserId(recruiterUser.getId()); // Recruiter is not a member of stealth startup
        unverifiedJob.setPostedBy("unaffiliated@example.com");
        unverifiedJob.setTitle("Junior Developer");
        unverifiedJob.setDescription("Exciting opportunity at a stealth startup.");
        unverifiedJob.setLocation("Bangalore");
        unverifiedJob.setStatus("ACTIVE");
        unverifiedJob.setApprovalStatus("APPROVED");
        unverifiedJob.setPublishedAt(LocalDateTime.now().minusDays(1));
        unverifiedJob = jobPostingRepository.save(unverifiedJob);
    }

    @Test
    @DisplayName("Verified employer returns authoritative verification evidence and safe recruiter DTO")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testVerifiedJobDetailsReturnsAuthoritativeEvidence() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + verifiedJob.getId())
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(verifiedJob.getId()))
                .andExpect(jsonPath("$.data.isCompanyVerified").value(true))
                .andExpect(jsonPath("$.data.trustBadgeLabel").value("Verified Employer & Authenticity Confirmed"))
                .andExpect(jsonPath("$.data.employerVerificationStatus").value("VERIFIED"))
                .andExpect(jsonPath("$.data.recruiter.name").value("Sarah Jenkins"))
                .andExpect(jsonPath("$.data.recruiter.isAuthorized").value(true))
                .andExpect(jsonPath("$.data.recruiter.authorizationStatus").value("AUTHORIZED"))
                .andExpect(jsonPath("$.data.verificationEvidence.employerVerification.status").value("VERIFIED"))
                .andExpect(jsonPath("$.data.verificationEvidence.employerVerification.emailDomainVerified").value(true))
                .andExpect(jsonPath("$.data.verificationEvidence.employerVerification.businessWebsiteVerified").value(true))
                .andExpect(jsonPath("$.data.verificationEvidence.recruiterAuthorization.authorizationStatus").value("AUTHORIZED"))
                .andExpect(jsonPath("$.data.verificationEvidence.recruiterAuthorization.isAuthorized").value(true))
                .andExpect(jsonPath("$.data.verificationEvidence.jobAuthenticity.authenticityStatus").value("AUTHENTICITY_CONFIRMED"))
                // Candidate Privacy Protection: internal risk and tokens must NOT be present
                .andExpect(jsonPath("$.data.verificationEvidence.riskScore").doesNotExist())
                .andExpect(jsonPath("$.data.verificationEvidence.riskReasons").doesNotExist())
                .andExpect(jsonPath("$.data.verificationEvidence.emailVerificationToken").doesNotExist())
                .andExpect(jsonPath("$.data.verificationEvidence.employerVerification.riskScore").doesNotExist());
    }

    @Test
    @DisplayName("Unverified/Pending employer returns pending status without false verification claims")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testPendingEmployerReturnsHonestPendingStatus() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + unverifiedJob.getId())
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(unverifiedJob.getId()))
                .andExpect(jsonPath("$.data.isCompanyVerified").value(false))
                .andExpect(jsonPath("$.data.trustBadgeLabel").value("Verification Pending"))
                .andExpect(jsonPath("$.data.employerVerificationStatus").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.verificationEvidence.employerVerification.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.data.verificationEvidence.employerVerification.emailDomainVerified").value(false))
                // Unaffiliated recruiter should not be marked as authorized for this company
                .andExpect(jsonPath("$.data.recruiter.isAuthorized").value(false));
    }

    @Test
    @DisplayName("Dedicated endpoint GET /api/v1/jobs/{id}/verification-evidence returns structured evidence")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testDedicatedVerificationEvidenceEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/" + verifiedJob.getId() + "/verification-evidence")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jobId").value(verifiedJob.getId()))
                .andExpect(jsonPath("$.data.companyId").value(verifiedCompany.getId()))
                .andExpect(jsonPath("$.data.employerVerification.status").value("VERIFIED"))
                .andExpect(jsonPath("$.data.employerVerification.badgeText").value("Verified Employer"))
                .andExpect(jsonPath("$.data.employerVerification.limitations").exists())
                .andExpect(jsonPath("$.data.recruiterAuthorization.isAuthorized").value(true))
                .andExpect(jsonPath("$.data.recruiterAuthorization.authorizationStatus").value("AUTHORIZED"))
                .andExpect(jsonPath("$.data.jobAuthenticity.isAuthenticityConfirmed").value(true))
                .andExpect(jsonPath("$.data.jobAuthenticity.authenticityStatus").value("AUTHENTICITY_CONFIRMED"));
    }

    @Test
    @DisplayName("Invalid or non-existent job ID returns 404")
    @WithMockUser(username = "candidate@example.com", roles = {"USER"})
    void testNonExistentJobReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/jobs/99999999/verification-evidence")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }
}
