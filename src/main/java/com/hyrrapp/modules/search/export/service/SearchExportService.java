package com.hyrrapp.modules.search.export.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.modules.search.export.enums.ExportAuditAction;
import com.hyrrapp.modules.search.export.enums.ExportJobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SearchExportService {

    List<ExportFieldDefinitionDto> getAvailableFieldDefinitions(UserPrincipal principal);

    ExportPreviewResponse previewExport(UserPrincipal principal, CreateExportJobRequest request);

    ExportJobResponse submitExportJob(UserPrincipal principal, CreateExportJobRequest request);

    ExportJobResponse getExportJob(UserPrincipal principal, String jobId);

    Page<ExportJobResponse> listUserExportJobs(UserPrincipal principal, ExportJobStatus status, Pageable pageable);

    ExportJobResponse cancelExportJob(UserPrincipal principal, String jobId);

    Page<SearchReportResponse> listUserReports(UserPrincipal principal, String search, Pageable pageable);

    SearchReportResponse getReportDetails(UserPrincipal principal, String reportId);

    byte[] downloadReportFile(UserPrincipal principal, String reportId);

    void deleteReport(UserPrincipal principal, String reportId);

    Page<ExportAuditRecordResponse> listUserAuditRecords(UserPrincipal principal, ExportAuditAction actionType, Pageable pageable);

    int cleanupExpiredReports();
}

