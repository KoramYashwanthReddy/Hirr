package com.hyrrapp.modules.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.EmploymentType;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.service.JobApplicationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateProfileDto;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.evaluation.dto.ScorecardRequest;
import com.hyrrapp.modules.evaluation.service.ScorecardService;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.dto.profile.FullProfileResponse;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.repository.UserProfileJsonStore;
import com.hyrrapp.modules.user.service.ProfileService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MODULE 41 — AUTHENTICATION, AUTHORIZATION, CANDIDATE PRIVACY & TENANT ISOLATION
 * Automated Verification Test Suite.
 */
@SpringBootTest
@ActiveProfiles("test")
public class Module41AuthenticationAndAuthorizationTest {

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CustomUserDetailsService customUserDetailsService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobApplicationService jobApplicationService;

    @Autowired
    private CandidateProfileService candidateProfileService;

    @Autowired
    private ProfileService profileService;

    @Autowired
    private UserProfileJsonStore userProfileRepository;

    @Autowired
    private CandidateResumeService candidateResumeService;

    @Autowired
    private UserDocumentRepository userDocumentRepository;

    @Autowired
    private com.hyrrapp.modules.evaluation.controller.ScorecardController scorecardController;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User candidateA;
    private User candidateB;
    private User recruiterCompany1;
    private User recruiterCompany2;
    private Company company1;
    private Company company2;
    private JobPosting job1;
    private JobPosting job2;
    private JobApplication appCandidateAJob1;
    private JobApplication appCandidateBJob2;

