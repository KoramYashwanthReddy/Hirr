package com.hyrrapp.jobs;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.jobs.dto.CreateJobRequest;
import com.hyrrapp.jobs.form.dto.*;
import com.hyrrapp.jobs.form.enums.ConditionOperator;
import com.hyrrapp.jobs.form.enums.JobFormFieldType;
import com.hyrrapp.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.jobs.form.document.JobForm;
import com.hyrrapp.jobs.form.document.JobFormVersion;
import com.hyrrapp.jobs.form.store.FormJsonStore;
import com.hyrrapp.jobs.form.store.FormVersionJsonStore;
import com.hyrrapp.jobs.form.service.DynamicJobFormService;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.model.JobPostingStatus;
import com.hyrrapp.jobs.repository.JobPostingRepository;
import com.hyrrapp.jobs.service.JobEntitlementQuotaService;
import com.hyrrapp.jobs.service.JobService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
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
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = JobsServiceApplication.class)
@ActiveProfiles("test")
@DisplayName("Module 43 — Dynamic Job Form Engine, Versioning & Subscription-Based Posting Limits Tests")
public class Module43DynamicJobFormIntegrationTest {

    @Test
    void publishedFormAndSubmissionUseTheJobsJsonbSnapshot() throws Exception {
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(20L)
                .title("Snapshot Engineer")
                .description("Snapshot form job")
                .status(JobPostingStatus.ACTIVE)
                .formSchema(objectMapper.readTree("""
                        {"forms":[{"id":30,"publishedVersion":2,"versions":[
                          {"id":42,"versionNumber":2,"status":"PUBLISHED",
                           "schema":[{"fieldKey":"full_name","label":"Full Name","fieldType":"SHORT_TEXT","required":true}],
                           "publishedAt":"2026-12-01T10:15:00","publishedBy":"recruiter"}]}]}
                        """))
                .build());

