package com.hyrrapp.modules.jobs.bulk;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.jobs.bulk.dto.*;
import com.hyrrapp.modules.jobs.bulk.entity.BulkJobBatch;
import com.hyrrapp.modules.jobs.bulk.entity.BulkJobRowResult;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobBatchStatus;
import com.hyrrapp.modules.jobs.bulk.enums.BulkJobImportMode;
import com.hyrrapp.modules.jobs.bulk.enums.BulkRowStatus;
import com.hyrrapp.modules.jobs.bulk.enums.DuplicateMatchLevel;
import com.hyrrapp.modules.jobs.bulk.repository.BulkJobBatchRepository;
import com.hyrrapp.modules.jobs.bulk.repository.BulkJobRowResultRepository;
import com.hyrrapp.modules.jobs.bulk.service.BulkJobService;
import com.hyrrapp.modules.jobs.bulk.service.JobDuplicateDetectionService;
import com.hyrrapp.modules.jobs.bulk.service.impl.BulkJobServiceImpl;
import com.hyrrapp.modules.jobs.bulk.service.impl.JobDuplicateDetectionServiceImpl;
import com.hyrrapp.modules.jobs.dto.JobCreateRequest;
import com.hyrrapp.modules.jobs.dto.JobPostingEntitlementDto;
import com.hyrrapp.modules.jobs.dto.JobResponse;
import com.hyrrapp.modules.jobs.service.JobEntitlementService;
import com.hyrrapp.modules.jobs.service.JobManagementService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 30: Bulk Job Import, Export, Validation & Duplicate Detection Integration Tests")
class Module30BulkJobImportExportIntegrationTest {

    @Mock
    private BulkJobBatchRepository batchRepository;

    @Mock
    private BulkJobRowResultRepository rowResultRepository;

    @Mock
    private JobManagementService jobManagementService;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private JobEntitlementService jobEntitlementService;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private JobDuplicateDetectionService duplicateDetectionService;
    private BulkJobServiceImpl bulkJobService;

    @BeforeEach
    void setUp() {
        duplicateDetectionService = new JobDuplicateDetectionServiceImpl(jobPostingRepository);
        bulkJobService = new BulkJobServiceImpl(
                batchRepository,
                rowResultRepository,
                jobManagementService,
                jobPostingRepository,
                duplicateDetectionService,
                Optional.of(jobEntitlementService),
                Optional.of(auditLogService),
                Optional.empty()
        );
    }

    @Test
    @DisplayName("1. Template generation: Generates valid CSV template with documented sample rows")
    void testGenerateTemplateCsv() {
        byte[] template = bulkJobService.generateTemplateCsv();
        assertThat(template).isNotEmpty();

        String content = new String(template, StandardCharsets.UTF_8);
        assertThat(content).startsWith("Title,Department,Location,WorkMode,EmploymentType");
        assertThat(content).contains("Staff Distributed Systems Engineer");
        assertThat(content).contains("Senior Frontend Engineer");

        List<BulkJobTemplateField> fields = bulkJobService.getTemplateFields();
        assertThat(fields).isNotEmpty();
        assertThat(fields.stream().anyMatch(f -> f.getHeaderName().equals("Title") && f.isRequired())).isTrue();
        assertThat(fields.stream().anyMatch(f -> f.getHeaderName().equals("Location") && f.isRequired())).isTrue();
    }