    @BeforeEach
    public void setUp() {
        long ts = System.currentTimeMillis();

        company1 = companyRepository.save(Company.builder()
                .name("Acme Corp " + ts)
                .domain("acme-" + ts + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .deleted(false)
                .build());

        company2 = companyRepository.save(Company.builder()
                .name("Beta Global " + ts)
                .domain("beta-" + ts + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .deleted(false)
                .build());

        candidateA = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Applicant")
                .email("alice." + ts + "@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .role(Role.USER)
                .active(true)
                .status("ACTIVE")
                .build());

        candidateB = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Builder")
                .email("bob." + ts + "@example.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .role(Role.USER)
                .active(true)
                .status("ACTIVE")
                .build());

        recruiterCompany1 = userRepository.save(User.builder()
                .firstName("Rachel")
                .lastName("Recruiter")
                .email("rachel." + ts + "@acme.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .role(Role.RECRUITER)
                .active(true)
                .status("ACTIVE")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterCompany1)
                .company(company1)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        recruiterCompany2 = userRepository.save(User.builder()
                .firstName("Brian")
                .lastName("BetaRecruiter")
                .email("brian." + ts + "@beta.com")
                .password(passwordEncoder.encode("SecurePass123!"))
                .role(Role.RECRUITER)
                .active(true)
                .status("ACTIVE")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .user(recruiterCompany2)
                .company(company2)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        job1 = jobPostingRepository.save(JobPosting.builder()
                .title("Software Engineer")
                .company(company1.getName())
                .companyId(company1.getId())
                .location("Remote")
                .status("ACTIVE")
                .build());

        job2 = jobPostingRepository.save(JobPosting.builder()
                .title("Product Manager")
                .company(company2.getName())
                .companyId(company2.getId())
                .location("New York")
                .status("ACTIVE")
                .build());

        appCandidateAJob1 = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateA)
                .userId(candidateA.getId())
                .assignedRecruiterId(recruiterCompany1.getId())
                .jobId(job1.getId())
                .companyId(company1.getId())
                .jobTitle(job1.getTitle())
                .companyName(company1.getName())
                .status(ApplicationStatus.APPLIED)
                .notes("[Rachel]: Candidate looks strong in Java and algorithms")
                .candidateTags("High Priority, Strong Backend")
                .appliedDate(LocalDate.now())
                .employmentType(EmploymentType.FULL_TIME)
                .build());

        appCandidateBJob2 = jobApplicationRepository.save(JobApplication.builder()
                .user(candidateB)
                .userId(candidateB.getId())
                .assignedRecruiterId(recruiterCompany2.getId())
                .jobId(job2.getId())
                .companyId(company2.getId())
                .jobTitle(job2.getTitle())
                .companyName(company2.getName())
                .status(ApplicationStatus.APPLIED)
                .notes("[Brian]: Needs phone screen")
                .candidateTags("PM")
                .appliedDate(LocalDate.now())
                .employmentType(EmploymentType.FULL_TIME)
                .build());
    }

    @AfterEach
    public void tearDown() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    // =========================================================================
    // 1. AUTHENTICATION & ACCOUNT STATUS ENFORCEMENT
    // =========================================================================

    @Test
    @DisplayName("SEC-01: Valid user generates authentic JWT token with proper claims")
    public void testValidUserTokenGenerationAndValidation() {
        UserPrincipal principal = UserPrincipal.create(candidateA);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        assertThat(token).isNotBlank();
        assertThat(jwtTokenProvider.validateToken(token)).isTrue();
        assertThat(jwtTokenProvider.validateUserToken(token)).isTrue();
        assertThat(jwtTokenProvider.getUsernameFromToken(token)).isEqualTo(candidateA.getEmail());
    }

    @Test
    @DisplayName("SEC-02: Cryptographically tampered JWT token is rejected")
    public void testTamperedTokenRejection() {
        UserPrincipal principal = UserPrincipal.create(candidateA);
        String token = jwtTokenProvider.generateTokenFromUserDetails(principal);

        String tampered = token.substring(0, token.length() - 4) + "abcd";
        assertThat(jwtTokenProvider.validateToken(tampered)).isFalse();
    }

    @Test
    @DisplayName("SEC-03: Service token presented on user endpoint is rejected by validateUserToken")
    public void testServiceTokenRejectedOnUserEndpoint() {
        String serviceToken = jwtTokenProvider.generateServiceToken("auth-service", "hyrrapp-api", List.of("READ"), 60000);
        assertThat(jwtTokenProvider.validateToken(serviceToken)).isTrue();
        assertThat(jwtTokenProvider.validateUserToken(serviceToken)).isFalse();
    }

    @Test
    @DisplayName("SEC-04: Inactive, soft-deleted, and expired accounts are rejected by UserPrincipal state checks")
    public void testAccountStatusEnforcementOnUserPrincipal() {
        // Disabled user
        candidateA.setActive(false);
        UserPrincipal disabledPrincipal = UserPrincipal.create(candidateA);
        assertThat(disabledPrincipal.isEnabled()).isFalse();

        // Soft-deleted user
        candidateA.setActive(true);
        candidateA.setDeleted(true);
        UserPrincipal deletedPrincipal = UserPrincipal.create(candidateA);
        assertThat(deletedPrincipal.isEnabled()).isFalse();

        // Expired account
        candidateA.setDeleted(false);
        candidateA.setAccountExpiryDate(LocalDate.now().minusDays(1));
        UserPrincipal expiredPrincipal = UserPrincipal.create(candidateA);
        assertThat(expiredPrincipal.isAccountNonExpired()).isFalse();
        assertThat(expiredPrincipal.isEnabled()).isFalse();

        // Locked account
        candidateA.setAccountExpiryDate(LocalDate.now().plusMonths(6));
        candidateA.setStatus("LOCKED");
        UserPrincipal lockedPrincipal = UserPrincipal.create(candidateA);
        assertThat(lockedPrincipal.isAccountNonLocked()).isFalse();
    }

    @Test
    @DisplayName("SEC-05: CustomUserDetailsService loads memberships and authorities accurately")
    public void testCustomUserDetailsServiceAuthorities() {
        UserDetails details = customUserDetailsService.loadUserByUsername(recruiterCompany1.getEmail());
        assertThat(details).isNotNull();
        assertThat(details.getAuthorities()).anyMatch(a -> a.getAuthority().equals("ROLE_RECRUITER"));
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.isAccountNonLocked()).isTrue();
        assertThat(details.isAccountNonExpired()).isTrue();
    }

    // =========================================================================
    // 2. OBJECT-LEVEL AUTHORIZATION (ANTI-IDOR) ON CANDIDATE APPLICATIONS
    // =========================================================================

    @Test
    @DisplayName("SEC-06: Candidate B cannot retrieve Candidate A's job application (IDOR prevention)")
    public void testCandidateCannotAccessOtherCandidateApplication() {
        // Candidate A can view their own application
        JobApplicationResponse response = jobApplicationService.getMyApplicationById(
                appCandidateAJob1.getId(), candidateA.getEmail());
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(appCandidateAJob1.getId());

        // Candidate B attempting to view Candidate A's application must receive ResourceNotFoundException (no leakage)
        assertThatThrownBy(() -> jobApplicationService.getMyApplicationById(
                appCandidateAJob1.getId(), candidateB.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("SEC-07: Candidate B cannot withdraw Candidate A's job application")
    public void testCandidateCannotWithdrawOtherCandidateApplication() {
        assertThatThrownBy(() -> jobApplicationService.withdrawApplication(
                appCandidateAJob1.getId(), null, candidateB.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("SEC-08: Candidate B cannot delete or update Candidate A's job application")
    public void testCandidateCannotDeleteOtherCandidateApplication() {
        assertThatThrownBy(() -> jobApplicationService.deleteMyApplication(
                appCandidateAJob1.getId(), candidateB.getEmail()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // =========================================================================
    // 3. CANDIDATE RESUME ACCESS AUTHORIZATION (ANTI-IDOR)
    // =========================================================================

    @Test
    @DisplayName("SEC-09: Candidate B cannot download Candidate A's resume via personal resume download")
    public void testCandidateCannotDownloadOtherCandidateResume() {
        UserDocument docA = userDocumentRepository.save(UserDocument.builder()
                .user(candidateA)
                .category("RESUME")
                .originalFilename("alice_resume.pdf")
                .fileSize(1024L)
                .mimeType("application/pdf")
                .active(true)
                .storageReference("test-ref-alice")
                .build());

        UserPrincipal principalB = UserPrincipal.create(candidateB);

        assertThatThrownBy(() -> candidateResumeService.downloadResume(principalB, docA.getId()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You do not have permission to download this resume");
    }

    // =========================================================================
    // 4. CROSS-TENANT COMPANY ISOLATION (ANTI-IDOR)
    // =========================================================================

    @Test
    @DisplayName("SEC-10: Recruiter from Company 2 cannot view applications submitted to Company 1")
    public void testRecruiterCrossTenantApplicationAccessBlocked() {
        // Recruiter from Company 1 can access Candidate A's application for Company 1
        JobApplicationResponse response = jobApplicationService.getRecruiterApplicationById(
                appCandidateAJob1.getId(), recruiterCompany1.getEmail());
        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(appCandidateAJob1.getId());

        // Recruiter from Company 2 attempting to view Company 1's application is blocked by UnauthorizedException
        assertThatThrownBy(() -> jobApplicationService.getRecruiterApplicationById(
                appCandidateAJob1.getId(), recruiterCompany2.getEmail()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("no active membership");
    }

    @Test
    @DisplayName("SEC-11: Recruiter from Company 2 cannot download application resume for Company 1")
    public void testRecruiterCrossTenantResumeDownloadBlocked() {
        UserDocument docA = userDocumentRepository.save(UserDocument.builder()
                .user(candidateA)
                .category("RESUME")
                .originalFilename("alice_resume.pdf")
                .fileSize(1024L)
                .mimeType("application/pdf")
                .active(true)
                .storageReference("test-ref-alice")
                .build());

        appCandidateAJob1.setResumeDocumentId(docA.getId());
        jobApplicationRepository.save(appCandidateAJob1);

        UserPrincipal recruiter2Principal = UserPrincipal.create(recruiterCompany2);

        // Recruiter from Company 2 attempting to download Company 1's application resume is rejected
        assertThatThrownBy(() -> candidateResumeService.downloadApplicationResume(
                recruiter2Principal, appCandidateAJob1.getId(), docA.getId()))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("no active membership");
    }

    @Test
    @DisplayName("SEC-12: Recruiter from Company 1 cannot access or create scorecards for Company 2")
    public void testRecruiterCrossTenantScorecardAccessBlocked() {
        UserPrincipal recruiter1Principal = UserPrincipal.create(recruiterCompany1);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        recruiter1Principal, null, recruiter1Principal.getAuthorities())
        );

        ScorecardRequest req = ScorecardRequest.builder()
                .title("Technical Interview Evaluation")
                .roundType(InterviewRoundType.TECHNICAL)
                .jobId(job2.getId())
                .criteria(List.of())
                .build();

        // Recruiter from Company 1 attempting to manage Company 2 scorecards is forbidden
        assertThatThrownBy(() -> scorecardController.createScorecard(recruiter1Principal, company2.getId(), req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Caller does not belong to target company");
    }

    @Test
    @DisplayName("SEC-13: Candidate is blocked from accessing scorecards")
    public void testCandidateBlockedFromScorecards() {
        UserPrincipal candidatePrincipal = UserPrincipal.create(candidateA);
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        candidatePrincipal, null, candidatePrincipal.getAuthorities())
        );

        ScorecardRequest req = ScorecardRequest.builder()
                .title("Candidate Unauthorized Evaluation")
                .roundType(InterviewRoundType.TECHNICAL)
                .jobId(job1.getId())
                .criteria(List.of())
                .build();

        assertThatThrownBy(() -> scorecardController.createScorecard(candidatePrincipal, company1.getId(), req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You do not have the required role");
    }

    // =========================================================================
    // 5. CANDIDATE PRIVACY & RECRUITER DATA REDACTION
    // =========================================================================

    @Test
    @DisplayName("SEC-14: Recruiter internal notes and candidate tags are stripped from candidate application view")
    public void testRecruiterInternalNotesStrippedForCandidate() {
        // Direct entity has recruiter notes
        assertThat(appCandidateAJob1.getNotes()).contains("Rachel");
        assertThat(appCandidateAJob1.getCandidateTags()).contains("High Priority");

        // When Candidate A queries their own application:
        JobApplicationResponse candidateView = jobApplicationService.getMyApplicationById(
                appCandidateAJob1.getId(), candidateA.getEmail());

        // Internal notes, tags, and AI evaluation metrics must be completely null for candidate
        assertThat(candidateView.getNotes()).isNull();
        assertThat(candidateView.getCandidateTags()).isNull();
        assertThat(candidateView.getAiFitScore()).isNull();
        assertThat(candidateView.getAiFitLabel()).isNull();
        assertThat(candidateView.getScreeningScore()).isNull();
        assertThat(candidateView.getScreeningRecommendation()).isNull();

        // But public/safe candidate details are preserved
        assertThat(candidateView.getCompanyName()).isEqualTo(company1.getName());
        assertThat(candidateView.getJobTitle()).isEqualTo(job1.getTitle());
        assertThat(candidateView.getStatus()).isEqualTo(ApplicationStatus.APPLIED);
    }

    @Test
    @DisplayName("SEC-15: Public profile view masks candidate private contact details (phone, email)")
    public void testPublicProfileRedactsCandidatePII() {
        userProfileRepository.save(UserProfile.builder()
                .user(candidateA)
                .firstName(candidateA.getFirstName())
                .lastName(candidateA.getLastName())
                .currentStatus(com.hyrrapp.modules.user.entity.UserStatus.WORKING_PROFESSIONAL)
                .phone("+91 9876543210")
                .city("Bangalore")
                .state("Karnataka")
                .country("India")
                .aboutSummary("Experienced software engineer")
                .build());

        // Unauthenticated or third-party candidate viewer
        UserPrincipal viewerPrincipal = UserPrincipal.create(candidateB);
        FullProfileResponse response = profileService.getFullProfileByUserId(candidateA.getId(), viewerPrincipal);

        assertThat(response).isNotNull();
        // Phone and email must be masked/null for third party
        assertThat(response.getEmail()).isNull();
        assertThat(response.getPhone()).isNull();
    }
}
