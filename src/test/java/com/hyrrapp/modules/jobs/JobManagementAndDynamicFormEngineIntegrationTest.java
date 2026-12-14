package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.tenant.TenantSecurityAuditLogger;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.dto.CompanyJobDto;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.impl.CompanyJobServiceImpl;
import com.hyrrapp.modules.jobs.enums.JobPostingStatus;
import com.hyrrapp.modules.jobs.form.dto.*;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.jobs.form.enums.ConditionOperator;
import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.modules.jobs.form.store.FormJsonStore;
import com.hyrrapp.modules.jobs.form.store.FormVersionJsonStore;
import com.hyrrapp.modules.jobs.form.service.impl.DynamicJobFormServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Enterprise Integration and Verification Suite for Module 19:
 * Job Management and Dynamic Job Form Engine.
 *
 * Verifies:
 * 1. Job Lifecycle State Machine (DRAFT -> PUBLISHED / ACTIVE <-> PAUSED -> CLOSED -> ARCHIVED)
 * 2. Mandatory field validation & quota enforcement upon publishing
 * 3. Transactional outbox domain events and Redis cache invalidation
 * 4. Dynamic Job Form Builder & field schema validation (unique keys, field types, option rules)
 * 5. Cyclic conditional dependency detection
 * 6. Published form version immutability and schema evolution
 * 7. Candidate application answer validation with safe server-side conditional visibility
 * 8. Reusable template cloning & tenant boundary enforcement
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 19: Job Management & Dynamic Form Engine Verification")
class JobManagementAndDynamicFormEngineIntegrationTest {

    @Mock
    private JobPostingRepository jobPostingRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private EntitlementService entitlementService;
    @Mock
    private TransactionalOutboxService outboxService;
    @Mock
    private CacheInvalidationService cacheInvalidationService;
    @Mock
    private TenantSecurityAuditLogger auditLogger;
    @Mock
    private FormJsonStore jobFormRepository;
    @Mock
    private FormVersionJsonStore jobFormVersionRepository;

    @Mock
    private ObjectProvider<TransactionalOutboxService> outboxServiceProvider;
    @Mock
    private ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;
    @Mock
    private ObjectProvider<TenantSecurityAuditLogger> auditLoggerProvider;

    private ObjectMapper objectMapper;
    private CompanyJobServiceImpl companyJobService;
    private DynamicJobFormServiceImpl dynamicJobFormService;

    private Company testCompany;
    private JobPosting testJob;

    private void setPublishedSnapshot(String schemaJson) {
        try {
            var root = objectMapper.createObjectNode();
            var form = root.putArray("forms").addObject();
            form.put("id", 101L);
            var version = form.putArray("versions").addObject();
            version.put("id", 301L);
            version.put("versionNumber", 1);
            version.put("status", "PUBLISHED");
            version.set("schema", objectMapper.readTree(schemaJson));
            testJob.setFormSchema(root);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw new IllegalArgumentException("Invalid test form schema", ex);
        }
    }

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        when(outboxServiceProvider.getIfAvailable()).thenReturn(outboxService);
        when(cacheInvalidationServiceProvider.getIfAvailable()).thenReturn(cacheInvalidationService);
        when(auditLoggerProvider.getIfAvailable()).thenReturn(auditLogger);

        companyJobService = new CompanyJobServiceImpl(
                jobPostingRepository,
                companyRepository,
                jobApplicationRepository,
                companyAccessPolicyService,
                entitlementService,
                outboxServiceProvider,
                cacheInvalidationServiceProvider
        );

        dynamicJobFormService = new DynamicJobFormServiceImpl(
                jobFormRepository,
                jobFormVersionRepository,
                jobPostingRepository,
                objectMapper,
                outboxServiceProvider,
                cacheInvalidationServiceProvider,
                auditLoggerProvider
        );

        testCompany = Company.builder()
                .id(1001L)
                .name("Acme Enterprise")
                .status("ACTIVE")
                .build();

        testJob = JobPosting.builder()
                .id(501L)
                .companyId(1001L)
                .company("Acme Enterprise")
                .title("Senior Distributed Systems Engineer")
                .department("Core Infrastructure")
                .location("Bangalore, KA")
                .employmentType("Full-time")
                .experienceLevel("Senior")
                .status("DRAFT")
                .description("Design high-throughput distributed transactional outbox and event systems")
                .responsibilities("Implement microservices in Java 21, Spring Boot, and PostgreSQL")
                .skills("Java, Spring Boot, PostgreSQL, Redis, Kafka")
                .openingsCount(2)
                .build();

