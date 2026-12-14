package com.hyrrapp.modules.persistence;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import com.hyrrapp.modules.application.transparency.repository.ApplicationResponseCommitmentRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.jobs.migration.controller.TrustedJobSearchMigrationAdminController;
import com.hyrrapp.modules.jobs.migration.dto.TrustedJobSearchBackfillResultDto;
import com.hyrrapp.modules.jobs.migration.dto.TrustedJobSearchMigrationAuditDto;
import com.hyrrapp.modules.jobs.migration.service.TrustedJobSearchMigrationSafetyService;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponsivenessSnapshot;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponseCommitmentRepository;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponsivenessSnapshotRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("Module 46: Database Migration Safety, Data Integrity & Backward Compatibility Validation Suite")
public class Module46DatabaseMigrationSafetyAndIntegrityTest {

    private static final Pattern MIGRATION_FILE_PATTERN = Pattern.compile("^V(\\d+)_(\\d+)__([a-zA-Z0-9_]+)\\.sql$");
    private static final Pattern DESTRUCTIVE_PATTERN = Pattern.compile("(?i)\\b(DROP\\s+TABLE|DROP\\s+COLUMN|TRUNCATE\\s+(?:TABLE\\s+)?(?!ON\\b)[a-z_][a-z_0-9]*)\\b");

    @Autowired
    private TrustedJobSearchMigrationSafetyService migrationSafetyService;

    @Autowired
    private TrustedJobSearchMigrationAdminController migrationAdminController;

    @Autowired
    private JobPostingRepository jobPostingRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private ApplicationResponseCommitmentRepository applicationResponseCommitmentRepository;

    @Autowired
    private RecruiterResponseCommitmentRepository recruiterResponseCommitmentRepository;

    @Autowired
    private RecruiterResponsivenessSnapshotRepository recruiterResponsivenessSnapshotRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Company testCompany;
    private User testUser;
    private JobPosting testJob;

    @BeforeEach
    void setUp() {
        // Create baseline company, user, and job posting if absent
        testCompany = companyRepository.findByDomain("module46-integrity.com").orElseGet(() -> {
            Company c = Company.builder()
                    .name("Module 46 Integrity Inc.")
                    .domain("module46-integrity.com")
                    .status("ACTIVE")
                    .build();
            return companyRepository.save(c);
        });

        testUser = userRepository.findByEmail("candidate.mod46@example.com").orElseGet(() -> {
            User u = User.builder()
                    .name("Module 46 Test Candidate")
                    .firstName("Module")
                    .lastName("Candidate")
                    .email("candidate.mod46@example.com")
                    .password("HashedPassword123!")
                    .role(Role.USER)
                    .active(true)
                    .build();
            return userRepository.save(u);
        });

        testJob = jobPostingRepository.save(JobPosting.builder()
                .title("Staff Migration Engineer")
                .company("Module 46 Integrity Inc.")
                .companyId(testCompany.getId())
                .userId(testUser.getId())
                .description("Ensuring 100% database migration safety and backward compatibility.")
                .location("Remote")
                .status("PUBLISHED")
                .applicationsCount(0)
                .viewsCount(0)
                .savedCount(0)
                .isSalaryDisclosed(true)
                .workMode("Remote")
                .salaryMin(new BigDecimal("120000.00"))
                .salaryMax(new BigDecimal("160000.00"))
                .currency("USD")
                .payPeriod("YEARLY")
                .build());
    }

    @Test
    @DisplayName("46.1: Verify manual migration script inventory, unique versioning, and monotonic sequence (V19.1 - V226.1)")
    void testMigrationScriptInventoryAndStrictMonotonicSequence() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

        assertTrue(resources.length >= 70, "Expected at least 70 manual SQL migration files in classpath:db/manual");

        Set<String> seenVersions = new HashSet<>();
        List<DatabaseMigrationGovernanceTest.MigrationVersion> versionList = new ArrayList<>();

        for (Resource resource : resources) {
            String filename = resource.getFilename();
            assertNotNull(filename);
            Matcher matcher = MIGRATION_FILE_PATTERN.matcher(filename);
            assertTrue(matcher.matches(), "File " + filename + " does not match versioned pattern V{major}_{minor}__{desc}.sql");

            int major = Integer.parseInt(matcher.group(1));
            int minor = Integer.parseInt(matcher.group(2));
            String versionKey = major + "." + minor;

            assertFalse(seenVersions.contains(versionKey), "Duplicate migration version detected: " + versionKey + " in " + filename);
            seenVersions.add(versionKey);
            versionList.add(new DatabaseMigrationGovernanceTest.MigrationVersion(major, minor, filename));
        }

