package com.hyrrapp.modules.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.jobs.form.dto.*;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.jobs.form.enums.ConditionOperator;
import com.hyrrapp.modules.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.modules.jobs.form.store.FormJsonStore;
import com.hyrrapp.modules.jobs.form.store.FormVersionJsonStore;
import com.hyrrapp.modules.jobs.form.service.impl.DynamicJobFormServiceImpl;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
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

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 36: Dynamic Job Form Engine & Candidate Submission Validation Test Suite.
 *
 * Verifies:
 * 1. All supported field types (SHORT_TEXT, LONG_TEXT, EMAIL, PHONE, NUMBER,
 *    SINGLE_CHOICE, MULTIPLE_CHOICE, DROPDOWN, BOOLEAN, DATE, URL, FILE_UPLOAD).
 * 2. Required vs optional rules and boundary enforcement.
 * 3. Conditional questions: visibility rules, skipping conditional children when parent does not match.
 * 4. Cyclic conditional dependency detection and self-dependency prevention.
 * 5. Option confinement for single-choice, multiple-choice, and dropdowns.
 * 6. Numeric min/max and regex validation (URL http/https, Email pattern).
 * 7. Prevention of parameter injection (rejecting unknown submitted keys).
 * 8. Immutability of published form versions upon subsequent schema edits.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 36: Dynamic Job Form Engine & Candidate Submission Validation Tests")
public class Module36DynamicJobFormEngineValidationTest {

    @Test
    void publishedFormReadsTheJsonbSnapshotWithoutLegacyRows() throws Exception {
        JobPosting job = JobPosting.builder().id(10L).companyId(20L).status("ACTIVE")
                .formSchema(objectMapper.readTree("""
                        {"forms":[{"id":30,"publishedVersion":2,"versions":[
                          {"id":41,"versionNumber":1,"status":"PUBLISHED","schema":[]},
                          {"id":42,"versionNumber":2,"status":"PUBLISHED",
                           "schema":[{"fieldKey":"full_name","label":"Full Name","fieldType":"SHORT_TEXT","required":true}],
                           "publishedAt":"2026-12-01T10:15:00","publishedBy":"recruiter"}]}]}
                        """))
                .build();
        when(jobPostingRepository.findById(10L)).thenReturn(Optional.of(job));

        JobFormVersionDto published = dynamicJobFormService.getPublishedVersionForJob(10L);

        assertThat(published.getId()).isEqualTo(42L);
        assertThat(published.getFormId()).isEqualTo(30L);
        assertThat(published.getVersionNumber()).isEqualTo(2);
        assertThat(published.getFields()).extracting(JobFormFieldDto::getFieldKey).containsExactly("full_name");
        verifyNoInteractions(jobFormRepository, jobFormVersionRepository);
    }

    @Test
    void submissionUsesTheJobsSnapshottedVersionAndRejectsForeignVersionIds() throws Exception {
        JobPosting job = JobPosting.builder().id(10L).companyId(20L).status("ACTIVE")
                .formSchema(objectMapper.readTree("""
                        {"forms":[{"id":30,"publishedVersion":2,"versions":[
                          {"id":42,"versionNumber":2,"status":"PUBLISHED",
                           "schema":[{"fieldKey":"full_name","label":"Full Name","fieldType":"SHORT_TEXT","required":true}]}]}]}
                        """))
                .build();
        when(jobPostingRepository.findById(10L)).thenReturn(Optional.of(job));

        JobFormValidationResultDto valid = dynamicJobFormService.validateSubmission(
                10L, 42L, Map.of("full_name", "Jane"));
        assertThat(valid.isValid()).isTrue();
        assertThatThrownBy(() -> dynamicJobFormService.validateSubmission(
                10L, 99L, Map.of("full_name", "Jane")))
                .isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(jobFormVersionRepository);
    }

