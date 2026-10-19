package com.hyrrapp.modules.company.service.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.VerificationReportFilter;
import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.entity.VerificationReportExport;
import com.hyrrapp.modules.company.repository.VerificationReportExportRepository;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import com.hyrrapp.modules.company.service.VerificationReportingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Background job handler for asynchronous verification report exports (Module 26 + Module 27 integration).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportExportJobHandler implements VerificationJobHandler {

    private final VerificationReportExportRepository exportRepository;
    private final VerificationReportingService reportingService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.REPORT_EXPORT;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Processing background report export for job {}", job.getJobId());

        if (job.getPayloadJson() == null || job.getPayloadJson().isBlank()) {
            log.warn("Report export job {} has empty payload. Skipping.", job.getJobId());
            return;
        }

        Map<?, ?> map = objectMapper.readValue(job.getPayloadJson(), Map.class);
        String exportId = (String) map.get("exportId");
        String reportType = (String) map.get("reportType");

        if (exportId == null) {
            log.warn("Job {} missing exportId. Cannot process.", job.getJobId());
            return;
        }

        VerificationReportExport export = exportRepository.findByExportId(exportId).orElse(null);
        if (export == null) {
            log.warn("Export record not found for exportId {}", exportId);
            return;
        }

        export.setStatus("PROCESSING");
        exportRepository.save(export);

        try {
            VerificationReportFilter filter = new VerificationReportFilter();
            if (export.getCompanyId() != null) {
                filter.setCompanyId(export.getCompanyId());
            }

            byte[] csvBytes;
            if ("SLA".equalsIgnoreCase(reportType)) {
                csvBytes = reportingService.exportSlaCsv(filter, null);
            } else if ("REVIEWERS".equalsIgnoreCase(reportType)) {
                csvBytes = reportingService.exportReviewersCsv(filter, null);
            } else {
                csvBytes = reportingService.exportCasesCsv(filter, null);
            }

            export.setFileContent(csvBytes);
            export.setStatus("COMPLETED");
            export.setCompletedAt(LocalDateTime.now());
            exportRepository.save(export);

            log.info("Successfully completed background export {} ({} bytes)", exportId, csvBytes.length);
        } catch (Exception ex) {
            export.setStatus("FAILED");
            export.setFailureReason(ex.getMessage());
            exportRepository.save(export);
            log.error("Failed to generate background export {}: {}", exportId, ex.getMessage());
            throw ex;
        }
    }
}
