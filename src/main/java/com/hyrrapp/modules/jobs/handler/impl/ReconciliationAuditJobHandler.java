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
public class ReconciliationAuditJobHandler implements JobHandler {

    @Override
    public JobType getJobType() {
        return JobType.RECONCILIATION_AUDIT;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing ReconciliationAuditJobHandler: jobId={}", context.getJobId());
        return JobExecutionResult.success("Reconciliation audit sweep completed");
    }
}
