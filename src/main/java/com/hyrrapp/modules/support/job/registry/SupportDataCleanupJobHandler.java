package com.hyrrapp.modules.support.job.registry;

import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class SupportDataCleanupJobHandler implements JobHandler {

    @Override
    public String getSupportedJobType() {
        return "SUPPORT_DATA_CLEANUP_MAINTENANCE";
    }

    @Override
    public JobExecutionResult execute(BackgroundJobEntity job) {
        log.info("Executing maintenance data cleanup task {}", job.getJobId());
        return JobExecutionResult.success("Support maintenance cleanup completed successfully.");
    }
}

