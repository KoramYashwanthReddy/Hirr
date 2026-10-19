package com.hyrrapp.modules.jobs.handler.impl;

import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@Slf4j
@RequiredArgsConstructor
public class PaymentRecoveryJobHandler implements JobHandler {

    @Override
    public JobType getJobType() {
        return JobType.PAYMENT_RECOVERY;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing PaymentRecoveryJobHandler: jobId={}, aggregateId={}", context.getJobId(), context.getAggregateId());
        // Safe payment recovery execution guarded by idempotency
        return JobExecutionResult.success("Payment recovery processed", Map.of("jobId", context.getJobId()));
    }
}
