package com.hyrrapp.modules.application.controller;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.jobs.form.store.FormJsonStore;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RecruiterRouteAuthorizationIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private JobApplicationRepository jobApplicationRepository;
    @Autowired private InterviewRepository interviewRepository;
    @Autowired private FormJsonStore jobFormRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private MockMvc mockMvc;
    private Company companyA;
    private Company companyB;
    private User recruiterA;
    private User candidate;
    private JobPosting jobA;
    private JobPosting jobB;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyA = saveCompany("WS110 Shared Company", "ws110-a.example");
        companyB = saveCompany("WS110 Shared Company", "ws110-b.example");
        recruiterA = saveUser("ws110-recruiter-a@example.com", Role.RECRUITER);
        candidate = saveUser("ws110-candidate@example.com", Role.USER);
        companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterA).company(companyA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());

        jobA = saveJob(companyA, "WS110 Company A Secret Job");
        jobB = saveJob(companyB, "WS110 Company B Secret Job");
    }

    @Test
    void recruiterJobsAndDashboardAreScopedToAuthorizedCompany() throws Exception {
        saveApplication(companyB, jobB, "Company B applicant");
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/jobs")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WS110 Company A Secret Job")))
                .andExpect(content().string(not(containsString("WS110 Company B Secret Job"))));

        mockMvc.perform(get("/api/recruiter/dashboard")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalJobs").value(1))
                .andExpect(jsonPath("$.data.activeJobs").value(1))
                .andExpect(jsonPath("$.data.totalApplications").value(0));
    }

    @Test
    void recruiterCannotListOrManageAnotherRecruitersAssignedJob() throws Exception {
        User recruiterB = saveUser("ws110-recruiter-b@example.com", Role.RECRUITER);
        companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterB).company(companyA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());
        jobA.setAssignedRecruiterId(recruiterB.getId());
        jobPostingRepository.saveAndFlush(jobA);
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/jobs")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(jobA.getTitle()))));

        mockMvc.perform(get("/api/recruiter/jobs")
                        .param("assignedRecruiterId", recruiterB.getId().toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/recruiter/jobs/{id}", jobA.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/recruiter/jobs/{id}/pause", jobA.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf()))
                .andExpect(status().isNotFound());

        org.assertj.core.api.Assertions.assertThat(jobPostingRepository.findById(jobA.getId()).orElseThrow().getStatus())
                .isEqualTo("ACTIVE");
    }

    @Test
    void recruiterCandidateDetailsOnlyShowApplicationsFromAuthorizedCompany() throws Exception {
        JobApplication applicationA = saveApplication(companyA, jobA, "Company A application");
        JobApplication applicationB = saveApplication(companyB, jobB, "Company B application");

        mockMvc.perform(get("/api/recruiter/candidates/{id}", candidate.getId())
                        .header("Authorization", "Bearer " + token(recruiterA)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("APP-" + applicationA.getId())))
                .andExpect(content().string(not(containsString("APP-" + applicationB.getId()))));
    }

    @Test
    void sameCompanyNameDoesNotAuthorizeCrossCompanyApplicationOrInterview() throws Exception {
        JobApplication applicationB = saveApplication(companyB, jobB, "Cross Tenant Candidate Marker");
        Interview interview = interviewRepository.save(Interview.builder()
                .application(applicationB)
                .status(InterviewStatus.SCHEDULED)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .durationMinutes(60)
                .scheduledAt(java.time.LocalDateTime.now().plusDays(1))
                .build());
        String token = token(recruiterA);

        mockMvc.perform(get("/api/applications/{applicationId}/interviews", applicationB.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/interviews/{id}", interview.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/recruiter/tasks")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Cross Tenant Candidate Marker"))));
    }

    @Test
    void recruiterOnlyRoutesRejectAnonymousAndNonRecruiterActors() throws Exception {
        User nonRecruiter = saveUser("ws110-non-recruiter@example.com", Role.USER);

        mockMvc.perform(get("/api/recruiter/jobs"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/recruiter/dashboard")
                        .header("Authorization", "Bearer " + token(nonRecruiter)))
                .andExpect(status().isForbidden());
    }

    @Test
    void dynamicFormRoutesRequireCompanyMembershipAndRejectCrossTenantFormIds() throws Exception {
        FormSnapshot formA = saveForm(companyA, jobA, "Company A form");
        FormSnapshot formB = saveForm(companyB, jobB, "Company B form");
        String token = token(recruiterA);

        mockMvc.perform(get("/api/company/{companyId}/forms/{formId}", companyA.getId(), formA.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/company/{companyId}/forms/{formId}", companyB.getId(), formB.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/company/{companyId}/forms", companyB.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Injected form\",\"isTemplate\":false}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/company/{companyId}/jobs/{jobId}/form", companyB.getId(), jobB.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void recruiterTaskCannotBindAnApplicationOrJobFromAnotherCompany() throws Exception {
        JobApplication applicationB = saveApplication(companyB, jobB, "Company B applicant");

        mockMvc.perform(post("/api/recruiter/tasks")
                        .header("Authorization", "Bearer " + token(recruiterA))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Cross tenant task\",\"jobId\":" + jobB.getId()
                                + ",\"applicationId\":" + applicationB.getId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void companyJobDeleteChecksBothMembershipAndPersistedJobOwnership() throws Exception {
        User owner = saveUser("ws110-owner@example.com", Role.COMPANY_OWNER);
        companyMemberRepository.save(CompanyMember.builder()
                .user(owner).company(companyA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());
        String token = token(owner);

        mockMvc.perform(delete("/api/company/{companyId}/jobs/{jobId}", companyA.getId(), jobB.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf()))
                .andExpect(status().is4xxClientError());

        org.assertj.core.api.Assertions.assertThat(jobPostingRepository.findById(jobB.getId())).isPresent();

        mockMvc.perform(delete("/api/company/{companyId}/jobs/{jobId}", companyA.getId(), jobA.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf()))
                .andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(jobPostingRepository.findById(jobA.getId())).isEmpty();
    }

    @Test
    void companyJobLifecyclePauseAndStatusCheckPersistedJobOwnership() throws Exception {
        String token = token(recruiterA);

        // Foreign job pause via own company path returns 404 and preserves foreign state
        mockMvc.perform(post("/api/company/{companyId}/jobs/{jobId}/pause", companyA.getId(), jobB.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf()))
                .andExpect(status().is4xxClientError());

        org.assertj.core.api.Assertions.assertThat(jobPostingRepository.findById(jobB.getId()).orElseThrow().getStatus())
                .isEqualTo("ACTIVE");

        // Own company job pause succeeds and updates status
        mockMvc.perform(post("/api/company/{companyId}/jobs/{jobId}/pause", companyA.getId(), jobA.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf()))
                .andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(jobPostingRepository.findById(jobA.getId()).orElseThrow().getStatus())
                .isEqualTo("PAUSED");

        // Foreign job status patch via own company path returns 404 and preserves foreign state
        mockMvc.perform(patch("/api/company/{companyId}/jobs/{jobId}/status", companyA.getId(), jobB.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().is4xxClientError());

        org.assertj.core.api.Assertions.assertThat(jobPostingRepository.findById(jobB.getId()).orElseThrow().getStatus())
                .isEqualTo("ACTIVE");
    }

    @Test
    void recruiterSidebarStatsScopedToActiveCompany() throws Exception {
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/sidebar-stats")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.openJobs").value(1));
    }

    @Test
    void multiCompanyMembershipEnforcement() throws Exception {
        String tokenA = token(recruiterA);

        // Recruiter A (member of Company A only) cannot access Company B jobs
        mockMvc.perform(get("/api/company/{companyId}/jobs", companyB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // Create dual-membership recruiter
        User dualRecruiter = saveUser("ws110-dual-recruiter@example.com", Role.RECRUITER);
        companyMemberRepository.save(CompanyMember.builder()
                .user(dualRecruiter).company(companyA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .user(dualRecruiter).company(companyB).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());
        String dualToken = token(dualRecruiter);

        // Can access Company A jobs under Company A context
        mockMvc.perform(get("/api/company/{companyId}/jobs", companyA.getId())
                        .header("Authorization", "Bearer " + dualToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WS110 Company A Secret Job")));

        // Can access Company B jobs under Company B context
        mockMvc.perform(get("/api/company/{companyId}/jobs", companyB.getId())
                        .header("Authorization", "Bearer " + dualToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WS110 Company B Secret Job")));
    }

    private Company saveCompany(String name, String domain) {
        return companyRepository.save(Company.builder()
                .name(name).domain(domain).status("ACTIVE").verification("VERIFIED")
                .verificationStatus("APPROVED").deleted(false).build());
    }

    private User saveUser(String email, Role role) {
        return userRepository.save(User.builder()
                .name("WS110 User").firstName("WS110").lastName("User")
                .email(email).password(passwordEncoder.encode("Password123!"))
                .role(role).active(true).enabled(true).build());
    }

    private JobPosting saveJob(Company company, String title) {
        return jobPostingRepository.save(JobPosting.builder()
                .companyId(company.getId()).company(company.getName())
                .title(title).status("ACTIVE").build());
    }

    private JobApplication saveApplication(Company company, JobPosting job, String name) {
        candidate.setName(name);
        return jobApplicationRepository.save(JobApplication.builder()
                .user(candidate).companyId(company.getId()).jobId(job.getId())
                .assignedRecruiterId(company.getId().equals(companyA.getId()) ? recruiterA.getId() : null)
                .companyName(company.getName()).jobTitle(job.getTitle())
                .status(ApplicationStatus.APPLIED).build());
    }

    private FormSnapshot saveForm(Company company, JobPosting job, String name) {
        return jobFormRepository.save(FormSnapshot.builder()
                .companyId(company.getId()).jobId(job.getId()).name(name)
                .isTemplate(false).currentDraftVersion(1).build());
    }

    private String token(User user) {
        return jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));
    }
}
