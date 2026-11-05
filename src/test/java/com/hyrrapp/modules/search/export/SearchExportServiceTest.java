package com.hyrrapp.modules.search.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.PeopleSearchResultDto;
import com.hyrrapp.modules.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.modules.search.export.entity.SearchExportAuditRecord;
import com.hyrrapp.modules.search.export.entity.SearchExportJob;
import com.hyrrapp.modules.search.export.entity.SearchReport;
import com.hyrrapp.modules.search.export.enums.ExportFileFormat;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import com.hyrrapp.modules.search.export.enums.ExportScope;
import com.hyrrapp.modules.search.export.repository.SearchExportAuditRecordRepository;
import com.hyrrapp.modules.search.export.repository.SearchExportJobRepository;
import com.hyrrapp.modules.search.export.repository.SearchReportRepository;
import com.hyrrapp.modules.search.export.service.SearchExportDocumentGenerator;
import com.hyrrapp.modules.search.export.service.SearchExportStorageService;
import com.hyrrapp.modules.search.export.service.impl.SearchExportServiceImpl;
import com.hyrrapp.modules.search.saved.service.SavedSearchService;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import com.hyrrapp.modules.search.template.service.SearchTemplateService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchExportServiceTest {

    @Mock
    private SearchExportJobRepository jobRepository;

    @Mock
    private SearchReportRepository reportRepository;

    @Mock
    private SearchExportAuditRecordRepository auditRecordRepository;

    @Mock
    private SearchExportStorageService storageService;

    @Mock
    private SearchExportDocumentGenerator documentGenerator;

    @Mock
    private CandidateSearchService candidateSearchService;

    @Mock
    private SavedSearchService savedSearchService;

    @Mock
    private SearchTemplateService searchTemplateService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SuperAdminAuditLogService superAdminAuditLogService;

    private SearchExportServiceImpl exportService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserPrincipal recruiterPrincipal;
    private UserPrincipal regularUserPrincipal;

    @BeforeEach
    void setUp() {
        exportService = new SearchExportServiceImpl(
                jobRepository,
                reportRepository,
                auditRecordRepository,
                storageService,
                documentGenerator,
                candidateSearchService,
                savedSearchService,
                searchTemplateService,
                notificationService,
                superAdminAuditLogService,
                objectMapper
        );

        recruiterPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("recruiter@hyrrapp.com")
                .role(Role.RECRUITER)
                .build();

        regularUserPrincipal = UserPrincipal.builder()
                .id(202L)
                .email("candidate@hyrrapp.com")
                .role(Role.USER)
                .build();
    }

    @Test
    @DisplayName("Should differentiate field export authorization between recruiter and regular user")
    void testAvailableFieldDefinitions() {
        List<ExportFieldDefinitionDto> recruiterFields = exportService.getAvailableFieldDefinitions(recruiterPrincipal);
        List<ExportFieldDefinitionDto> userFields = exportService.getAvailableFieldDefinitions(regularUserPrincipal);

        ExportFieldDefinitionDto recruiterEmail = recruiterFields.stream()
                .filter(f -> f.getFieldKey().equals("email")).findFirst().orElseThrow();
        assertThat(recruiterEmail.isAuthorized()).isTrue();

        ExportFieldDefinitionDto userEmail = userFields.stream()
                .filter(f -> f.getFieldKey().equals("email")).findFirst().orElseThrow();
        assertThat(userEmail.isAuthorized()).isFalse();
    }

    @Test
    @DisplayName("Should successfully preview export results")
    void testPreviewExport() {
        PeopleSearchResultDto person = PeopleSearchResultDto.builder()
                .id(501L)
                .name("Koram Bhupal Reddy")
                .headline("Staff Software Engineer")
                .currentCompany("BHU Cloud Labs")
                .location("Bengaluru, India")
                .skills(List.of("Go", "Kubernetes"))
                .experienceYears(8)
                .matchScore(0.95)
                .build();

        CategorySearchResult catResult = CategorySearchResult.builder()
                .items(List.of(person))
                .total(1)
                .build();

        CandidateSearchResponse searchResp = CandidateSearchResponse.builder()
                .query("bhu")
                .categories(Map.of("PEOPLE", catResult))
                .build();

        when(candidateSearchService.search(any(), any(), eq(0), anyInt(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(searchResp);

        CreateExportJobRequest request = CreateExportJobRequest.builder()
                .exportName("Pipeline Export")
                .fileFormat(ExportFileFormat.CSV)
                .exportScope(ExportScope.ALL_MATCHING)
                .domain("PEOPLE")
                .searchQuery("bhu")
                .selectedColumns(List.of("name", "headline", "currentCompany"))
                .build();

        ExportPreviewResponse preview = exportService.previewExport(recruiterPrincipal, request);
        assertThat(preview).isNotNull();
        assertThat(preview.getSampleRows()).hasSize(1);
        assertThat(preview.getSampleRows().get(0)).containsEntry("name", "Koram Bhupal Reddy");
    }

    @Test
    @DisplayName("Should submit export job and persist initial REQUESTED entity and audit record")
    void testSubmitExportJob() {
        CreateExportJobRequest request = CreateExportJobRequest.builder()
                .exportName("Q4 Candidates")
                .fileFormat(ExportFileFormat.CSV)
                .exportScope(ExportScope.ALL_MATCHING)
                .domain("CANDIDATE")
                .selectedColumns(List.of("name", "headline"))
                .build();

        when(jobRepository.save(any(SearchExportJob.class))).thenAnswer(inv -> {
            SearchExportJob j = inv.getArgument(0);
            j.setId(1L);
            return j;
        });

        ExportJobResponse resp = exportService.submitExportJob(recruiterPrincipal, request);

        assertThat(resp).isNotNull();
        assertThat(resp.getExportName()).isEqualTo("Q4 Candidates");
        assertThat(resp.getStatus()).isEqualTo(ExportJobStatus.REQUESTED);
        verify(auditRecordRepository).save(any(SearchExportAuditRecord.class));
    }

    @Test
    @DisplayName("Should prevent cross-user access to export job")
    void testGetExportJob_OwnershipCheck() {
        SearchExportJob job = SearchExportJob.builder()
                .id(1L)
                .jobId("job_123")
                .userId(101L)
                .status(ExportJobStatus.COMPLETED)
                .build();

        when(jobRepository.findByJobId("job_123")).thenReturn(Optional.of(job));

        assertThatThrownBy(() -> exportService.getExportJob(regularUserPrincipal, "job_123"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Should process export job, generate document, and persist report")
    void testProcessExportJob() {
        SearchExportJob job = SearchExportJob.builder()
                .id(1L)
                .jobId("job_exp_test")
                .userId(101L)
                .status(ExportJobStatus.REQUESTED)
                .fileFormat(ExportFileFormat.CSV)
                .exportName("Test Export")
                .exportScope(ExportScope.PAGE)
                .build();

        when(jobRepository.findById(1L)).thenReturn(Optional.of(job));
        when(candidateSearchService.search(any(), any(), eq(0), anyInt(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(CandidateSearchResponse.builder().categories(Map.of()).build());

        byte[] fakeCsv = "Name,Company\r\nAlice,TechCorp\r\n".getBytes(StandardCharsets.UTF_8);
        when(documentGenerator.generateDocument(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(fakeCsv);
        when(storageService.storeReportFile(anyString(), anyString(), any())).thenReturn("reports/2026/03/test.csv");

        CreateExportJobRequest request = CreateExportJobRequest.builder()
                .exportName("Test Export")
                .fileFormat(ExportFileFormat.CSV)
                .exportScope(ExportScope.PAGE)
                .build();

        exportService.processExportJob(1L, recruiterPrincipal, request, List.of("name", "headline"));

        assertThat(job.getStatus()).isEqualTo(ExportJobStatus.COMPLETED);
        assertThat(job.getProgressPercent()).isEqualTo(100);
        verify(reportRepository).save(any(SearchReport.class));
    }

    @Test
    @DisplayName("Should prevent downloading expired reports")
    void testDownloadReport_Expired() {
        SearchReport report = SearchReport.builder()
                .id(1L)
                .reportId("rpt_exp_1")
                .userId(101L)
                .fileStoragePath("reports/test.csv")
                .expiresAt(LocalDateTime.now().minusDays(1))
                .build();

        when(reportRepository.findByReportId("rpt_exp_1")).thenReturn(Optional.of(report));

        assertThatThrownBy(() -> exportService.downloadReportFile(recruiterPrincipal, "rpt_exp_1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("Should delete report from storage and mark as deleted")
    void testDeleteReport() {
        SearchReport report = SearchReport.builder()
                .id(1L)
                .reportId("rpt_del_1")
                .userId(101L)
                .fileStoragePath("reports/delete_me.csv")
                .expiresAt(LocalDateTime.now().plusDays(5))
                .build();

        when(reportRepository.findByReportId("rpt_del_1")).thenReturn(Optional.of(report));

        exportService.deleteReport(recruiterPrincipal, "rpt_del_1");

        verify(storageService).deleteReportFile("reports/delete_me.csv");
        assertThat(report.getDeletedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should cleanup expired reports during scheduled sweep")
    void testCleanupExpiredReports() {
        SearchReport r1 = SearchReport.builder().id(1L).reportId("r1").fileStoragePath("f1.csv").build();
        SearchReport r2 = SearchReport.builder().id(2L).reportId("r2").fileStoragePath("f2.csv").build();

        when(reportRepository.findExpiredReports(any())).thenReturn(List.of(r1, r2));

        int pruned = exportService.cleanupExpiredReports();

        assertThat(pruned).isEqualTo(2);
        verify(storageService).deleteReportFile("f1.csv");
        verify(storageService).deleteReportFile("f2.csv");
    }
}