        when(companyRepository.findById(1001L)).thenReturn(Optional.of(testCompany));
        when(jobPostingRepository.findById(501L)).thenReturn(Optional.of(testJob));
        when(jobPostingRepository.save(any(JobPosting.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    // =========================================================================
    // 1. Job Lifecycle and Publishing Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Job Lifecycle State Machine & Publishing")
    class JobLifecycleTests {

        @Test
        @DisplayName("Publish: Transitions DRAFT -> ACTIVE, checks quota, invalidates cache, emits outbox event")
        void testPublishDraftJobSuccess() {
            when(jobPostingRepository.findByCompanyId(1001L)).thenReturn(List.of(testJob));

            CompanyJobDto result = companyJobService.publishJob(1001L, 501L, "recruiter@acme.com");

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo("ACTIVE");
            assertThat(testJob.getStatus()).isEqualTo("ACTIVE");

            // Verify entitlement quota check
            verify(entitlementService, times(1)).enforceJobPostingQuota(eq(1001L), anyInt());

            // Verify cache invalidation
            verify(cacheInvalidationService, times(1)).invalidateJobCache(1001L, 501L);

            // Verify outbox domain event
            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("job.published");
            assertThat(captor.getValue().getTenantId()).isEqualTo(1001L);
        }

        @Test
        @DisplayName("Publish Validation: Rejects publishing if description or title is blank")
        void testPublishRejectsBlankDescription() {
            testJob.setDescription("");

            assertThatThrownBy(() -> companyJobService.publishJob(1001L, 501L, "recruiter@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Job description is required");
        }

        @Test
        @DisplayName("Pause: Transitions ACTIVE -> PAUSED and emits outbox event")
        void testPauseActiveJob() {
            testJob.setStatus("ACTIVE");

            CompanyJobDto result = companyJobService.pauseJob(1001L, 501L, "recruiter@acme.com");

            assertThat(result.getStatus()).isEqualTo("PAUSED");
            assertThat(testJob.getStatus()).isEqualTo("PAUSED");

            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("job.paused");
        }

        @Test
        @DisplayName("Close & Archive: Transitions job to CLOSED and ARCHIVED correctly")
        void testCloseAndArchiveJob() {
            testJob.setStatus("ACTIVE");
            companyJobService.closeJob(1001L, 501L, "recruiter@acme.com");
            assertThat(testJob.getStatus()).isEqualTo("CLOSED");

            companyJobService.archiveJob(1001L, 501L, "recruiter@acme.com");
            assertThat(testJob.getStatus()).isEqualTo("ARCHIVED");
        }

        @Test
        @DisplayName("JobPostingStatus: Validates public discoverability rules")
        void testJobPostingStatusDiscoverability() {
            assertThat(JobPostingStatus.PUBLISHED.isPubliclyDiscoverable()).isTrue();
            assertThat(JobPostingStatus.ACTIVE.isPubliclyDiscoverable()).isTrue();
            assertThat(JobPostingStatus.DRAFT.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.PAUSED.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.CLOSED.isPubliclyDiscoverable()).isFalse();
            assertThat(JobPostingStatus.ARCHIVED.isPubliclyDiscoverable()).isFalse();
        }
    }

    // =========================================================================
    // 2. Tenant Boundary & Ownership Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Multi-Tenant Authorization & Ownership")
    class TenantIsolationTests {

        @Test
        @DisplayName("Cross-Tenant Rejection: Rejects operations when job does not belong to company")
        void testRejectCrossTenantJobAccess() {
            testJob.setCompanyId(9999L); // Different company

            assertThatThrownBy(() -> companyJobService.publishJob(1001L, 501L, "attacker@other.com"))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("does not belong to company 1001");
        }

        @Test
        @DisplayName("Form Tenant Isolation: Rejects access to form belonging to another company")
        void testRejectCrossTenantFormAccess() {
            FormSnapshot foreignForm = FormSnapshot.builder().id(88L).companyId(9999L).name("Secret Form").build();
            when(jobFormRepository.findById(88L)).thenReturn(Optional.of(foreignForm));

            assertThatThrownBy(() -> dynamicJobFormService.getForm(1001L, 88L))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("does not belong to company 1001");
        }
    }

    // =========================================================================
    // 3. Dynamic Form Builder & Schema Validation Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Dynamic Form Builder & Schema Validation")
    class FormBuilderValidationTests {

        @Test
        @DisplayName("Create Form: Creates draft form with version 1 and serialized schema")
        void testCreateDraftFormSuccess() {
            when(jobFormRepository.save(any(FormSnapshot.class))).thenAnswer(i -> {
                FormSnapshot f = i.getArgument(0);
                f.setId(101L);
                return f;
            });
            when(jobFormVersionRepository.save(any(FormVersionSnapshot.class))).thenAnswer(i -> {
                FormVersionSnapshot v = i.getArgument(0);
                v.setId(201L);
                return v;
            });

            JobFormDto request = JobFormDto.builder()
                    .name("Engineering Application Form")
                    .description("Tailored for technical engineering candidates")
                    .build();

            JobFormDto created = dynamicJobFormService.createForm(1001L, 501L, request, "recruiter@acme.com");

            assertThat(created).isNotNull();
            assertThat(created.getId()).isEqualTo(101L);
            assertThat(created.getCurrentDraftVersion()).isEqualTo(1);
            assertThat(created.getPublishedVersion()).isNull();
            assertThat(created.getFields()).isNotEmpty();
        }

        @Test
        @DisplayName("Duplicate Keys: Rejects form schema containing duplicate field keys")
        void testRejectDuplicateFieldKeys() {
            List<JobFormFieldDto> fields = List.of(
                    JobFormFieldDto.builder().fieldKey("exp").label("Experience").fieldType(JobFormFieldType.NUMBER).build(),
                    JobFormFieldDto.builder().fieldKey("exp").label("Experience Again").fieldType(JobFormFieldType.SHORT_TEXT).build()
            );

            JobFormDto request = JobFormDto.builder().name("Invalid Form").fields(fields).build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1001L, 501L, request, "admin@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Duplicate field key detected: 'exp'");
        }

        @Test
        @DisplayName("Choice Options Required: Rejects choice or dropdown questions without options")
        void testRejectChoiceFieldWithoutOptions() {
            List<JobFormFieldDto> fields = List.of(
                    JobFormFieldDto.builder()
                            .fieldKey("work_mode")
                            .label("Preferred Work Mode")
                            .fieldType(JobFormFieldType.SINGLE_CHOICE)
                            .options(Collections.emptyList()) // Missing options
                            .build()
            );

            JobFormDto request = JobFormDto.builder().name("Invalid Choice Form").fields(fields).build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1001L, 501L, request, "admin@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("require at least one option");
        }

        @Test
        @DisplayName("Cyclic Conditions: Detects and rejects cyclic conditional dependency (A -> B -> A)")
        void testDetectCyclicConditionalDependency() {
            List<JobFormFieldDto> fields = List.of(
                    JobFormFieldDto.builder()
                            .fieldKey("question_a")
                            .label("Question A")
                            .fieldType(JobFormFieldType.SHORT_TEXT)
                            .conditionalRule(FieldConditionalRule.builder()
                                    .dependsOnFieldKey("question_b")
                                    .operator(ConditionOperator.EQUALS)
                                    .expectedValue("Yes")
                                    .build())
                            .build(),
                    JobFormFieldDto.builder()
                            .fieldKey("question_b")
                            .label("Question B")
                            .fieldType(JobFormFieldType.SHORT_TEXT)
                            .conditionalRule(FieldConditionalRule.builder()
                                    .dependsOnFieldKey("question_a")
                                    .operator(ConditionOperator.EQUALS)
                                    .expectedValue("Yes")
                                    .build())
                            .build()
            );

            JobFormDto request = JobFormDto.builder().name("Cyclic Form").fields(fields).build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1001L, 501L, request, "admin@acme.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cyclic conditional dependency detected");
        }
    }

    // =========================================================================
    // 4. Form Versioning & Immutability Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Form Versioning & Immutability")
    class FormVersioningTests {

        @Test
        @DisplayName("Publish Immutability: Marks version 1 as PUBLISHED and clones version 2 as next editable draft")
        void testPublishFormCreatesImmutableSnapshotAndNextDraft() {
            FormSnapshot form = FormSnapshot.builder()
                    .id(101L)
                    .companyId(1001L)
                    .jobId(501L)
                    .name("Engineering Application Form")
                    .currentDraftVersion(1)
                    .publishedVersion(null)
                    .build();
            when(jobFormRepository.findById(101L)).thenReturn(Optional.of(form));

            List<JobFormFieldDto> sampleFields = List.of(
                    JobFormFieldDto.builder().fieldKey("github_url").label("GitHub URL").fieldType(JobFormFieldType.URL).required(true).build()
            );

            FormVersionSnapshot draftVersion = FormVersionSnapshot.builder()
                    .id(201L)
                    .formId(101L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.DRAFT)
                    .schemaJson("[{\"fieldKey\":\"github_url\",\"label\":\"GitHub URL\",\"fieldType\":\"URL\",\"required\":true}]")
                    .build();
            when(jobFormVersionRepository.findByFormIdAndVersionNumber(101L, 1)).thenReturn(Optional.of(draftVersion));
            when(jobFormVersionRepository.save(any(FormVersionSnapshot.class))).thenAnswer(i -> i.getArgument(0));

            JobFormVersionDto published = dynamicJobFormService.publishForm(1001L, 101L, "recruiter@acme.com");

            assertThat(published.getStatus()).isEqualTo(JobFormVersionStatus.PUBLISHED);
            assertThat(published.getVersionNumber()).isEqualTo(1);
            assertThat(published.getPublishedBy()).isEqualTo("recruiter@acme.com");

            // Form publishedVersion should now be 1, and currentDraftVersion should be 2
            assertThat(form.getPublishedVersion()).isEqualTo(1);
            assertThat(form.getCurrentDraftVersion()).isEqualTo(2);

            // Verify Outbox Event emitted
            ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
            verify(outboxService, times(1)).recordEnvelope(captor.capture());
            assertThat(captor.getValue().getEventType()).isEqualTo("job.form.published");
        }
    }

    // =========================================================================
    // 5. Candidate Form Validation & Conditional Visibility Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Candidate Answer Validation & Conditional Evaluation")
    class CandidateAnswerValidationTests {

        @Test
        @DisplayName("Submission Validation: Valid answers pass with type-safe sanitization")
        void testValidateValidSubmission() {
            String schemaJson = """
                    [
                      {"fieldKey":"full_name","label":"Full Name","fieldType":"SHORT_TEXT","required":true},
                      {"fieldKey":"email","label":"Email Address","fieldType":"EMAIL","required":true},
                      {"fieldKey":"years_exp","label":"Years of Experience","fieldType":"NUMBER","required":true},
                      {"fieldKey":"work_auth","label":"Work Authorization","fieldType":"SINGLE_CHOICE","required":true,"options":["Yes","No"]},
                      {"fieldKey":"visa_type","label":"Visa Type","fieldType":"SHORT_TEXT","required":true,
                       "conditionalRule":{"dependsOnFieldKey":"work_auth","operator":"EQUALS","expectedValue":"Yes"}}
                    ]
                    """;

            FormVersionSnapshot version = FormVersionSnapshot.builder()
                    .id(301L)
                    .formId(101L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .schemaJson(schemaJson)
                    .build();
            setPublishedSnapshot(schemaJson);

            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("email", "jane.doe@example.com");
            answers.put("years_exp", "7.5");
            answers.put("work_auth", "Yes");
            answers.put("visa_type", "H-1B");

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(501L, 301L, answers);

            assertThat(result.isValid()).isTrue();
            assertThat(result.getErrors()).isEmpty();
            assertThat(result.getSanitizedAnswers().get("email")).isEqualTo("jane.doe@example.com");
            assertThat(result.getSanitizedAnswers().get("years_exp")).isEqualTo(7.5);
        }

        @Test
        @DisplayName("Conditional Skip: Hidden fields are not enforced as required")
        void testConditionalHiddenFieldDoesNotFailRequiredCheck() {
            String schemaJson = """
                    [
                      {"fieldKey":"full_name","label":"Full Name","fieldType":"SHORT_TEXT","required":true},
                      {"fieldKey":"work_auth","label":"Work Authorization","fieldType":"SINGLE_CHOICE","required":true,"options":["Yes","No"]},
                      {"fieldKey":"visa_type","label":"Visa Type","fieldType":"SHORT_TEXT","required":true,
                       "conditionalRule":{"dependsOnFieldKey":"work_auth","operator":"EQUALS","expectedValue":"Yes"}}
                    ]
                    """;

            FormVersionSnapshot version = FormVersionSnapshot.builder()
                    .id(301L)
                    .formId(101L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .schemaJson(schemaJson)
                    .build();
            setPublishedSnapshot(schemaJson);

            // Candidate answered "No" to work_auth, so "visa_type" is conditionally HIDDEN
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "John Smith");
            answers.put("work_auth", "No");
            // visa_type is omitted

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(501L, 301L, answers);

            assertThat(result.isValid()).isTrue();
            assertThat(result.getErrors()).isEmpty();
        }

        @Test
        @DisplayName("Type Validation: Rejects malformed email and invalid choice option")
        void testRejectMalformedEmailAndInvalidChoiceOption() {
            String schemaJson = """
                    [
                      {"fieldKey":"email","label":"Email Address","fieldType":"EMAIL","required":true},
                      {"fieldKey":"work_mode","label":"Work Mode","fieldType":"SINGLE_CHOICE","required":true,"options":["Remote","Hybrid","Onsite"]}
                    ]
                    """;

            FormVersionSnapshot version = FormVersionSnapshot.builder()
                    .id(301L)
                    .schemaJson(schemaJson)
                    .build();
            setPublishedSnapshot(schemaJson);

            Map<String, Object> answers = new HashMap<>();
            answers.put("email", "not-an-email");
            answers.put("work_mode", "InvalidChoice");

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(501L, 301L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("email");
            assertThat(result.getErrors()).containsKey("work_mode");
            assertThat(result.getErrors().get("email")).contains("Invalid email address format");
            assertThat(result.getErrors().get("work_mode")).contains("Selected option is not allowed");
        }

        @Test
        @DisplayName("Parameter Injection: Rejects unknown fields not in published schema")
        void testRejectUnrecognizedFields() {
            String schemaJson = """
                    [{"fieldKey":"full_name","label":"Full Name","fieldType":"SHORT_TEXT","required":true}]
                    """;
            FormVersionSnapshot version = FormVersionSnapshot.builder().id(301L).schemaJson(schemaJson).build();
            setPublishedSnapshot(schemaJson);

            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Alice");
            answers.put("sql_injection_attempt", "' OR 1=1; --");

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(501L, 301L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("sql_injection_attempt");
            assertThat(result.getErrors().get("sql_injection_attempt")).contains("Unrecognized field key");
        }
    }

    // =========================================================================
    // 6. Template Management Tests
    // =========================================================================
    @Nested
    @DisplayName("6. Reusable Form Templates")
    class TemplateTests {

        @Test
        @DisplayName("List Templates: Returns built-in templates when database templates empty")
        void testListBuiltInTemplates() {
            when(jobFormRepository.findAvailableTemplates(1001L)).thenReturn(Collections.emptyList());

            List<JobFormDto> templates = dynamicJobFormService.getAvailableTemplates(1001L);

            assertThat(templates).isNotEmpty();
            assertThat(templates.stream().anyMatch(t -> "Standard Job Application".equals(t.getName()))).isTrue();
            assertThat(templates.stream().anyMatch(t -> "Software Engineering Application".equals(t.getName()))).isTrue();
        }

        @Test
        @DisplayName("Clone Template: Creates new independent draft form from template")
        void testCloneTemplateCreatesIndependentDraft() {
            FormSnapshot template = FormSnapshot.builder()
                    .id(901L)
                    .name("Engineering Application Template")
                    .isTemplate(true)
                    .currentDraftVersion(1)
                    .build();
            when(jobFormRepository.findById(901L)).thenReturn(Optional.of(template));

            FormVersionSnapshot templateVer = FormVersionSnapshot.builder()
                    .formId(901L)
                    .versionNumber(1)
                    .schemaJson("[{\"fieldKey\":\"github\",\"label\":\"GitHub\",\"fieldType\":\"URL\",\"required\":true}]")
                    .build();
            when(jobFormVersionRepository.findByFormIdAndVersionNumber(901L, 1)).thenReturn(Optional.of(templateVer));

            when(jobFormRepository.save(any(FormSnapshot.class))).thenAnswer(i -> {
                FormSnapshot f = i.getArgument(0);
                f.setId(102L);
                return f;
            });
            when(jobFormVersionRepository.save(any(FormVersionSnapshot.class))).thenAnswer(i -> i.getArgument(0));

            JobFormDto cloned = dynamicJobFormService.createFormFromTemplate(
                    1001L, 501L, 901L, "Custom Engineering Form", "recruiter@acme.com");

            assertThat(cloned).isNotNull();
            assertThat(cloned.getId()).isEqualTo(102L);
            assertThat(cloned.getName()).isEqualTo("Custom Engineering Form");
            assertThat(cloned.getIsTemplate()).isFalse();
            assertThat(cloned.getFields().get(0).getFieldKey()).isEqualTo("github");
        }
    }
}
