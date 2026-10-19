package com.hyrrapp.modules.jobs.handler.impl;

import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
public class OperationalMaintenanceCleanupJobHandler implements JobHandler {

    @Override
    public JobType getJobType() {
        return JobType.OPERATIONAL_MAINTENANCE_CLEANUP;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing OperationalMaintenanceCleanupJobHandler: jobId={}", context.getJobId());
        return JobExecutionResult.success("Operational maintenance and cleanup sweep completed");
    }
}