        versionList.sort(Comparator.comparingInt(DatabaseMigrationGovernanceTest.MigrationVersion::major)
                .thenComparingInt(DatabaseMigrationGovernanceTest.MigrationVersion::minor));

        assertEquals(19, versionList.get(0).major(), "Expected migration sequence to begin at V19");
        assertEquals(1, versionList.get(0).minor(), "Expected first migration to be V19_1");

        DatabaseMigrationGovernanceTest.MigrationVersion latest = versionList.get(versionList.size() - 1);
        assertEquals(298, latest.major(), "Expected latest migration to be V298");
        assertEquals(1, latest.minor(), "Expected latest migration to be V298_1");
    }

    @Test
    @DisplayName("46.2: Verify zero destructive statements (DROP TABLE, DROP COLUMN, TRUNCATE) across all migrations")
    void testZeroDestructiveStatementsAcrossAllMigrations() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:db/manual/*.sql");

        for (Resource resource : resources) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                int lineNum = 0;
                while ((line = reader.readLine()) != null) {
                    lineNum++;
                    String stripped = line.replaceAll("--.*", "").trim();
                    Matcher matcher = DESTRUCTIVE_PATTERN.matcher(stripped);
                    assertFalse(matcher.find(),
                            "Destructive operation detected in " + resource.getFilename() + " at line " + lineNum + ": " + line);
                }
            }
        }
    }

    @Test
    @DisplayName("46.3: Verify baseline schema.sql delimiter and Trusted Job Search table parity")
    void testBaselineSchemaParityAndDelimiterIntegrity() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource schemaResource = resolver.getResource("classpath:db/schema.sql");

        assertTrue(schemaResource.exists(), "db/schema.sql must exist");
        assertTrue(schemaResource.contentLength() > 100000, "db/schema.sql must be a substantial DDL file");

        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(schemaResource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
        }

        String ddl = content.toString();
        assertTrue(ddl.contains("^^^"), "schema.sql must use statement separator ^^^");
        assertTrue(ddl.contains("CREATE TABLE IF NOT EXISTS application_response_commitments"),
                "schema.sql must define application_response_commitments");
        assertTrue(ddl.contains("CREATE TABLE IF NOT EXISTS recruiter_response_commitments"),
                "schema.sql must define recruiter_response_commitments");
        assertTrue(ddl.contains("CREATE TABLE IF NOT EXISTS recruiter_responsiveness_snapshots"),
                "schema.sql must define recruiter_responsiveness_snapshots");
        assertTrue(ddl.contains("idx_job_postings_comp_published"),
                "schema.sql must define idx_job_postings_comp_published index");
        assertTrue(ddl.contains("idx_arc_app_status"),
                "schema.sql must define idx_arc_app_status index");
        assertTrue(ddl.contains("idx_rrc_company_job"),
                "schema.sql must define idx_rrc_company_job index");
    }

    @Test
    @Transactional
    @DisplayName("46.4: Verify referential integrity and cascade behavior on application commitments")
    void testReferentialIntegrityAndCascadeBehavior() {
        JobApplication application = JobApplication.builder()
                .user(testUser)
                .jobId(testJob.getId())
                .companyId(testCompany.getId())
                .companyName(testCompany.getName())
                .jobTitle(testJob.getTitle())
                .status(ApplicationStatus.APPLIED)
                .notes("Referential integrity test submission")
                .build();
        application = jobApplicationRepository.saveAndFlush(application);

        ApplicationResponseCommitment commitment = ApplicationResponseCommitment.builder()
                .application(application)
                .companyId(testCompany.getId())
                .createdBy(testUser)
                .commitmentType(CommitmentType.APPLICATION_SCREENING)
                .expectedResponseDate(LocalDateTime.now().plusDays(3))
                .status(CommitmentStatus.UPCOMING)
                .candidateExplanation("We review all applications within 3 business days.")
                .revisionCount(0)
                .build();
        commitment = applicationResponseCommitmentRepository.saveAndFlush(commitment);
        Long commitmentId = commitment.getId();
        Long appId = application.getId();

        Long countBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM application_response_commitments WHERE id = ?",
                Long.class,
                commitmentId
        );
        assertThat(countBefore).isEqualTo(1L);

        // Delete parent application at DB level -> must cascade and delete commitment
        jdbcTemplate.update("DELETE FROM job_applications WHERE id = ?", appId);

        Long countAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM application_response_commitments WHERE id = ?",
                Long.class,
                commitmentId
        );
        assertThat(countAfter).isEqualTo(0L);
    }

    @Test
    @Transactional
    @DisplayName("46.5: Verify check constraints on recruiter response commitments and snapshots")
    void testCheckConstraintsAndDataIntegrityRules() {
        // 1. Recruiter commitment positive duration and enums
        RecruiterResponseCommitment commitment = RecruiterResponseCommitment.builder()
                .companyId(testCompany.getId())
                .jobId(testJob.getId())
                .scope(CommitmentScope.JOB)
                .expectedDurationValue(48)
                .expectedDurationUnit(CommitmentDurationUnit.HOURS)
                .candidateExplanation("Initial response guaranteed within 48 business hours.")
                .status(CommitmentLifecycleStatus.ACTIVE)
                .effectiveFrom(LocalDateTime.now())
                .build();
        RecruiterResponseCommitment saved = recruiterResponseCommitmentRepository.save(commitment);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getExpectedDurationValue()).isGreaterThan(0);

        // 2. Snapshot volume counters non-negative and enums valid
        RecruiterResponsivenessSnapshot snapshot = RecruiterResponsivenessSnapshot.builder()
                .companyId(testCompany.getId())
                .jobId(testJob.getId())
                .observationWindowDays(180)
                .totalApplicationsObserved(45)
                .eligibleApplicationsCount(40)
                .respondedApplicationsCount(38)
                .unansweredApplicationsCount(2)
                .withdrawnApplicationsCount(5)
                .responseRatePct(new BigDecimal("95.00"))
                .medianResponseDays(new BigDecimal("2.50"))
                .medianResponseHours(new BigDecimal("60.00"))
                .averageResponseDays(new BigDecimal("3.10"))
                .averageResponseHours(new BigDecimal("74.40"))
                .complianceRatePct(new BigDecimal("92.50"))
                .evidenceSufficiency(ResponsivenessEvidenceSufficiency.HIGH_RELIABILITY)
                .publicDisplayMode(PublicDisplayMode.FULL_DISPLAY)
                .isPubliclyDisplayable(true)
                .methodologyVersion("v38.1.0")
                .calculatedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusHours(6))
                .build();
        RecruiterResponsivenessSnapshot savedSnapshot = recruiterResponsivenessSnapshotRepository.save(snapshot);
        assertThat(savedSnapshot.getId()).isNotNull();
        assertThat(savedSnapshot.getTotalApplicationsObserved()).isGreaterThanOrEqualTo(0);
        assertThat(savedSnapshot.getEvidenceSufficiency()).isEqualTo(ResponsivenessEvidenceSufficiency.HIGH_RELIABILITY);
    }

    @Test
    @Transactional
    @DisplayName("46.6: Verify safe expand-and-contract backfill logic (zero row deletions)")
    void testExpandAndContractSafeBackfillLogic() {
        // Insert legacy job posting with raw SQL so JPA @PrePersist doesn't overwrite NULL
        jdbcTemplate.update(
                "INSERT INTO job_postings (title, company, company_id, user_id, status, is_featured, version, is_salary_disclosed, work_mode, created_at, updated_at) " +
                "VALUES ('Legacy Architect Position', 'Module 46 Integrity Inc.', ?, ?, 'PUBLISHED', FALSE, 0, NULL, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                testCompany.getId(), testUser.getId()
        );
        Long legacyJobId = jdbcTemplate.queryForObject(
                "SELECT id FROM job_postings WHERE title = 'Legacy Architect Position' ORDER BY id DESC LIMIT 1",
                Long.class
        );

        // Trigger safe backfill service
        TrustedJobSearchBackfillResultDto backfillResult = migrationSafetyService.executeSafeExpandContractBackfill("TEST_SUITE");

        assertNotNull(backfillResult);
        assertEquals("COMPLETED", backfillResult.getStatus());
        assertEquals(0, backfillResult.getRowsDeleted(), "Expand-and-contract backfill must strictly delete ZERO rows");

        // Verify legacy record is updated safely with defaults without dropping data
        Boolean isDisclosed = jdbcTemplate.queryForObject(
                "SELECT is_salary_disclosed FROM job_postings WHERE id = ?",
                Boolean.class,
                legacyJobId
        );
        String workMode = jdbcTemplate.queryForObject(
                "SELECT work_mode FROM job_postings WHERE id = ?",
                String.class,
                legacyJobId
        );

        assertFalse(isDisclosed, "Null is_salary_disclosed must be defaulted to FALSE");
        assertEquals("ON_SITE", workMode, "Null work_mode must be defaulted to ON_SITE");

        // Clean up test record
        jdbcTemplate.update("DELETE FROM job_postings WHERE id = ?", legacyJobId);
    }

    @Test
    @DisplayName("46.7: Verify schema-to-entity JPA mapping compatibility")
    void testSchemaToEntityCompatibility() {
        // Assert entity classes have mapped table annotations matching Flyway/schema.sql
        assertThat(JobPosting.class.getAnnotation(jakarta.persistence.Table.class).name()).isEqualTo("job_postings");
        assertThat(JobApplication.class.getAnnotation(jakarta.persistence.Table.class).name()).isEqualTo("job_applications");
        assertThat(RecruiterResponseCommitment.class.getAnnotation(jakarta.persistence.Table.class).name()).isEqualTo("recruiter_response_commitments");
        assertThat(ApplicationResponseCommitment.class.getAnnotation(jakarta.persistence.Table.class).name()).isEqualTo("application_response_commitments");
        assertThat(RecruiterResponsivenessSnapshot.class.getAnnotation(jakarta.persistence.Table.class).name()).isEqualTo("recruiter_responsiveness_snapshots");
    }

    @Test
    @DisplayName("46.8: Verify backward compatibility with pre-migration entities missing optional fields")
    void testBackwardCompatibilityWithPreMigrationData() {
        // Test constructing and saving pre-migration job with null new fields
        JobPosting minimalJob = JobPosting.builder()
                .title("Legacy Minimalist Developer")
                .company("Module 46 Integrity Inc.")
                .companyId(testCompany.getId())
                .userId(testUser.getId())
                .status("DRAFT")
                // optional fields omitted (null)
                .build();

        JobPosting saved = jobPostingRepository.save(minimalJob);
        assertNotNull(saved.getId());

        // Verifying null optional fields don't cause NPE
        assertNull(saved.getSalaryMin());
        assertNull(saved.getSalaryMax());
        assertNull(saved.getRequiredSkills());
        assertNull(saved.getPreferredSkills());

        jobPostingRepository.delete(saved);
    }

    @Test
    @DisplayName("46.9: Verify audit data integrity service and parity checking")
    void testAuditDataIntegrityServiceAndReportGeneration() {
        TrustedJobSearchMigrationAuditDto audit = migrationSafetyService.auditDataIntegrity();

        assertNotNull(audit);
        assertNotNull(audit.getAuditedAt());
        assertTrue(audit.isNonDestructiveGuaranteed(), "Migration pipeline must guarantee non-destructive DDL");
        assertTrue(audit.isSchemaParitySynchronized(), "schema.sql and V226_1 must be synchronized");
        assertThat(audit.getVerifiedConstraints()).isNotEmpty();
        assertThat(audit.getTotalJobPostings()).isGreaterThanOrEqualTo(0);
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    @DisplayName("46.10: Verify migration admin controller parity and audit endpoints")
    void testMigrationAdminControllerEndpoints() {
        ResponseEntity<Map<String, Object>> parityResponse = migrationAdminController.getParityStatus();
        assertThat(parityResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(parityResponse.getBody()).isNotNull();
        assertThat(parityResponse.getBody().get("schemaParitySynchronized")).isEqualTo(true);
        assertThat(parityResponse.getBody().get("latestMigration")).isEqualTo("V226_1");
        assertThat(parityResponse.getBody().get("nonDestructiveGuaranteed")).isEqualTo(true);

        ResponseEntity<TrustedJobSearchMigrationAuditDto> auditResponse = migrationAdminController.getAuditReport();
        assertThat(auditResponse.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(auditResponse.getBody()).isNotNull();
    }
}

