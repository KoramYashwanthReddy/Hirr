package com.hyrrapp.modules.company.service.handler;

import com.hyrrapp.modules.company.dto.ReconciliationReportResponse;
import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.service.CompanyVerificationStatusSynchronizationService;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DriftReconciliationJobHandler implements VerificationJobHandler {

    private final CompanyVerificationStatusSynchronizationService syncService;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.DRIFT_RECONCILIATION;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Executing background drift reconciliation for job {}", job.getJobId());

        if (job.getCompanyId() != null) {
            ReconciliationReportResponse report = syncService.reconcileCompany(job.getCompanyId(), "BackgroundJobWorker");
            log.info("Company {} reconciliation completed via job {}: {} drifts detected, {} repaired",
                    job.getCompanyId(), job.getJobId(), report.getDriftDetectedCount(), report.getRepairedCount());
        } else {
            ReconciliationReportResponse report = syncService.reconcileAll("BackgroundJobWorker");
            log.info("Global reconciliation completed via job {}: {} evaluated, {} drifts detected, {} repaired",
                    job.getJobId(), report.getTotalEvaluated(), report.getDriftDetectedCount(), report.getRepairedCount());
        }
    }
}