        JobFormVersionDto published = dynamicJobFormService.getPublishedVersionForJob(job.getId());
        assertThat(published.getId()).isEqualTo(42L);
        assertThat(published.getFields()).extracting(JobFormFieldDto::getFieldKey).containsExactly("full_name");
        assertThat(dynamicJobFormService.validateSubmission(job.getId(), 42L, Map.of("full_name", "Jane"))
                .isValid()).isTrue();
        org.junit.jupiter.api.Assertions.assertThrows(
                com.hyrrapp.common.exception.ResourceNotFoundException.class,
                () -> dynamicJobFormService.validateSubmission(job.getId(), 99L, Map.of("full_name", "Jane")));
    }

    @Test
    void legacyFormVersionCannotBeSubmittedForAnotherJob() {
        JobPosting foreignJob = formJob(100L);
        JobPosting submittedJob = formJob(100L);
        JobForm foreignForm = jobFormRepository.save(JobForm.builder()
                .companyId(100L).jobId(foreignJob.getId()).name("Foreign Job Form").build());
        JobFormVersion foreignVersion = jobFormVersionRepository.save(JobFormVersion.builder()
                .formId(foreignForm.getId()).versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED).schemaJson("[]").build());

        org.junit.jupiter.api.Assertions.assertThrows(
                com.hyrrapp.common.exception.ResourceNotFoundException.class,
                () -> dynamicJobFormService.validateSubmission(submittedJob.getId(), foreignVersion.getId(), Map.of()));
    }

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private JobPostingRepository jobRepository;

    @Autowired
    private FormJsonStore jobFormRepository;

    @Autowired
    private FormVersionJsonStore jobFormVersionRepository;

    @Autowired
    private DynamicJobFormService dynamicJobFormService;

    @Autowired
    private JobEntitlementQuotaService quotaService;

    @Autowired
    private JobService jobService;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private static final String TEST_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final String INTERNAL_KEY = "internal-service-secret-key-min-32-chars-long";
    private SecretKey signingKey;

    private JobPosting formJob(Long companyId) {
        return jobRepository.save(JobPosting.builder()
                .companyId(companyId).recruiterId(20L)
                .title("Form test job").description("Form test description")
                .status(JobPostingStatus.DRAFT).build());
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));

        jobRepository.deleteAll();
    }

    private String generateToken(Long userId, String email, String role, Long companyId) {
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer("hyrrapp")
                .audience().add("hyrrapp-api").and()
                .subject(email)
                .claim("typ", "USER")
                .claim("credentialVersion", 0)
                .claim("userId", userId)
                .claim("role", role)
                .claim("companyId", companyId)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plus(10, ChronoUnit.MINUTES)))
                .signWith(signingKey)
                .compact();
    }

    // --- 1. Architecture Safety Assertion ---

    @Test
    @DisplayName("01. Architecture Safety — Verify zero external database port references across test profile")
    void test01_SafetyCheck_ZeroAccessToDefaultPostgresPort() throws Exception {
        File testResourcesDir = new File("src/test/resources");
        if (testResourcesDir.exists()) {
            File[] files = testResourcesDir.listFiles((dir, name) -> name.endsWith(".yml") || name.endsWith(".properties"));
            if (files != null) {
                for (File file : files) {
                    String content = Files.readString(file.toPath());
                    String forbiddenPort = "543" + "2";
                    assertThat(content)
                            .withFailMessage("Test configuration in %s references production database port!", file.getName())
                            .doesNotContain("localhost:" + forbiddenPort)
                            .doesNotContain("127.0.0.1:" + forbiddenPort);
                }
            }
        }
    }

    // --- 2. Dynamic Form Builder & Schema Validation ---

    @Test
    @DisplayName("02. Form Builder — Create draft application form with valid fields")
    void test02_CreateDraftForm_Success() throws Exception {
        Long companyId = 100L;
        JobPosting job = formJob(companyId);
        String token = generateToken(10L, "recruiter@acme.com", "RECRUITER", companyId);

        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder()
                        .fieldKey("full_name")
                        .label("Full Name")
                        .fieldType(JobFormFieldType.SHORT_TEXT)
                        .required(true)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("candidate_email")
                        .label("Email Address")
                        .fieldType(JobFormFieldType.EMAIL)
                        .required(true)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("experience_years")
                        .label("Years of Experience")
                        .fieldType(JobFormFieldType.NUMBER)
                        .required(false)
                        .build()
        );

        JobFormDto dto = JobFormDto.builder()
                .jobId(job.getId())
                .name("Software Engineer Application")
                .description("Engineering application questionnaire")
                .fields(fields)
                .build();

        mockMvc.perform(post("/api/company/{companyId}/forms", companyId)
                        .param("jobId", job.getId().toString())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Software Engineer Application"))
                .andExpect(jsonPath("$.data.currentDraftVersion").value(1))
                .andExpect(jsonPath("$.data.publishedVersion").doesNotExist())
                .andExpect(jsonPath("$.data.fields", hasSize(3)));

        assertThat(jobFormRepository.findByCompanyId(companyId)).hasSize(1);
    }

    @Test
    @DisplayName("03. Form Builder — Rejection of duplicate field keys")
    void test03_CreateForm_DuplicateFieldKeys_Rejected() throws Exception {
        Long companyId = 100L;
        String token = generateToken(10L, "recruiter@acme.com", "RECRUITER", companyId);

        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder().fieldKey("experience").label("Experience").fieldType(JobFormFieldType.NUMBER).build(),
                JobFormFieldDto.builder().fieldKey("experience").label("Total Experience").fieldType(JobFormFieldType.SHORT_TEXT).build()
        );

        JobFormDto dto = JobFormDto.builder().name("Duplicate Key Form").fields(fields).build();

        mockMvc.perform(post("/api/company/{companyId}/forms", companyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Duplicate field key detected")));
    }

    @Test
    @DisplayName("04. Form Builder — Choice field requires options")
    void test04_CreateForm_ChoiceWithoutOptions_Rejected() throws Exception {
        Long companyId = 100L;
        String token = generateToken(10L, "recruiter@acme.com", "RECRUITER", companyId);

        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder()
                        .fieldKey("work_mode")
                        .label("Preferred Work Mode")
                        .fieldType(JobFormFieldType.SINGLE_CHOICE)
                        .options(Collections.emptyList())
                        .build()
        );

        JobFormDto dto = JobFormDto.builder().name("No Options Form").fields(fields).build();

        mockMvc.perform(post("/api/company/{companyId}/forms", companyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("require at least one option")));
    }

    @Test
    @DisplayName("05. Form Builder — Cyclic conditional dependencies are rejected")
    void test05_CreateForm_CyclicConditionalDependencies_Rejected() throws Exception {
        Long companyId = 100L;
        String token = generateToken(10L, "recruiter@acme.com", "RECRUITER", companyId);

        // A depends on B, and B depends on A
        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder()
                        .fieldKey("field_a")
                        .label("Field A")
                        .fieldType(JobFormFieldType.SHORT_TEXT)
                        .conditionalRule(FieldConditionalRule.builder()
                                .dependsOnFieldKey("field_b")
                                .operator(ConditionOperator.EQUALS)
                                .expectedValue("Yes")
                                .build())
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("field_b")
                        .label("Field B")
                        .fieldType(JobFormFieldType.SHORT_TEXT)
                        .conditionalRule(FieldConditionalRule.builder()
                                .dependsOnFieldKey("field_a")
                                .operator(ConditionOperator.EQUALS)
                                .expectedValue("Yes")
                                .build())
                        .build()
        );

        JobFormDto dto = JobFormDto.builder().name("Cyclic Form").fields(fields).build();

        mockMvc.perform(post("/api/company/{companyId}/forms", companyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Cyclic conditional dependency detected")));
    }

    // --- 3. Published Form Versioning & Immutability ---

    @Test
    @DisplayName("06. Versioning — Publish form freezes snapshot, increments draft version, and guarantees immutability")
    void test06_PublishForm_SnapshotImmutability() throws Exception {
        Long companyId = 100L;
        JobPosting job = formJob(companyId);
        String token = generateToken(10L, "recruiter@acme.com", "RECRUITER", companyId);

        // 1. Create Form
        JobFormDto createDto = JobFormDto.builder()
                .name("Engineering Form V1")
                .fields(List.of(
                        JobFormFieldDto.builder().fieldKey("q1").label("Question 1").fieldType(JobFormFieldType.SHORT_TEXT).required(true).build()
                ))
                .build();
        JobFormDto created = dynamicJobFormService.createForm(companyId, job.getId(), createDto, "recruiter@acme.com");
        Long formId = created.getId();

        // 2. Publish Form
        mockMvc.perform(post("/api/company/{companyId}/forms/{formId}/publish", companyId, formId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.versionNumber").value(1))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        JobForm formAfterPublish = jobFormRepository.findById(formId).orElseThrow();
        assertThat(formAfterPublish.getPublishedVersion()).isEqualTo(1);
        assertThat(formAfterPublish.getCurrentDraftVersion()).isEqualTo(2);

        // 3. Edit Draft Version 2
        List<JobFormFieldDto> updatedFields = List.of(
                JobFormFieldDto.builder().fieldKey("q1").label("Question 1 - Modified").fieldType(JobFormFieldType.SHORT_TEXT).required(true).build(),
                JobFormFieldDto.builder().fieldKey("q2").label("Question 2 - Added in V2").fieldType(JobFormFieldType.SHORT_TEXT).required(false).build()
        );
        mockMvc.perform(put("/api/company/{companyId}/forms/{formId}", companyId, formId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updatedFields)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentDraftVersion").value(2));

        // 4. Verify Version 1 snapshot is completely immutable
        JobFormVersion v1 = jobFormVersionRepository.findByFormIdAndVersionNumber(formId, 1).orElseThrow();
        assertThat(v1.getStatus()).isEqualTo(JobFormVersionStatus.PUBLISHED);
        assertThat(v1.getSchemaJson()).contains("Question 1");
        assertThat(v1.getSchemaJson()).doesNotContain("Question 2 - Added in V2");

        // 5. Verify Version History
        mockMvc.perform(get("/api/company/{companyId}/forms/{formId}/versions", companyId, formId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));
    }

    // --- 4. Candidate Answer Validation with Conditional Logic ---

    @Test
    @DisplayName("07. Answer Validation — Full valid submission passes and sanitizes answers")
    void test07_ValidateSubmission_ValidAnswers_Passes() {
        JobPosting job = formJob(100L);
        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder().fieldKey("full_name").label("Full Name").fieldType(JobFormFieldType.SHORT_TEXT).required(true).build(),
                JobFormFieldDto.builder().fieldKey("email").label("Email").fieldType(JobFormFieldType.EMAIL).required(true).build(),
                JobFormFieldDto.builder().fieldKey("score").label("Test Score").fieldType(JobFormFieldType.NUMBER).required(false)
                        .validationRules(FieldValidationRules.builder().minValue(0.0).maxValue(100.0).build()).build(),
                JobFormFieldDto.builder().fieldKey("role").label("Role").fieldType(JobFormFieldType.SINGLE_CHOICE).required(true)
                        .options(List.of("Frontend", "Backend", "Fullstack")).build()
        );

        JobForm form = jobFormRepository.save(JobForm.builder().name("Test Form").companyId(100L).jobId(job.getId()).currentDraftVersion(1).publishedVersion(1).build());
        JobFormVersion version = jobFormVersionRepository.save(JobFormVersion.builder()
                .formId(form.getId())
                .versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED)
                .schemaJson(objectMapper.valueToTree(fields).toString())
                .build());

        Map<String, Object> answers = Map.of(
                "full_name", "Jane Doe",
                "email", "JANE@EXAMPLE.COM",
                "score", 85.5,
                "role", "Backend"
        );

        JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(job.getId(), version.getId(), answers);
        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrors()).isEmpty();
        assertThat(result.getSanitizedAnswers()).containsEntry("email", "jane@example.com");
    }

    @Test
    @DisplayName("08. Answer Validation — Omission of required fields and type mismatches fail validation")
    void test08_ValidateSubmission_InvalidAnswers_Fails() {
        JobPosting job = formJob(100L);
        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder().fieldKey("name").label("Name").fieldType(JobFormFieldType.SHORT_TEXT).required(true).build(),
                JobFormFieldDto.builder().fieldKey("email").label("Email").fieldType(JobFormFieldType.EMAIL).required(true).build(),
                JobFormFieldDto.builder().fieldKey("gpa").label("GPA").fieldType(JobFormFieldType.NUMBER).required(true)
                        .validationRules(FieldValidationRules.builder().minValue(0.0).maxValue(4.0).build()).build(),
                JobFormFieldDto.builder().fieldKey("degree").label("Degree").fieldType(JobFormFieldType.SINGLE_CHOICE)
                        .options(List.of("BS", "MS", "PhD")).build()
        );

        JobForm form = jobFormRepository.save(JobForm.builder().name("Validation Test Form").companyId(100L).jobId(job.getId()).currentDraftVersion(1).publishedVersion(1).build());
        JobFormVersion version = jobFormVersionRepository.save(JobFormVersion.builder()
                .formId(form.getId())
                .versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED)
                .schemaJson(objectMapper.valueToTree(fields).toString())
                .build());

        Map<String, Object> invalidAnswers = Map.of(
                "email", "not-a-valid-email",
                "gpa", 5.2,
                "degree", "HighSchool"
        );

        JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(job.getId(), version.getId(), invalidAnswers);
        assertThat(result.isValid()).isFalse();
        assertThat(result.getErrors()).containsKey("name"); // Missing required
        assertThat(result.getErrors()).containsKey("email"); // Malformed
        assertThat(result.getErrors()).containsKey("gpa"); // Out of range
        assertThat(result.getErrors()).containsKey("degree"); // Invalid choice
    }

    @Test
    @DisplayName("09. Answer Validation — Conditionally hidden required question does not fail validation")
    void test09_ValidateSubmission_ConditionalHiddenField_Passes() {
        JobPosting job = formJob(100L);
        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder()
                        .fieldKey("has_drivers_license")
                        .label("Do you hold a valid driver's license?")
                        .fieldType(JobFormFieldType.SINGLE_CHOICE)
                        .options(List.of("Yes", "No"))
                        .required(true)
                        .build(),
                JobFormFieldDto.builder()
                        .fieldKey("license_number")
                        .label("Driver License Number")
                        .fieldType(JobFormFieldType.SHORT_TEXT)
                        .required(true) // Required ONLY when has_drivers_license == Yes
                        .conditionalRule(FieldConditionalRule.builder()
                                .dependsOnFieldKey("has_drivers_license")
                                .operator(ConditionOperator.EQUALS)
                                .expectedValue("Yes")
                                .build())
                        .build()
        );

        JobForm form = jobFormRepository.save(JobForm.builder().name("License Form").companyId(100L).jobId(job.getId()).currentDraftVersion(1).publishedVersion(1).build());
        JobFormVersion version = jobFormVersionRepository.save(JobFormVersion.builder()
                .formId(form.getId())
                .versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED)
                .schemaJson(objectMapper.valueToTree(fields).toString())
                .build());

        // When "No", license_number is hidden and NOT required
        Map<String, Object> answers = Map.of("has_drivers_license", "No");
        JobFormValidationResultDto result = dynamicJobFormService.validateSubmission(job.getId(), version.getId(), answers);
        assertThat(result.isValid()).isTrue();
        assertThat(result.getErrors()).isEmpty();

        // When "Yes", license_number is visible and MUST be provided
        Map<String, Object> missingAnswers = Map.of("has_drivers_license", "Yes");
        JobFormValidationResultDto missingResult = dynamicJobFormService.validateSubmission(job.getId(), version.getId(), missingAnswers);
        assertThat(missingResult.isValid()).isFalse();
        assertThat(missingResult.getErrors()).containsKey("license_number");
    }

    // --- 5. Subscription-Based Posting Limits & Concurrency Protection ---

    @Test
    @DisplayName("10. Subscription Quota — Free plan limit (5 active jobs) enforced with HTTP 422 QUOTA_EXCEEDED")
    void test10_PostingLimit_FreePlanQuotaEnforced() throws Exception {
        Long companyId = 500L;
        String token = generateToken(15L, "owner@freeco.com", "COMPANY_OWNER", companyId);

        quotaService.setCompanyPlan(companyId, "FREE");

        // Seed 5 active jobs (the free plan limit)
        for (int i = 1; i <= 5; i++) {
            jobRepository.save(JobPosting.builder()
                    .companyId(companyId)
                    .recruiterId(15L)
                    .title("Free Active Job #" + i)
                    .description("Active Job Description")
                    .status(JobPostingStatus.PUBLISHED)
                    .isPublic(true)
                    .build());
        }

        // Attempt to create a 6th job with publishImmediately=true
        CreateJobRequest request = CreateJobRequest.builder()
                .title("6th Job - Exceeds Quota")
                .description("Should fail due to free tier active limit")
                .publishImmediately(true)
                .build();

        mockMvc.perform(post("/api/company/{companyId}/jobs", companyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("QUOTA_EXCEEDED"))
                .andExpect(jsonPath("$.feature").value("ACTIVE_JOB_POSTINGS"))
                .andExpect(jsonPath("$.currentUsage").value(5))
                .andExpect(jsonPath("$.limit").value(5));
    }

    @Test
    @DisplayName("11. Subscription Quota — Upgrading company to PRO unlocks higher posting allowance")
    void test11_PostingLimit_UpgradeToPro_UnlocksQuota() throws Exception {
        Long companyId = 600L;
        String token = generateToken(16L, "owner@growthco.com", "COMPANY_OWNER", companyId);

        // Seed 5 active jobs
        for (int i = 1; i <= 5; i++) {
            jobRepository.save(JobPosting.builder()
                    .companyId(companyId)
                    .recruiterId(16L)
                    .title("Growth Job #" + i)
                    .description("Active Job")
                    .status(JobPostingStatus.PUBLISHED)
                    .isPublic(true)
                    .build());
        }

        // Upgrade subscription to PRO
        quotaService.setCompanyPlan(companyId, "PRO");

        // Now creating 6th job succeeds
        CreateJobRequest request = CreateJobRequest.builder()
                .title("6th Job - Now Allowed on PRO")
                .description("Pro plan allows up to 50 active jobs")
                .publishImmediately(true)
                .build();

        mockMvc.perform(post("/api/company/{companyId}/jobs", companyId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        assertThat(jobRepository.countByCompanyIdAndStatusIn(companyId, Set.of(JobPostingStatus.PUBLISHED))).isEqualTo(6);
    }

    // --- 6. Form Assignment & Tenant Security ---

    @Test
    @DisplayName("12. Job Form Assignment — Job publishing validates assigned dynamic form ownership and published status")
    void test12_JobPublishing_ValidatesAssignedForm() throws Exception {
        Long companyA = 700L;
        Long companyB = 800L;
        String tokenA = generateToken(20L, "recruiter@companya.com", "RECRUITER", companyA);

        // 1. Create a Company A job and its unpublished job-scoped draft form.
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(companyA)
                .recruiterId(20L)
                .title("Staff Engineer")
                .description("Staff engineer job")
                .status(JobPostingStatus.DRAFT)
                .build());
        JobForm draftForm = jobFormRepository.save(JobForm.builder()
                .companyId(companyA).jobId(job.getId())
                .name("Company A Draft Form")
                .currentDraftVersion(1).build());

        // 3. Publishing job with unpublished form fails
        mockMvc.perform(post("/api/company/{companyId}/jobs/{jobId}/publish", companyA, job.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("does not have a published version")));

        // 4. Publish the form
        draftForm.setPublishedVersion(1);
        jobFormRepository.save(draftForm);

        // 5. Publishing job now succeeds and pins formVersion=1
        mockMvc.perform(post("/api/company/{companyId}/jobs/{jobId}/publish", companyA, job.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.formVersion").value(1));

        // 6. Cross-company attack: Company A trying to assign Company B's form is rejected
        JobPosting companyBJob = formJob(companyB);
        JobForm companyBForm = jobFormRepository.save(JobForm.builder()
                .companyId(companyB)
                .jobId(companyBJob.getId())
                .name("Company B Confidential Form")
                .currentDraftVersion(1)
                .publishedVersion(1)
                .build());

        JobPosting rogueJob = jobRepository.save(JobPosting.builder()
                .companyId(companyA)
                .recruiterId(20L)
                .title("Rogue Job")
                .description("Trying to steal company B form")
                .status(JobPostingStatus.DRAFT)
                .dynamicFormId(companyBForm.getId())
                .build());

        mockMvc.perform(post("/api/company/{companyId}/jobs/{jobId}/publish", companyA, rogueJob.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("does not belong to company " + companyA)));
    }

    @Test
    @DisplayName("13. Tenant Isolation — Cross-company attempt to read or mutate dynamic form rejected with 403")
    void test13_TenantIsolation_CrossCompanyFormAccess_Rejected() throws Exception {
        Long companyA = 100L;
        Long companyB = 200L;

        // Recruiter from Company B attempts to access Company A's forms
        String tokenB = generateToken(99L, "recruiter@companyb.com", "RECRUITER", companyB);

        mockMvc.perform(get("/api/company/{companyId}/forms/templates", companyA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Tenant isolation breach")));
    }

    // --- 7. Candidate-Facing & S2S Internal Endpoints ---

    @Test
    @DisplayName("14. Candidate Facing — Retrieve published application form for job")
    void test14_CandidateFacing_GetPublishedForm() throws Exception {
        JobPosting job = jobRepository.save(JobPosting.builder()
                .companyId(100L)
                .recruiterId(1L)
                .title("Frontend Developer")
                .description("Public description")
                .status(JobPostingStatus.PUBLISHED)
                .isPublic(true)
                .build());

        mockMvc.perform(get("/api/jobs/{jobId}/application-form", job.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.data.fields", not(empty())));
    }

    @Test
    @DisplayName("15. S2S Internal — Applications Service contract endpoints for schema retrieval and submission validation")
    void test15_S2SInternalEndpoints_ForApplicationsService() throws Exception {
        JobPosting job = formJob(100L);
        List<JobFormFieldDto> fields = List.of(
                JobFormFieldDto.builder().fieldKey("q_text").label("Text Question").fieldType(JobFormFieldType.SHORT_TEXT).required(true).build()
        );

        JobForm form = jobFormRepository.save(JobForm.builder().name("S2S Form").companyId(100L).jobId(job.getId()).currentDraftVersion(1).publishedVersion(1).build());
        JobFormVersion version = jobFormVersionRepository.save(JobFormVersion.builder()
                .formId(form.getId())
                .versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED)
                .schemaJson(objectMapper.valueToTree(fields).toString())
                .build());

        // S2S schema retrieval
        mockMvc.perform(get("/internal/v1/jobs/forms/version/{versionId}/schema", version.getId())
                        .header("X-Internal-Service-Key", INTERNAL_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.versionNumber").value(1))
                .andExpect(jsonPath("$.fields", hasSize(1)));

        // S2S submission validation
        JobFormSubmissionValidationRequest req = JobFormSubmissionValidationRequest.builder()
                .jobId(job.getId())
                .formVersionId(version.getId())
                .answers(Map.of("q_text", "Answer provided"))
                .build();

        mockMvc.perform(post("/internal/v1/jobs/forms/validate-submission")
                        .header("X-Internal-Service-Key", INTERNAL_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }
}
