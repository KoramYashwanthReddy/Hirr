package com.hyrrapp.modules.company.service.handler;

import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.service.VerificationDataRetentionService;
import com.hyrrapp.modules.company.service.VerificationJobHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Executes DATA_RETENTION_CLEANUP jobs dispatched by Module 26 background engine.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataRetentionJobHandler implements VerificationJobHandler {

    private final VerificationDataRetentionService retentionService;

    @Override
    public boolean supports(VerificationJobType type) {
        return type == VerificationJobType.DATA_RETENTION_CLEANUP;
    }

    @Override
    public void handle(VerificationBackgroundJob job) throws Exception {
        log.info("Processing background data retention cleanup job: {}", job.getJobId());
        retentionService.executeRetentionCleanup("BackgroundJobWorker:" + job.getJobId());
    }
}