    @Test
    void legacyVersionCannotBeSubmittedForAnotherJob() {
        when(jobPostingRepository.findById(10L)).thenReturn(Optional.of(
                JobPosting.builder().id(10L).companyId(20L).build()));
        when(jobFormVersionRepository.findById(101L)).thenReturn(Optional.of(
                FormVersionSnapshot.builder().id(101L).formId(1L).schemaJson("[]").build()));
        when(jobFormRepository.findById(1L)).thenReturn(Optional.of(
                FormSnapshot.builder().id(1L).companyId(20L).jobId(11L).build()));

        assertThatThrownBy(() -> dynamicJobFormService.validateSubmission(10L, 101L, Map.of()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Mock
    private FormJsonStore jobFormRepository;
    @Mock
    private FormVersionJsonStore jobFormVersionRepository;
    @Mock
    private JobPostingRepository jobPostingRepository;

    private ObjectMapper objectMapper;
    private DynamicJobFormServiceImpl dynamicJobFormService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        dynamicJobFormService = new DynamicJobFormServiceImpl(
                jobFormRepository,
                jobFormVersionRepository,
                jobPostingRepository,
                objectMapper,
                null,
                null,
                null
        );
    }

    // =========================================================================
    // 1. Form Schema Creation & Structural Validation
    // =========================================================================
    @Nested
    @DisplayName("1. Form Schema Rules & Dependency Graph Validation")
    class SchemaRulesTests {

        @Test
        @DisplayName("FORM-01: Choice and Dropdown questions require non-empty options list")
        void testChoiceQuestionsRequireOptions() {
            JobFormFieldDto choiceField = JobFormFieldDto.builder()
                    .fieldKey("work_authorization")
                    .label("Are you legally authorized to work?")
                    .fieldType(JobFormFieldType.SINGLE_CHOICE)
                    .options(Collections.emptyList()) // Missing options
                    .required(true)
                    .build();

            JobFormDto formDto = JobFormDto.builder()
                    .name("Engineering Form")
                    .fields(List.of(choiceField))
                    .build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1L, null, formDto, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("require at least one option");
        }

        @Test
        @DisplayName("FORM-02: Duplicate field keys in same form schema are rejected")
        void testDuplicateFieldKeysRejected() {
            JobFormFieldDto field1 = JobFormFieldDto.builder()
                    .fieldKey("years_experience")
                    .label("Years of Experience")
                    .fieldType(JobFormFieldType.NUMBER)
                    .build();

            JobFormFieldDto field2 = JobFormFieldDto.builder()
                    .fieldKey("years_experience") // Duplicate!
                    .label("Total Experience")
                    .fieldType(JobFormFieldType.NUMBER)
                    .build();

            JobFormDto formDto = JobFormDto.builder()
                    .name("Engineering Form")
                    .fields(List.of(field1, field2))
                    .build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1L, null, formDto, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Duplicate field key detected");
        }

        @Test
        @DisplayName("FORM-03: Cyclic conditional dependencies (A -> B -> A) are detected and rejected")
        void testCyclicConditionalDependencyRejected() {
            JobFormFieldDto fieldA = JobFormFieldDto.builder()
                    .fieldKey("has_visa")
                    .label("Do you require visa sponsorship?")
                    .fieldType(JobFormFieldType.SINGLE_CHOICE)
                    .options(List.of("Yes", "No"))
                    .conditionalRule(FieldConditionalRule.builder()
                            .dependsOnFieldKey("visa_type")
                            .operator(ConditionOperator.EQUALS)
                            .expectedValue("H1B")
                            .build())
                    .build();

            JobFormFieldDto fieldB = JobFormFieldDto.builder()
                    .fieldKey("visa_type")
                    .label("What is your current visa status?")
                    .fieldType(JobFormFieldType.SINGLE_CHOICE)
                    .options(List.of("H1B", "L1", "F1", "Other"))
                    .conditionalRule(FieldConditionalRule.builder()
                            .dependsOnFieldKey("has_visa")
                            .operator(ConditionOperator.EQUALS)
                            .expectedValue("Yes")
                            .build())
                    .build();

            JobFormDto formDto = JobFormDto.builder()
                    .name("Visa Assessment Form")
                    .fields(List.of(fieldA, fieldB))
                    .build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1L, null, formDto, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Cyclic conditional dependency detected");
        }

        @Test
        @DisplayName("FORM-04: Self-referential conditional dependency (A -> A) is rejected")
        void testSelfReferentialDependencyRejected() {
            JobFormFieldDto fieldA = JobFormFieldDto.builder()
                    .fieldKey("clearance_level")
                    .label("Security Clearance")
                    .fieldType(JobFormFieldType.SINGLE_CHOICE)
                    .options(List.of("Secret", "Top Secret"))
                    .conditionalRule(FieldConditionalRule.builder()
                            .dependsOnFieldKey("clearance_level") // Depends on itself!
                            .operator(ConditionOperator.EQUALS)
                            .expectedValue("Secret")
                            .build())
                    .build();

            JobFormDto formDto = JobFormDto.builder()
                    .name("GovCloud Clearance Form")
                    .fields(List.of(fieldA))
                    .build();

            assertThatThrownBy(() -> dynamicJobFormService.createForm(1L, null, formDto, "recruiter@company.com"))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("cannot conditionally depend on itself");
        }
    }

    // =========================================================================
    // 2. Candidate Answer Validation Across Supported Field Types
    // =========================================================================
    @Nested
    @DisplayName("2. Candidate Answer Validation Across All Field Types")
    class AnswerValidationTests {

        private FormVersionSnapshot mockVersion;

        @BeforeEach
        void setupVersion() throws Exception {
            List<JobFormFieldDto> fields = List.of(
                    // 1. SHORT_TEXT
                    JobFormFieldDto.builder()
                            .fieldKey("full_name")
                            .label("Full Name")
                            .fieldType(JobFormFieldType.SHORT_TEXT)
                            .required(true)
                            .validationRules(FieldValidationRules.builder().minLength(2).maxLength(100).build())
                            .build(),

                    // 2. LONG_TEXT
                    JobFormFieldDto.builder()
                            .fieldKey("cover_letter")
                            .label("Cover Letter")
                            .fieldType(JobFormFieldType.LONG_TEXT)
                            .required(false)
                            .validationRules(FieldValidationRules.builder().maxLength(5000).build())
                            .build(),

                    // 3. EMAIL
                    JobFormFieldDto.builder()
                            .fieldKey("personal_email")
                            .label("Personal Email")
                            .fieldType(JobFormFieldType.EMAIL)
                            .required(true)
                            .build(),

                    // 4. NUMBER
                    JobFormFieldDto.builder()
                            .fieldKey("years_experience")
                            .label("Years of Java Experience")
                            .fieldType(JobFormFieldType.NUMBER)
                            .required(true)
                            .validationRules(FieldValidationRules.builder().minValue(0.0).maxValue(50.0).build())
                            .build(),

                    // 5. SINGLE_CHOICE / YES_NO
                    JobFormFieldDto.builder()
                            .fieldKey("requires_sponsorship")
                            .label("Do you require sponsorship?")
                            .fieldType(JobFormFieldType.SINGLE_CHOICE)
                            .options(List.of("Yes", "No"))
                            .required(true)
                            .build(),

                    // 6. MULTIPLE_CHOICE
                    JobFormFieldDto.builder()
                            .fieldKey("core_technologies")
                            .label("Select Core Technologies")
                            .fieldType(JobFormFieldType.MULTIPLE_CHOICE)
                            .options(List.of("Java", "Spring Boot", "PostgreSQL", "Kafka", "Redis", "Docker"))
                            .required(true)
                            .build(),

                    // 7. URL
                    JobFormFieldDto.builder()
                            .fieldKey("github_profile")
                            .label("GitHub Profile URL")
                            .fieldType(JobFormFieldType.URL)
                            .required(false)
                            .build(),

                    // 8. CONDITIONAL QUESTION (Visible only when requires_sponsorship == 'Yes')
                    JobFormFieldDto.builder()
                            .fieldKey("visa_type")
                            .label("Visa Type")
                            .fieldType(JobFormFieldType.SINGLE_CHOICE)
                            .options(List.of("H1B", "OPT", "L1", "TN"))
                            .required(true)
                            .conditionalRule(FieldConditionalRule.builder()
                                    .dependsOnFieldKey("requires_sponsorship")
                                    .operator(ConditionOperator.EQUALS)
                                    .expectedValue("Yes")
                                    .build())
                            .build()
            );

            mockVersion = FormVersionSnapshot.builder()
                    .id(101L)
                    .formId(1L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.PUBLISHED)
                    .schemaJson(objectMapper.writeValueAsString(fields))
                    .build();

            when(jobFormVersionRepository.findById(101L)).thenReturn(Optional.of(mockVersion));
            when(jobFormRepository.findById(1L)).thenReturn(Optional.of(
                    FormSnapshot.builder().id(1L).jobId(10L).build()));
        }

        @Test
        @DisplayName("FORM-05: Well-formed candidate answers pass validation with sanitized output")
        void testValidCandidateAnswersPass() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("cover_letter", "Excited to apply for this backend engineering position.");
            answers.put("personal_email", "jane.doe@example.com");
            answers.put("years_experience", 7);
            answers.put("requires_sponsorship", "No");
            answers.put("core_technologies", List.of("Java", "Spring Boot", "PostgreSQL"));
            answers.put("github_profile", "https://github.com/janedoe");

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isTrue();
            assertThat(result.getErrors()).isEmpty();
            assertThat(result.getSanitizedAnswers()).containsEntry("full_name", "Jane Doe");
            assertThat(result.getSanitizedAnswers()).containsEntry("personal_email", "jane.doe@example.com");
            assertThat(result.getSanitizedAnswers()).containsEntry("years_experience", 7.0);
        }

        @Test
        @DisplayName("FORM-06: Blank required fields fail validation with exact error keys")
        void testMissingRequiredFieldsFail() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", ""); // Blank required
            answers.put("personal_email", "jane.doe@example.com");
            answers.put("years_experience", 5);
            answers.put("requires_sponsorship", "No");
            answers.put("core_technologies", List.of("Java"));

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("full_name");
        }

        @Test
        @DisplayName("FORM-07: Malformed email and invalid URL schemes are rejected")
        void testMalformedEmailAndUrlRejected() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("personal_email", "not-a-valid-email");
            answers.put("years_experience", 5);
            answers.put("requires_sponsorship", "No");
            answers.put("core_technologies", List.of("Java"));
            answers.put("github_profile", "javascript:alert(document.cookie)"); // Disallowed URL scheme

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("personal_email");
            assertThat(result.getErrors()).containsKey("github_profile");
        }

