package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.controller.JobManagementController;
import com.hyrrapp.modules.jobs.dto.*;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.form.dto.*;
import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.modules.jobs.form.store.FormJsonStore;
import com.hyrrapp.modules.jobs.form.store.FormVersionJsonStore;
import com.hyrrapp.modules.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 19: Structured Job Content, Compensation, Screening Questions & Requirements Integration Suite")
public class JobStructuredContentAndScreeningIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobPostingQuotaRepository jobPostingQuotaRepository;

    @Mock
    private EntitlementService entitlementService;

    @Mock
    private CacheInvalidationService cacheInvalidationService;

    @Mock
    private TransactionalOutboxService transactionalOutboxService;

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private DynamicJobFormService dynamicJobFormService;

    @Mock
    private FormJsonStore jobFormRepository;

    @Mock
    private FormVersionJsonStore jobFormVersionRepository;

    private JobManagementServiceImpl jobManagementService;
    private JobManagementController jobManagementController;

    private User testRecruiter;
    private User testIndividualPoster;
    private Company testCompany;
    private JobPosting sampleJob;

    @BeforeEach
    void setUp() {
        @SuppressWarnings("unchecked")
        ObjectProvider<TransactionalOutboxService> outboxProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<CacheInvalidationService> cacheProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<SuperAdminAuditLogService> auditLogProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<FormJsonStore> jobFormRepositoryProvider = mock(ObjectProvider.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<DynamicJobFormService> dynamicJobFormProvider = mock(ObjectProvider.class);

        when(outboxProvider.getIfAvailable()).thenReturn(transactionalOutboxService);
        when(cacheProvider.getIfAvailable()).thenReturn(cacheInvalidationService);
        when(auditLogProvider.getIfAvailable()).thenReturn(superAdminAuditLogService);
        when(dynamicJobFormProvider.getIfAvailable()).thenReturn(dynamicJobFormService);
        when(jobFormRepositoryProvider.getIfAvailable()).thenReturn(jobFormRepository);

        jobManagementService = new JobManagementServiceImpl(
                jobPostingRepository,
                companyRepository,
                jobApplicationRepository,
                companyAccessPolicyService,
                entitlementService,
                jobPostingQuotaRepository,
                outboxProvider,
                cacheProvider,
                auditLogProvider,
                jobFormRepositoryProvider,
                dynamicJobFormProvider
        );
        jobManagementService.setUserRepository(userRepository);

        jobManagementController = new JobManagementController(jobManagementService);

        testCompany = new Company();
        testCompany.setId(10L);
        testCompany.setName("Acme Corporation");

        testRecruiter = new User();
        testRecruiter.setId(101L);
        testRecruiter.setEmail("recruiter@acme.com");
        testRecruiter.setRole(Role.RECRUITER);

        testIndividualPoster = new User();
        testIndividualPoster.setId(202L);
        testIndividualPoster.setEmail("poster@independent.com");
        testIndividualPoster.setRole(Role.USER);

        sampleJob = new JobPosting();
        sampleJob.setId(500L);
        sampleJob.setTitle("Principal Software Architect");
        sampleJob.setDescription("Leading enterprise cloud platform architectures with high throughput and low latency.");
        sampleJob.setCompany("Acme Corporation");
        sampleJob.setCompanyId(10L);
        sampleJob.setPostedBy("recruiter@acme.com");
        sampleJob.setStatus("ACTIVE");
        sampleJob.setEmploymentType("FULL_TIME");
        sampleJob.setWorkMode("HYBRID");
        sampleJob.setLocation("Bengaluru, India");
        sampleJob.setCurrency("INR");
        sampleJob.setPayPeriod("ANNUAL");
        sampleJob.setCompensationType("RANGE");
        sampleJob.setSalaryMin(new BigDecimal("3500000.00"));
        sampleJob.setSalaryMax(new BigDecimal("5000000.00"));
        sampleJob.setIsSalaryDisclosed(true);
        sampleJob.setIsSalaryNegotiable(true);
        sampleJob.setRequiredSkills("Java, Spring Boot, PostgreSQL, Distributed Systems");
        sampleJob.setPreferredSkills("Docker, Kubernetes, Redis");
        sampleJob.setRequiredQualifications("B.Tech or equivalent in CS; 10+ years backend engineering");
        sampleJob.setPreferredQualifications("Cloud certification (AWS/GCP)");
        sampleJob.setMinExperienceYears(8);
        sampleJob.setMaxExperienceYears(15);
        sampleJob.setEducationRequirement("Bachelor's or Master's in Computer Science");
        sampleJob.setCertificationsRequirement("AWS Solutions Architect Professional or equivalent");
        sampleJob.setHasScreeningQuestions(false);
        sampleJob.setDynamicFormId(88L);
        sampleJob.setVersion(1L);

        when(userRepository.findByEmail("recruiter@acme.com")).thenReturn(Optional.of(testRecruiter));
        when(userRepository.findByEmail("poster@independent.com")).thenReturn(Optional.of(testIndividualPoster));
        when(companyRepository.findById(10L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.findById(500L)).thenReturn(Optional.of(sampleJob));
        when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(i -> i.getArgument(0));

        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                testRecruiter, null, Collections.emptyList());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    // =========================================================================
    // 1. Structured Content & Skills Validation
    // =========================================================================

    @Nested
    @DisplayName("1. Structured Content & Skills Validation")
    class StructuredContentAndSkillsTests {

        @Test
        @DisplayName("Validates skills deduplication and normalization")
        void testSkillsDeduplicationAndNormalization() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Staff Backend Engineer");
            req.setDescription("Staff engineer role driving core platform architecture and backend microservices.");
            req.setCompanyId(10L);
            req.setEmploymentType("FULL_TIME");
            req.setWorkMode("REMOTE");
            req.setLocation("Remote");
            req.setRequiredSkills("Java, Spring Boot, Java, spring boot, POSTGRESQL, postgresql; Redis\nKafka");
            req.setPreferredSkills("Docker, docker, Kubernetes");
            req.setMinExperienceYears(5);
            req.setMaxExperienceYears(10);

            when(entitlementService.canPostJob(anyLong(), anyInt())).thenReturn(true);
            when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(i -> {
                JobPosting j = (JobPosting) i.getArgument(0);
                j.setId(501L);
                return j;
            });

            JobResponse response = jobManagementService.createJob(req, "recruiter@acme.com", 101L);

            assertThat(response).isNotNull();
            assertThat(response.getRequiredSkills()).isEqualTo("Java, Spring Boot, POSTGRESQL, Redis, Kafka");
            assertThat(response.getPreferredSkills()).isEqualTo("Docker, Kubernetes");
        }

        @Test
        @DisplayName("Rejects publication if description is blank or missing")
        void testRejectsPublicationWithBlankDescription() {
            JobPosting incompleteJob = new JobPosting();
            incompleteJob.setId(601L);
            incompleteJob.setTitle("Job with missing description");
            incompleteJob.setDepartment("Engineering");
            incompleteJob.setLocation("Bengaluru, India");
            incompleteJob.setDescription("   ");
            incompleteJob.setStatus("DRAFT");
            incompleteJob.setCompany("Acme Corporation");
            incompleteJob.setCompanyId(10L);
            incompleteJob.setPostedBy("recruiter@acme.com");

            when(jobPostingRepository.findById(601L)).thenReturn(Optional.of(incompleteJob));

            assertThatThrownBy(() -> jobManagementService.publishJob(601L, "recruiter@acme.com", 101L, 10L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Job description is required");
        }

        @Test
        @DisplayName("Rejects excessive description length (> 4000 characters)")
        void testRejectsExcessiveDescriptionLength() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Lead Architect");
            req.setDescription("A".repeat(4001));
            req.setCompanyId(10L);

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Job description cannot exceed 4000 characters");
        }

        @Test
        @DisplayName("Rejects excessive responsibilities length (> 3000 characters)")
        void testRejectsExcessiveResponsibilitiesLength() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Lead Architect");
            req.setDescription("Valid description");
            req.setResponsibilities("R".repeat(3001));
            req.setCompanyId(10L);

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Job responsibilities cannot exceed 3000 characters");
        }

        @Test
        @DisplayName("Rejects contradictory experience range (minExperienceYears > maxExperienceYears)")
        void testContradictoryExperienceRange() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Senior Architect");
            req.setDescription("Architect role");
            req.setCompanyId(10L);
            req.setMinExperienceYears(10);
            req.setMaxExperienceYears(5);

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum experience cannot be greater than maximum experience");
        }

        @Test
        @DisplayName("Rejects negative experience values")
        void testNegativeExperienceValue() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Junior Developer");
            req.setDescription("Entry role");
            req.setCompanyId(10L);
            req.setMinExperienceYears(-1);

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum experience years cannot be negative");
        }
    }

    // =========================================================================
    // 2. Structured Compensation & Salary Transparency
    // =========================================================================

    @Nested
    @DisplayName("2. Structured Compensation & Salary Transparency")
    class CompensationAndTransparencyTests {

        @Test
        @DisplayName("Rejects negative salary amounts")
        void testRejectsNegativeSalary() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Software Engineer");
            req.setDescription("Engineering role");
            req.setCompanyId(10L);
            req.setSalaryMin(new BigDecimal("-1000.00"));

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum salary cannot be negative");
        }

        @Test
        @DisplayName("Rejects salaryMin > salaryMax")
        void testRejectsSalaryMinGreaterThanMax() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Software Engineer");
            req.setDescription("Engineering role");
            req.setCompanyId(10L);
            req.setSalaryMin(new BigDecimal("50000.00"));
            req.setSalaryMax(new BigDecimal("40000.00"));

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Minimum salary cannot exceed maximum salary");
        }

        @Test
        @DisplayName("Rejects unsupported currency code")
        void testRejectsUnsupportedCurrency() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Software Engineer");
            req.setDescription("Engineering role");
            req.setCompanyId(10L);
            req.setSalaryMin(new BigDecimal("40000.00"));
            req.setCurrency("BITCOIN");

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Unsupported currency code");
        }

        @Test
        @DisplayName("Rejects invalid pay period")
        void testRejectsInvalidPayPeriod() {
            JobCreateRequest req = new JobCreateRequest();
            req.setTitle("Software Engineer");
            req.setDescription("Engineering role");
            req.setCompanyId(10L);
            req.setSalaryMin(new BigDecimal("40000.00"));
            req.setCurrency("USD");
            req.setPayPeriod("BIWEEKLY");

            assertThatThrownBy(() -> jobManagementService.createJob(req, "recruiter@acme.com", 101L))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Invalid pay period: BIWEEKLY");
        }

        @Test
        @DisplayName("Salary transparency: undisclosed salary masks exact numbers for public viewers")
        void testSalaryTransparencyMaskingForPublicViewers() {
            JobPosting undisclosedJob = new JobPosting();
            undisclosedJob.setId(701L);
            undisclosedJob.setTitle("Staff Architect");
            undisclosedJob.setDescription("Confidential enterprise role.");
            undisclosedJob.setCompany("Acme Corporation");
            undisclosedJob.setCompanyId(10L);
            undisclosedJob.setPostedBy("recruiter@acme.com");
            undisclosedJob.setStatus("ACTIVE");
            undisclosedJob.setSalaryMin(new BigDecimal("4500000.00"));
            undisclosedJob.setSalaryMax(new BigDecimal("6000000.00"));
            undisclosedJob.setCurrency("INR");
            undisclosedJob.setPayPeriod("ANNUAL");
            undisclosedJob.setIsSalaryDisclosed(false);

            // Viewer is authorized (e.g. recruiter/owner): exact numbers visible
            JobResponse authorizedResponse = JobDtoMapper.toResponse(undisclosedJob, true);
            assertThat(authorizedResponse.getSalaryMin()).isEqualTo(new BigDecimal("4500000.00"));
            assertThat(authorizedResponse.getSalaryMax()).isEqualTo(new BigDecimal("6000000.00"));
            assertThat(authorizedResponse.getSalaryRange()).contains("4,500,000");

            // Viewer is unauthorized public candidate: exact numbers masked
            JobResponse publicResponse = JobDtoMapper.toResponse(undisclosedJob, false);
            assertThat(publicResponse.getSalaryMin()).isNull();
            assertThat(publicResponse.getSalaryMax()).isNull();
            assertThat(publicResponse.getSalaryRange()).isEqualTo("Competitive");
            assertThat(publicResponse.getIsSalaryDisclosed()).isFalse();
        }

        @Test
        @DisplayName("Disclosed salary formats accurately without binary floating-point errors")
        void testDisclosedSalaryFormattedAccurately() {
            JobPosting disclosedJob = new JobPosting();
            disclosedJob.setId(702L);
            disclosedJob.setTitle("Backend Engineer");
            disclosedJob.setDescription("Engineer role");
            disclosedJob.setCompany("Acme Corporation");
            disclosedJob.setCompanyId(10L);
            disclosedJob.setPostedBy("recruiter@acme.com");
            disclosedJob.setStatus("ACTIVE");
            disclosedJob.setSalaryMin(new BigDecimal("120000.00"));
            disclosedJob.setSalaryMax(new BigDecimal("150000.00"));
            disclosedJob.setCurrency("USD");
            disclosedJob.setPayPeriod("ANNUAL");
            disclosedJob.setIsSalaryDisclosed(true);

            JobResponse response = JobDtoMapper.toResponse(disclosedJob, false);
            assertThat(response.getSalaryRange()).isEqualTo("USD 120,000 - 150,000 / annual");
            assertThat(response.getSalaryMin()).isEqualTo(new BigDecimal("120000.00"));
            assertThat(response.getSalaryMax()).isEqualTo(new BigDecimal("150000.00"));
        }
    }

    // =========================================================================
    // 3. Dynamic Form Engine Integration & Screening Questions
    // =========================================================================

    @Nested
    @DisplayName("3. Dynamic Form Engine Integration & Screening Questions")
    class DynamicFormAndScreeningTests {

        @Test
        @DisplayName("Configures screening questions and publishes new version via DynamicJobFormService")
        void testConfigureScreeningQuestions() {
            List<JobFormFieldDto> questions = new ArrayList<>();
            JobFormFieldDto q1 = new JobFormFieldDto();
            q1.setFieldKey("notice_period");
            q1.setLabel("What is your official notice period in days?");
            q1.setFieldType(JobFormFieldType.NUMBER);
            q1.setRequired(true);
            q1.setDisplayOrder(0);
            questions.add(q1);

            JobFormFieldDto q2 = new JobFormFieldDto();
            q2.setFieldKey("work_authorization");
            q2.setLabel("Are you legally authorized to work in India?");
            q2.setFieldType(JobFormFieldType.BOOLEAN);
            q2.setRequired(true);
            q2.setDisplayOrder(1);
            questions.add(q2);

            JobFormDto mockForm = JobFormDto.builder()
                    .id(88L)
                    .jobId(500L)
                    .companyId(10L)
                    .fields(questions)
                    .build();

            JobFormVersionDto mockVersion = JobFormVersionDto.builder()
                    .id(999L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .fields(questions)
                    .build();

            when(dynamicJobFormService.updateDraftForm(eq(10L), eq(88L), anyList(), anyString())).thenReturn(mockForm);
            when(dynamicJobFormService.publishForm(eq(10L), eq(88L), anyString())).thenReturn(mockVersion);

            JobResponse result = jobManagementService.updateScreeningQuestions(500L, questions, 10L, "recruiter@acme.com", 101L);

            assertThat(result).isNotNull();
            assertThat(sampleJob.getHasScreeningQuestions()).isTrue();
            verify(dynamicJobFormService).updateDraftForm(eq(10L), eq(88L), anyList(), anyString());
            verify(dynamicJobFormService).publishForm(eq(10L), eq(88L), anyString());
        }

        @Test
        @DisplayName("Deletes/clears screening questions and updates job flag")
        void testDeleteScreeningQuestions() {
            sampleJob.setHasScreeningQuestions(true);

            jobManagementService.deleteScreeningQuestions(500L, 10L, "recruiter@acme.com", 101L);

            assertThat(sampleJob.getHasScreeningQuestions()).isFalse();
            assertThat(sampleJob.getDynamicFormId()).isNull();
        }

        @Test
        @DisplayName("Retrieves available screening templates")
        void testGetScreeningTemplates() {
            JobFormDto template1 = JobFormDto.builder()
                    .id(1L)
                    .name("Software Engineer Standard")
                    .description("Standard engineering screening questions")
                    .companyId(10L)
                    .isTemplate(true)
                    .build();
            JobFormDto template2 = JobFormDto.builder()
                    .id(2L)
                    .name("Leadership Screening")
                    .description("Director and Architect screening template")
                    .companyId(10L)
                    .isTemplate(true)
                    .build();

            when(dynamicJobFormService.getAvailableTemplates(10L)).thenReturn(List.of(template1, template2));

            List<JobFormDto> templates = jobManagementService.getScreeningTemplates(10L);

            assertThat(templates).hasSize(2);
            assertThat(templates.get(0).getName()).isEqualTo("Software Engineer Standard");
        }

        @Test
        @DisplayName("Applies screening template to job requisition")
        void testApplyScreeningTemplate() {
            JobFormDto clonedForm = JobFormDto.builder()
                    .id(99L)
                    .jobId(500L)
                    .companyId(10L)
                    .build();

            JobFormVersionDto publishedVersion = JobFormVersionDto.builder()
                    .id(1001L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .build();

            when(dynamicJobFormService.createFormFromTemplate(eq(10L), eq(500L), eq(1L), anyString(), anyString())).thenReturn(clonedForm);
            when(dynamicJobFormService.publishForm(eq(10L), eq(99L), anyString())).thenReturn(publishedVersion);

            jobManagementService.applyScreeningTemplate(500L, 1L, 10L, "recruiter@acme.com", 101L);

            assertThat(sampleJob.getHasScreeningQuestions()).isTrue();
            verify(dynamicJobFormService).createFormFromTemplate(eq(10L), eq(500L), eq(1L), anyString(), anyString());
            verify(dynamicJobFormService).publishForm(eq(10L), eq(99L), anyString());
        }
    }

    // =========================================================================
    // 4. Tenant & Ownership Security Guardrails
    // =========================================================================

    @Nested
    @DisplayName("4. Tenant & Ownership Security Guardrails")
    class TenantAndSecurityTests {

        @Test
        @DisplayName("Rejects cross-company recruiter attempting to access or modify screening questions")
        void testCrossCompanyRecruiterAccessDenied() {
            User rogueRecruiter = new User();
            rogueRecruiter.setId(999L);
            rogueRecruiter.setEmail("rogue@competitor.com");
            rogueRecruiter.setRole(Role.RECRUITER);

            UsernamePasswordAuthenticationToken rogueAuth = new UsernamePasswordAuthenticationToken(
                    rogueRecruiter, null, Collections.emptyList());
            SecurityContextHolder.getContext().setAuthentication(rogueAuth);

            // Rogue recruiter trying to query Acme's job screening questions with mismatched companyId 99
            assertThatThrownBy(() -> jobManagementService.getScreeningQuestions(500L, 99L))
                    .isInstanceOf(UnauthorizedException.class);
        }

        @Test
        @DisplayName("Individual job poster without company can manage their own screening questions")
        void testIndividualJobPosterCanManageScreeningQuestions() {
            JobPosting individualJob = new JobPosting();
            individualJob.setId(800L);
            individualJob.setTitle("Consulting Architect");
            individualJob.setDescription("Independent consulting engagement.");
            individualJob.setCompany("Independent Contractor");
            individualJob.setCompanyId(null);
            individualJob.setPostedBy("poster@independent.com");
            individualJob.setStatus("ACTIVE");
            individualJob.setDynamicFormId(77L);

            when(jobPostingRepository.findById(800L)).thenReturn(Optional.of(individualJob));

            UsernamePasswordAuthenticationToken indAuth = new UsernamePasswordAuthenticationToken(
                    testIndividualPoster, null, Collections.emptyList());
            SecurityContextHolder.getContext().setAuthentication(indAuth);

            JobFormDto mockForm = JobFormDto.builder()
                    .id(77L)
                    .jobId(800L)
                    .companyId(null)
                    .build();

            JobFormVersionDto mockVersion = JobFormVersionDto.builder()
                    .id(1002L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .build();

            when(dynamicJobFormService.updateDraftForm(isNull(), eq(77L), anyList(), anyString())).thenReturn(mockForm);
            when(dynamicJobFormService.publishForm(isNull(), eq(77L), anyString())).thenReturn(mockVersion);

            JobFormFieldDto q = new JobFormFieldDto();
            q.setFieldKey("availability_date");
            q.setLabel("Earliest start date?");
            q.setFieldType(JobFormFieldType.DATE);
            q.setRequired(true);

            JobResponse res = jobManagementService.updateScreeningQuestions(800L, List.of(q), null);

            assertThat(res).isNotNull();
            assertThat(individualJob.getHasScreeningQuestions()).isTrue();
        }
    }

    // =========================================================================
    // 5. Controller REST Contract Verification
    // =========================================================================

    @Nested
    @DisplayName("5. Controller REST Contract Verification")
    class ControllerContractTests {

        @Test
        @DisplayName("GET /api/v1/jobs/manage/{id}/screening-questions returns 200 OK")
        void testGetScreeningQuestionsEndpoint() {
            JobFormFieldDto q = new JobFormFieldDto();
            q.setFieldKey("willing_to_relocate");
            q.setLabel("Are you open to relocation to Bengaluru?");
            q.setFieldType(JobFormFieldType.BOOLEAN);

            JobFormVersionDto versionDto = JobFormVersionDto.builder()
                    .versionNumber(1)
                    .fields(List.of(q))
                    .build();
            when(dynamicJobFormService.getPublishedVersionForJob(500L)).thenReturn(versionDto);

            ResponseEntity<ApiResponse<List<JobFormFieldDto>>> response =
                    jobManagementController.getScreeningQuestions(500L, 10L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).hasSize(1);
            assertThat(response.getBody().getData().get(0).getFieldKey()).isEqualTo("willing_to_relocate");
        }

        @Test
        @DisplayName("DELETE /api/v1/jobs/manage/{id}/screening-questions returns 200 OK with success")
        void testDeleteScreeningQuestionsEndpoint() {
            ResponseEntity<ApiResponse<JobResponse>> response =
                    jobManagementController.deleteScreeningQuestions(500L, 10L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(sampleJob.getHasScreeningQuestions()).isFalse();
        }

        @Test
        @DisplayName("POST /api/v1/jobs/manage/{id}/screening-questions/from-template returns 200 OK")
        void testApplyScreeningTemplateEndpoint() {
            JobFormDto cloned = JobFormDto.builder().id(90L).build();
            JobFormVersionDto versionDto = JobFormVersionDto.builder().versionNumber(1).build();

            when(dynamicJobFormService.createFormFromTemplate(eq(10L), eq(500L), eq(5L), anyString(), anyString())).thenReturn(cloned);
            when(dynamicJobFormService.publishForm(eq(10L), eq(90L), anyString())).thenReturn(versionDto);

            ResponseEntity<ApiResponse<JobResponse>> response =
                    jobManagementController.applyScreeningTemplate(500L, 5L, 10L, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getHasScreeningQuestions()).isTrue();
        }
    }
}