    @Test
    @DisplayName("2. Dry-run validation: Validates input CSV without writing any jobs to the database")
    void testValidateImport_dryRun_noWrites() {
        String csv = "Title,Department,Location,WorkMode,EmploymentType\n" +
                "\"Backend Engineer\",\"Engineering\",\"Bangalore, India\",\"On-site\",\"Full-time\"\n" +
                "\"QA Engineer\",\"Quality\",\"Hyderabad, India\",\"Remote\",\"Full-time\"\n";

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        when(jobEntitlementService.resolvePostingEntitlements(null, 10L, "recruiter@acme.com"))
                .thenReturn(JobPostingEntitlementDto.builder()
                        .totalPostsAllocated(10)
                        .postsConsumed(2)
                        .remainingPosts(8)
                        .maxActiveJobs(5)
                        .activeJobsCount(1)
                        .build());

        BulkJobValidationPreviewDto preview = bulkJobService.validateImport(file, 10L, null, "recruiter@acme.com");

        assertThat(preview).isNotNull();
        assertThat(preview.getTotalRows()).isEqualTo(2);
        assertThat(preview.getValidRows()).isEqualTo(2);
        assertThat(preview.getInvalidRows()).isEqualTo(0);
        assertThat(preview.getAvailableCredits()).isEqualTo(8);
        assertThat(preview.isQuotaExceeded()).isFalse();

        // Verify zero database writes occurred during dry-run validation
        verify(jobManagementService, never()).createJob(any(), any(), any());
        verify(batchRepository, never()).save(any());
        verify(rowResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("3. Row-level validation: Identifies invalid titles and out-of-range openings")
    void testValidateImport_invalidRowsIdentified() {
        String csv = "Title,Department,Location,OpeningsCount\n" +
                "\"\",\"Engineering\",\"Bangalore, India\",1\n" + // Invalid: Empty title
                "\"DevOps Engineer\",\"Cloud\",\"\",2\n" +          // Invalid: Empty location
                "\"Security Engineer\",\"SecOps\",\"Bangalore\",-1\n"; // Invalid: Negative openings

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        BulkJobValidationPreviewDto preview = bulkJobService.validateImport(file, 10L, null, "recruiter@acme.com");

        assertThat(preview.getTotalRows()).isEqualTo(3);
        assertThat(preview.getValidRows()).isEqualTo(0);
        assertThat(preview.getInvalidRows()).isEqualTo(3);
        assertThat(preview.getSampleRows()).hasSize(3);
        assertThat(preview.getSampleRows().get(0).getStatus()).isEqualTo(BulkRowStatus.INVALID);
        assertThat(preview.getSampleRows().get(0).getErrors()).contains("Title is mandatory");
        assertThat(preview.getSampleRows().get(1).getErrors()).contains("Location is mandatory");
        assertThat(preview.getSampleRows().get(2).getErrors()).contains("OpeningsCount must be at least 1");
    }

    @Test
    @DisplayName("4. Deterministic duplicate detection: Detects duplicate rows within the same batch")
    void testDuplicateDetection_exactBatchDuplicate() {
        String csv = "Title,Department,Location,EmploymentType\n" +
                "\"Platform Architect\",\"Core\",\"Bangalore, India\",\"Full-time\"\n" +
                "\"Platform Architect\",\"Core\",\"Bangalore, India\",\"Full-time\"\n"; // Duplicate of row 1

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        BulkJobValidationPreviewDto preview = bulkJobService.validateImport(file, 10L, null, "recruiter@acme.com");

        assertThat(preview.getTotalRows()).isEqualTo(2);
        assertThat(preview.getValidRows()).isEqualTo(2);
        assertThat(preview.getDuplicateCandidates()).isEqualTo(1);
        assertThat(preview.getSampleRows().get(1).getStatus()).isEqualTo(BulkRowStatus.DUPLICATE_WARNING);
        assertThat(preview.getSampleRows().get(1).getDuplicateMatchLevel()).isEqualTo(DuplicateMatchLevel.EXACT_BATCH_DUPLICATE);
        assertThat(preview.getSampleRows().get(1).getDuplicateReason()).contains("Exact duplicate of row #1");
    }

    @Test
    @DisplayName("5. Deterministic duplicate detection: Flags duplicates of existing jobs in the database")
    void testDuplicateDetection_existingDatabaseJob() {
        String csv = "Title,Department,Location,EmploymentType\n" +
                "\"Principal Data Engineer\",\"Big Data\",\"Bangalore, India\",\"Full-time\"\n";

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        JobPosting existingJob = JobPosting.builder()
                .id(101L)
                .title("Principal Data Engineer")
                .location("Bangalore, India")
                .employmentType("Full-time")
                .status("ACTIVE")
                .companyId(10L)
                .build();

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(existingJob));

        BulkJobValidationPreviewDto preview = bulkJobService.validateImport(file, 10L, null, "recruiter@acme.com");

        assertThat(preview.getTotalRows()).isEqualTo(1);
        assertThat(preview.getDuplicateCandidates()).isEqualTo(1);
        assertThat(preview.getSampleRows().get(0).getStatus()).isEqualTo(BulkRowStatus.DUPLICATE_WARNING);
        assertThat(preview.getSampleRows().get(0).getDuplicateMatchLevel()).isEqualTo(DuplicateMatchLevel.EXISTING_JOB_DUPLICATE);
        assertThat(preview.getSampleRows().get(0).getDuplicateReason()).contains("Duplicate of active/existing job #101");
    }

    @Test
    @DisplayName("6. Process import: Mode A (Create Drafts) creates drafts without publishing")
    void testProcessImport_createDraftsMode() {
        String csv = "Title,Department,Location\n" +
                "\"Site Reliability Engineer\",\"Infra\",\"Bangalore, India\"\n";

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(batchRepository.save(any(BulkJobBatch.class))).thenAnswer(inv -> {
            BulkJobBatch b = inv.getArgument(0);
            b.setId(500L);
            return b;
        });

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        when(jobManagementService.createJob(any(JobCreateRequest.class), anyString(), any()))
                .thenReturn(JobResponse.builder().id(201L).title("Site Reliability Engineer").status("DRAFT").build());

        BulkJobImportRequest req = BulkJobImportRequest.builder()
                .importMode(BulkJobImportMode.CREATE_DRAFT)
                .build();

        BulkJobImportResultDto result = bulkJobService.processImport(file, req, 10L, 99L, "recruiter@acme.com", "recruiter@acme.com");

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(BulkJobBatchStatus.COMPLETED);
        assertThat(result.getCreatedJobsCount()).isEqualTo(1);
        assertThat(result.getRowResults().get(0).getStatus()).isEqualTo(BulkRowStatus.CREATED_DRAFT);
        assertThat(result.getRowResults().get(0).getCreatedJobId()).isEqualTo(201L);

        ArgumentCaptor<JobCreateRequest> captor = ArgumentCaptor.forClass(JobCreateRequest.class);
        verify(jobManagementService).createJob(captor.capture(), eq("recruiter@acme.com"), eq(99L));
        assertThat(captor.getValue().getStatus()).isEqualTo("DRAFT");
    }

    @Test
    @DisplayName("7. Process import: Mode B (Publish) requests ACTIVE status through centralized lifecycle")
    void testProcessImport_publishMode() {
        String csv = "Title,Department,Location\n" +
                "\"Senior Android Engineer\",\"Mobile\",\"Bangalore, India\"\n";

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(batchRepository.save(any(BulkJobBatch.class))).thenAnswer(inv -> {
            BulkJobBatch b = inv.getArgument(0);
            b.setId(501L);
            return b;
        });

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        when(jobManagementService.createJob(any(JobCreateRequest.class), anyString(), any()))
                .thenReturn(JobResponse.builder().id(202L).title("Senior Android Engineer").status("ACTIVE").build());

        BulkJobImportRequest req = BulkJobImportRequest.builder()
                .importMode(BulkJobImportMode.PUBLISH)
                .build();

        BulkJobImportResultDto result = bulkJobService.processImport(file, req, 10L, 99L, "recruiter@acme.com", "recruiter@acme.com");

        assertThat(result.getStatus()).isEqualTo(BulkJobBatchStatus.COMPLETED);
        assertThat(result.getRowResults().get(0).getStatus()).isEqualTo(BulkRowStatus.PUBLISHED);

        ArgumentCaptor<JobCreateRequest> captor = ArgumentCaptor.forClass(JobCreateRequest.class);
        verify(jobManagementService).createJob(captor.capture(), eq("recruiter@acme.com"), eq(99L));
        assertThat(captor.getValue().getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    @DisplayName("8. Partial failure isolation: A failed row does not abort other valid rows in the batch")
    void testProcessImport_partialFailureIsolation() {
        String csv = "Title,Department,Location\n" +
                "\"Valid Engineer 1\",\"Engineering\",\"Bangalore, India\"\n" +
                "\"Failing Engineer 2\",\"Engineering\",\"Bangalore, India\"\n" +
                "\"Valid Engineer 3\",\"Engineering\",\"Bangalore, India\"\n";

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(batchRepository.save(any(BulkJobBatch.class))).thenAnswer(inv -> {
            BulkJobBatch b = inv.getArgument(0);
            b.setId(502L);
            return b;
        });

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        // Row 1 succeeds, Row 2 throws exception, Row 3 succeeds
        when(jobManagementService.createJob(any(JobCreateRequest.class), anyString(), any()))
                .thenReturn(JobResponse.builder().id(301L).title("Valid Engineer 1").build())
                .thenThrow(new BadRequestException("Posting quota exceeded for this department"))
                .thenReturn(JobResponse.builder().id(303L).title("Valid Engineer 3").build());

        BulkJobImportRequest req = BulkJobImportRequest.builder()
                .importMode(BulkJobImportMode.CREATE_DRAFT)
                .build();

        BulkJobImportResultDto result = bulkJobService.processImport(file, req, 10L, 99L, "recruiter@acme.com", "recruiter@acme.com");

        assertThat(result.getStatus()).isEqualTo(BulkJobBatchStatus.COMPLETED_WITH_ERRORS);
        assertThat(result.getTotalRows()).isEqualTo(3);
        assertThat(result.getCreatedJobsCount()).isEqualTo(2);
        assertThat(result.getFailedRows()).isEqualTo(1);

        assertThat(result.getRowResults().get(0).getStatus()).isEqualTo(BulkRowStatus.CREATED_DRAFT);
        assertThat(result.getRowResults().get(1).getStatus()).isEqualTo(BulkRowStatus.FAILED);
        assertThat(result.getRowResults().get(1).getValidationErrors()).contains("Posting quota exceeded for this department");
        assertThat(result.getRowResults().get(2).getStatus()).isEqualTo(BulkRowStatus.CREATED_DRAFT);
    }

    @Test
    @DisplayName("9. Duplicate policy: 'skipDuplicates = true' skips detected duplicate rows")
    void testProcessImport_skipDuplicatesPolicy() {
        String csv = "Title,Department,Location\n" +
                "\"Data Scientist\",\"AI\",\"Bangalore, India\"\n" +
                "\"Data Scientist\",\"AI\",\"Bangalore, India\"\n"; // Duplicate

        MockMultipartFile file = new MockMultipartFile("file", "jobs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(batchRepository.save(any(BulkJobBatch.class))).thenAnswer(inv -> {
            BulkJobBatch b = inv.getArgument(0);
            b.setId(503L);
            return b;
        });

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(Collections.emptyList());

        when(jobManagementService.createJob(any(JobCreateRequest.class), anyString(), any()))
                .thenReturn(JobResponse.builder().id(401L).title("Data Scientist").build());

        BulkJobImportRequest req = BulkJobImportRequest.builder()
                .importMode(BulkJobImportMode.CREATE_DRAFT)
                .skipDuplicates(true)
                .build();

        BulkJobImportResultDto result = bulkJobService.processImport(file, req, 10L, 99L, "recruiter@acme.com", "recruiter@acme.com");

        assertThat(result.getTotalRows()).isEqualTo(2);
        assertThat(result.getCreatedJobsCount()).isEqualTo(1);
        assertThat(result.getSkippedRows()).isEqualTo(1);
        assertThat(result.getRowResults().get(1).getStatus()).isEqualTo(BulkRowStatus.SKIPPED);
        verify(jobManagementService, times(1)).createJob(any(), any(), any());
    }

    @Test
    @DisplayName("10. CSV formula injection defense: Sanitizes malicious formulas with leading single quotes")
    void testFormulaInjectionSanitization() {
        assertThat(bulkJobService.sanitizeForCsv("=SUM(A1:A10)")).isEqualTo("'=SUM(A1:A10)");
        assertThat(bulkJobService.sanitizeForCsv("+cmd|' /C calc'!A0")).isEqualTo("'+cmd|' /C calc'!A0");
        assertThat(bulkJobService.sanitizeForCsv("-10+20")).isEqualTo("'-10+20");
        assertThat(bulkJobService.sanitizeForCsv("@SUM(1+1)")).isEqualTo("'@SUM(1+1)");
        assertThat(bulkJobService.sanitizeForCsv("\t=cmd")).isEqualTo("'\t=cmd");
        assertThat(bulkJobService.sanitizeForCsv("Normal Job Title")).isEqualTo("Normal Job Title");
    }

    @Test
    @DisplayName("11. Export jobs: Streams CSV with sanitized formula cells and audit logging")
    void testExportJobsCsv_sanitizationAndAudit() {
        JobPosting job1 = JobPosting.builder()
                .id(1L)
                .title("=HYPERLINK(\"http://evil.com\",\"Click\")")
                .location("Bangalore, India")
                .department("Engineering")
                .employmentType("Full-time")
                .status("ACTIVE")
                .build();

        JobPosting job2 = JobPosting.builder()
                .id(2L)
                .title("Staff Engineer")
                .location("Remote")
                .department("Platform")
                .employmentType("Full-time")
                .status("ACTIVE")
                .build();

        when(jobPostingRepository.findByCompanyId(10L)).thenReturn(List.of(job1, job2));

        BulkJobExportRequest req = BulkJobExportRequest.builder()
                .companyId(10L)
                .build();

        byte[] exportBytes = bulkJobService.exportJobsCsv(req, 10L, null, "recruiter@acme.com", "recruiter@acme.com");
        String csv = new String(exportBytes, StandardCharsets.UTF_8);

        assertThat(csv).contains("Job ID,Title,Company,Department,Location");
        // Formula injection sanitized
        assertThat(csv).contains("'=HYPERLINK(\"\"http://evil.com\"\",\"\"Click\"\")");
        assertThat(csv).contains("\"Staff Engineer\"");

        verify(auditLogService).logAction(any(), eq("recruiter@acme.com"), any(), any(),
                eq("BULK_JOB_EXPORT"), contains("Exported 2 jobs"), any(), any(), eq("SUCCESS"), eq(10L), any());
    }

    @Test
    @DisplayName("12. Malformed file rejection: Rejects empty file and missing required columns")
    void testValidateImport_rejectsMalformedFile() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);
        assertThatThrownBy(() -> bulkJobService.validateImport(emptyFile, 10L, null, "recruiter"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("empty");

        String invalidHeaders = "Department,SalaryMin,SalaryMax\n\"Eng\",1000,2000\n";
        MockMultipartFile missingColsFile = new MockMultipartFile("file", "jobs.csv", "text/csv", invalidHeaders.getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> bulkJobService.validateImport(missingColsFile, 10L, null, "recruiter"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Missing mandatory CSV column: 'Title'");
    }
}
