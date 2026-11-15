package com.hyrrapp.modules.jobs.responsiveness;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.responsiveness.dto.CreateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.dto.RecruiterResponseCommitmentDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.UpdateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponseCommitmentRepository;
import com.hyrrapp.modules.jobs.responsiveness.service.impl.RecruiterResponseCommitmentServiceImpl;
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

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecruiterResponseCommitmentServiceTest {

    @Mock
    private RecruiterResponseCommitmentRepository commitmentRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @InjectMocks
    private RecruiterResponseCommitmentServiceImpl commitmentService;

    private User recruiterUser;
    private Company sampleCompany;
    private JobPosting sampleJob;
    private final String recruiterEmail = "recruiter@acme.com";

    @BeforeEach
    void setUp() {
        recruiterUser = User.builder()
                .id(10L)
                .email(recruiterEmail)
                .role(Role.RECRUITER)
                .build();

        sampleCompany = Company.builder()
                .id(100L)
                .name("Acme Corp")
                .build();

        sampleJob = JobPosting.builder()
                .id(200L)
                .companyId(100L)
                .title("Software Engineer")
                .build();
    }

    @Test
    @DisplayName("Create commitment: Valid job-specific commitment succeeds")
    void createCommitment_validJobCommitment_succeeds() {
        when(userRepository.findByEmail(recruiterEmail)).thenReturn(Optional.of(recruiterUser));
        when(jobPostingRepository.findById(200L)).thenReturn(Optional.of(sampleJob));
        when(commitmentRepository.save(any(RecruiterResponseCommitment.class)))
                .thenAnswer(invocation -> {
                    RecruiterResponseCommitment saved = invocation.getArgument(0);
                    saved.setId(1L);
                    saved.setCreatedAt(LocalDateTime.now());
                    saved.setUpdatedAt(LocalDateTime.now());
                    return saved;
                });

        CreateCommitmentRequest request = CreateCommitmentRequest.builder()
                .companyId(100L)
                .jobId(200L)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(3)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .candidateExplanation("Initial review within 3 business days")
                .build();

        RecruiterResponseCommitmentDto result = commitmentService.createCommitment(request, recruiterEmail);

        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals(100L, result.getCompanyId());
        assertEquals(200L, result.getJobId());
        assertEquals(CommitmentScope.JOB, result.getScope());
        assertEquals(3, result.getExpectedDurationValue());
        assertEquals(CommitmentDurationUnit.BUSINESS_DAYS, result.getExpectedDurationUnit());
        assertEquals(CommitmentLifecycleStatus.DRAFT, result.getStatus());
    }

    @Test
    @DisplayName("Create commitment: Non-positive duration throws BadRequestException")
    void createCommitment_nonPositiveDuration_throwsBadRequest() {
        when(userRepository.findByEmail(recruiterEmail)).thenReturn(Optional.of(recruiterUser));

        CreateCommitmentRequest request = CreateCommitmentRequest.builder()
                .companyId(100L)
                .jobId(200L)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(0)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .build();

        assertThrows(BadRequestException.class, () -> commitmentService.createCommitment(request, recruiterEmail));
    }

    @Test
    @DisplayName("Create commitment: JOB scope without jobId throws BadRequestException")
    void createCommitment_jobScopeWithoutJobId_throwsBadRequest() {
        when(userRepository.findByEmail(recruiterEmail)).thenReturn(Optional.of(recruiterUser));

        CreateCommitmentRequest request = CreateCommitmentRequest.builder()
                .companyId(100L)
                .jobId(null)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(3)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .build();

        assertThrows(BadRequestException.class, () -> commitmentService.createCommitment(request, recruiterEmail));
    }

    @Test
    @DisplayName("Create commitment: COMPANY scope with jobId throws BadRequestException")
    void createCommitment_companyScopeWithJobId_throwsBadRequest() {
        when(userRepository.findByEmail(recruiterEmail)).thenReturn(Optional.of(recruiterUser));

        CreateCommitmentRequest request = CreateCommitmentRequest.builder()
                .companyId(100L)
                .jobId(200L)
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(5)
                .expectedDurationUnit(CommitmentDurationUnit.CALENDAR_DAYS)
                .build();

        assertThrows(BadRequestException.class, () -> commitmentService.createCommitment(request, recruiterEmail));
    }

    @Test
    @DisplayName("Create commitment: Candidate role or unpermitted user throws UnauthorizedException")
    void createCommitment_unauthorizedRecruiter_throwsUnauthorized() {
        User candidateUser = User.builder()
                .id(20L)
                .email("candidate@example.com")
                .role(Role.USER)
                .build();
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));

        CreateCommitmentRequest request = CreateCommitmentRequest.builder()
                .companyId(100L)
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(5)
                .expectedDurationUnit(CommitmentDurationUnit.CALENDAR_DAYS)
                .build();

        assertThrows(UnauthorizedException.class, () -> commitmentService.createCommitment(request, "candidate@example.com"));
    }

    @Test
    @DisplayName("Lifecycle transition: withdraw commitment succeeds")
    void withdrawCommitment_succeeds() {
        RecruiterResponseCommitment commitment = RecruiterResponseCommitment.builder()
                .id(1L)
                .companyId(100L)
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(4)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .build();

        when(userRepository.findByEmail(recruiterEmail)).thenReturn(Optional.of(recruiterUser));
        when(commitmentRepository.findById(1L)).thenReturn(Optional.of(commitment));
        when(commitmentRepository.save(any(RecruiterResponseCommitment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RecruiterResponseCommitmentDto result = commitmentService.withdrawCommitment(1L, recruiterEmail);

        assertNotNull(result);
        assertEquals(CommitmentLifecycleStatus.WITHDRAWN, result.getStatus());
    }

    @Test
    @DisplayName("Precedence resolution: Job-specific commitment overrides company-wide commitment")
    void resolveEffectiveCommitmentEntity_jobSpecificOverridesCompanyWide() {
        RecruiterResponseCommitment jobCommitment = RecruiterResponseCommitment.builder()
                .id(2L)
                .companyId(100L)
                .jobId(200L)
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(2)
                .expectedDurationUnit(CommitmentDurationUnit.BUSINESS_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .build();

        when(commitmentRepository.findFirstActiveByJobId(eq(200L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(jobCommitment));

        Optional<RecruiterResponseCommitment> resolved = commitmentService.resolveEffectiveCommitmentEntity(200L, 100L);

        assertTrue(resolved.isPresent());
        assertEquals(2L, resolved.get().getId());
        assertEquals(CommitmentScope.JOB, resolved.get().getScope());
        assertEquals(2, resolved.get().getExpectedDurationValue());
        verify(commitmentRepository, never()).findFirstActiveByCompanyId(anyLong(), any());
    }

    @Test
    @DisplayName("Precedence resolution: Falls back to company-wide commitment when no job-specific commitment exists")
    void resolveEffectiveCommitmentEntity_fallsBackToCompanyWide() {
        RecruiterResponseCommitment companyCommitment = RecruiterResponseCommitment.builder()
                .id(1L)
                .companyId(100L)
                .scope(CommitmentScope.COMPANY)
                .expectedDurationValue(5)
                .expectedDurationUnit(CommitmentDurationUnit.CALENDAR_DAYS)
                .status(CommitmentLifecycleStatus.ACTIVE)
                .build();

        when(commitmentRepository.findFirstActiveByJobId(eq(200L), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
        when(commitmentRepository.findFirstActiveByCompanyId(eq(100L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(companyCommitment));

        Optional<RecruiterResponseCommitment> resolved = commitmentService.resolveEffectiveCommitmentEntity(200L, 100L);

        assertTrue(resolved.isPresent());
        assertEquals(1L, resolved.get().getId());
        assertEquals(CommitmentScope.COMPANY, resolved.get().getScope());
        assertEquals(5, resolved.get().getExpectedDurationValue());
    }
}
