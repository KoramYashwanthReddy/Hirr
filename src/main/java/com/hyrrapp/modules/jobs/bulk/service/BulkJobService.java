package com.hyrrapp.modules.jobs.bulk.service;

import com.hyrrapp.modules.jobs.bulk.dto.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface BulkJobService {

    byte[] generateTemplateCsv();

    List<BulkJobTemplateField> getTemplateFields();

    BulkJobValidationPreviewDto validateImport(
            MultipartFile file,
            Long companyId,
            Long userId,
            String actorUsername
    );

    BulkJobImportResultDto processImport(
            MultipartFile file,
            BulkJobImportRequest request,
            Long companyId,
            Long userId,
            String actorUsername,
            String actorEmail
    );

    BulkJobImportResultDto getBatchStatus(
            String batchReference,
            Long companyId,
            Long userId,
            String actorUsername
    );

    byte[] exportRowErrorsCsv(
            String batchReference,
            Long companyId,
            Long userId,
            String actorUsername
    );

    byte[] exportJobsCsv(
            BulkJobExportRequest request,
            Long companyId,
            Long userId,
            String actorUsername,
            String actorEmail
    );
}
