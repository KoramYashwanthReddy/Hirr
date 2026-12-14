package com.hyrrapp.modules.application.controller;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.ApplicationStatusHistoryRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RecruiterApplicationAuthorizationIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyMemberRepository companyMemberRepository;
    @Autowired private JobPostingRepository jobPostingRepository;
    @Autowired private JobApplicationRepository jobApplicationRepository;
    @Autowired private ApplicationStatusHistoryRepository statusHistoryRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private MockMvc mockMvc;
    private Company companyA;
    private Company companyB;
    private User recruiterA;
    private User recruiterB;
    private User candidate;
    private JobPosting jobA;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyA = saveCompany("WS19 Company A", "ws19-a.example");
        companyB = saveCompany("WS19 Company B", "ws19-b.example");
        recruiterA = saveUser("ws19-recruiter-a@example.com", Role.RECRUITER);
        recruiterB = saveUser("ws19-recruiter-b@example.com", Role.RECRUITER);
        candidate = saveUser("ws19-candidate@example.com", Role.USER);
        User admin = saveUser("ws19-admin@example.com", Role.ADMIN);

        companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterA).company(companyA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());
        companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterB).company(companyB).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());

        jobA = jobPostingRepository.save(JobPosting.builder()
                .companyId(companyA.getId()).company(companyA.getName())
                .title("WS19 Backend Engineer").status("ACTIVE").build());
    }

    @Test
    void authorizedRecruiterCanReadAndUpdateCompanyOwnedManualApplication() throws Exception {
        JobApplication application = saveApplication(companyA.getId(), null, "Free-form title");
        application.setAssignedRecruiterId(recruiterA.getId());
        application = jobApplicationRepository.saveAndFlush(application);
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/recruiter/applications/{id}/status", application.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recruiter/applications/{id}/history", application.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertThat(jobApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.SCREENING);
    }

    @Test
    void authorizedRecruiterCanReadApplicationLinkedToCompanyJob() throws Exception {
        JobApplication application = saveApplication(companyA.getId(), jobA.getId(), "WS19 Company A");
        application.setAssignedRecruiterId(recruiterA.getId());
        application = jobApplicationRepository.saveAndFlush(application);

        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId())
                        .header("Authorization", "Bearer " + token(recruiterA)))
                .andExpect(status().isOk());
    }

    @Test
    void recruiterFromAnotherCompanyCannotReadOrUpdateApplication() throws Exception {
        JobApplication application = saveApplication(companyA.getId(), null, "Company A role");
        String token = token(recruiterB);

        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(patch("/api/recruiter/applications/{id}/status", application.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/api/recruiter/applications/{id}/history", application.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is4xxClientError());

        assertThat(jobApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void recruiterWithoutCompanyMembershipCannotReadOrUpdateApplication() throws Exception {
        User unassignedRecruiter = saveUser("ws19-recruiter-unassigned@example.com", Role.RECRUITER);
        JobApplication application = saveApplication(companyA.getId(), null, "Company A role");
        String token = token(unassignedRecruiter);

        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/recruiter/applications/{id}/status", application.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().isForbidden());

        assertThat(jobApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void nonexistentApplicationRetainsNotFoundBehavior() throws Exception {
        Long missingId = Long.MAX_VALUE;
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/applications/{id}", missingId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/recruiter/applications/{id}/status", missingId)
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void freeTextCompanyNameCannotAuthorizeUnownedManualApplication() throws Exception {
        JobApplication application = saveApplication(null, null, "WS19 Company A");
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/recruiter/applications/{id}/status", application.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/recruiter/applications/{id}/status", application.getId())
                        .queryParam("status", "SCREENING")
                        .header("Authorization", "Bearer " + token)
                        .with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(jobApplicationRepository.findById(application.getId()).orElseThrow().getStatus())
                .isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    void missingCompanyOnLinkedJobAndInconsistentCompanyAreDenied() throws Exception {
        JobPosting unownedJob = jobPostingRepository.save(JobPosting.builder()
                .company("Legacy company text").title("No owner").status("ACTIVE").build());
        JobApplication missingOwner = saveApplication(null, unownedJob.getId(), "No owner");
        JobApplication inconsistent = saveApplication(companyA.getId(), jobA.getId(), "Mismatch");
        inconsistent.setCompanyId(companyB.getId());
        inconsistent = jobApplicationRepository.save(inconsistent);
        String token = token(recruiterA);

        mockMvc.perform(get("/api/recruiter/applications/{id}", missingOwner.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/recruiter/applications/{id}/status", inconsistent.getId())
                        .header("Authorization", "Bearer " + token)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SCREENING\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonRecruiterAndUnauthenticatedRequestsAreRejected() throws Exception {
        JobApplication application = saveApplication(companyA.getId(), null, "Company A role");

        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/recruiter/applications/{id}", application.getId())
                        .header("Authorization", "Bearer " + token(candidate)))
                .andExpect(status().isForbidden());
    }

    @Test
    void explicitAdminApplicationsRouteRetainsAccessToUnownedManualRecord() throws Exception {
        JobApplication application = saveApplication(null, null, "Imported manual record");

        mockMvc.perform(get("/api/admin/applications")
                        .header("Authorization", "Bearer " + token(saveUser("ws19-admin-route@example.com", Role.ADMIN))))
                .andExpect(status().isOk());

        assertThat(jobApplicationRepository.findById(application.getId())).isPresent();
    }

    private Company saveCompany(String name, String domain) {
        return companyRepository.save(Company.builder()
                .name(name).domain(domain).status("ACTIVE").verification("VERIFIED")
                .verificationStatus("APPROVED").deleted(false).build());
    }

    private User saveUser(String email, Role role) {
        return userRepository.save(User.builder()
                .name("WS19 User").firstName("WS19").lastName("User")
                .email(email).password(passwordEncoder.encode("Password123!"))
                .role(role).active(true).enabled(true).build());
    }

    private JobApplication saveApplication(Long companyId, Long jobId, String companyName) {
        return jobApplicationRepository.save(JobApplication.builder()
                .user(candidate).companyId(companyId).jobId(jobId)
                .companyName(companyName).jobTitle("WS19 Role")
                .status(ApplicationStatus.APPLIED).build());
    }

    private String token(User user) {
        return jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(user));
    }
}