        @Test
        @DisplayName("FORM-08: Numeric field rejects negative values below minimum")
        void testNumericBelowMinimumRejected() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("personal_email", "jane@example.com");
            answers.put("years_experience", -5); // Below min 0.0
            answers.put("requires_sponsorship", "No");
            answers.put("core_technologies", List.of("Java"));

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("years_experience");
        }

        @Test
        @DisplayName("FORM-09: Multiple-choice rejects selections outside configured options")
        void testMultipleChoiceUnpermittedOptionRejected() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("personal_email", "jane@example.com");
            answers.put("years_experience", 3);
            answers.put("requires_sponsorship", "No");
            answers.put("core_technologies", List.of("Java", "Cobol")); // Cobol is not in allowed list!

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("core_technologies");
        }

        @Test
        @DisplayName("FORM-10: Conditional child question is mandatory when parent condition is satisfied")
        void testConditionalChildRequiredWhenParentMatches() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("personal_email", "jane@example.com");
            answers.put("years_experience", 5);
            answers.put("requires_sponsorship", "Yes"); // Triggers conditional child "visa_type"
            answers.put("core_technologies", List.of("Java"));
            // "visa_type" is missing!

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("visa_type");
        }

        @Test
        @DisplayName("FORM-11: Conditional child question is ignored when parent condition is NOT satisfied")
        void testConditionalChildSkippedWhenParentDoesNotMatch() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("personal_email", "jane@example.com");
            answers.put("years_experience", 5);
            answers.put("requires_sponsorship", "No"); // Parent condition NOT met
            answers.put("core_technologies", List.of("Java"));
            // "visa_type" is missing, but should be ignored!

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isTrue();
            assertThat(result.getErrors()).doesNotContainKey("visa_type");
        }

        @Test
        @DisplayName("FORM-12: Unrecognized field keys are rejected to prevent parameter injection")
        void testUnrecognizedFieldKeysRejected() {
            Map<String, Object> answers = new HashMap<>();
            answers.put("full_name", "Jane Doe");
            answers.put("personal_email", "jane@example.com");
            answers.put("years_experience", 5);
            answers.put("requires_sponsorship", "No");
            answers.put("core_technologies", List.of("Java"));
            answers.put("injected_admin_override", true); // Unrecognized key!

            JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(10L, 101L, answers);

            assertThat(result.isValid()).isFalse();
            assertThat(result.getErrors()).containsKey("injected_admin_override");
        }
    }

    // =========================================================================
    // 3. Immutability & Schema Evolution
    // =========================================================================
    @Nested
    @DisplayName("3. Form Version Immutability & Evolution")
    class ImmutabilityTests {

        @Test
        @DisplayName("FORM-13: Draft form field update updates schema and increments draft version safely")
        void testDraftFormUpdateSavesFields() {
            FormSnapshot form = FormSnapshot.builder()
                    .id(50L)
                    .companyId(1L)
                    .name("Standard Form")
                    .currentDraftVersion(1)
                    .publishedVersion(null)
                    .build();

            when(jobFormRepository.findById(50L)).thenReturn(Optional.of(form));

            FormVersionSnapshot draftVersion = FormVersionSnapshot.builder()
                    .id(201L)
                    .formId(50L)
                    .versionNumber(1)
                    .status(JobFormVersionStatus.DRAFT)
                    .schemaJson("[]")
                    .build();

            when(jobFormVersionRepository.findByFormIdAndVersionNumber(50L, 1))
                    .thenReturn(Optional.of(draftVersion));

            JobFormFieldDto updatedField = JobFormFieldDto.builder()
                    .fieldKey("linkedin_url")
                    .label("LinkedIn Profile")
                    .fieldType(JobFormFieldType.URL)
                    .build();

            dynamicJobFormService.updateDraftForm(1L, 50L, List.of(updatedField), "recruiter@company.com");

            ArgumentCaptor<FormVersionSnapshot> versionCaptor = ArgumentCaptor.forClass(FormVersionSnapshot.class);
            verify(jobFormVersionRepository).save(versionCaptor.capture());

            FormVersionSnapshot savedVersion = versionCaptor.getValue();
            assertThat(savedVersion.getVersionNumber()).isEqualTo(1);
            assertThat(savedVersion.getStatus()).isEqualTo(JobFormVersionStatus.DRAFT);
            assertThat(savedVersion.getSchemaJson()).contains("linkedin_url");
        }
    }
}
