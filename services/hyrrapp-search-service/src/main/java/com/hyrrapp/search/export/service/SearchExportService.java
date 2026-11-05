package com.hyrrapp.search.export.service;

import com.hyrrapp.search.export.dto.SearchExportDtos.*;
import com.hyrrapp.search.export.enums.ExportAuditAction;
import com.hyrrapp.search.export.enums.ExportJobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SearchExportService {

    List<ExportFieldDefinitionDto> getAvailableFieldDefinitions(Long userId, String userRole);

    ExportPreviewResponse previewExport(Long userId, String userRole, CreateExportJobRequest request);

    ExportJobResponse submitExportJob(Long userId, String userRole, String userEmail, CreateExportJobRequest request);

    ExportJobResponse getExportJob(Long userId, String jobId);

    Page<ExportJobResponse> listUserExportJobs(Long userId, ExportJobStatus status, Pageable pageable);

    ExportJobResponse cancelExportJob(Long userId, String jobId);

    Page<SearchReportResponse> listUserReports(Long userId, String search, Pageable pageable);

    SearchReportResponse getReportDetails(Long userId, String reportId);

    byte[] downloadReportFile(Long userId, String reportId);

    void deleteReport(Long userId, String reportId);

    Page<ExportAuditRecordResponse> listUserAuditRecords(Long userId, ExportAuditAction actionType, Pageable pageable);

    int cleanupExpiredReports();
}

