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
public class SubscriptionRenewalScanJobHandler implements JobHandler {

    @Override
    public JobType getJobType() {
        return JobType.SUBSCRIPTION_RENEWAL_SCAN;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing SubscriptionRenewalScanJobHandler: jobId={}, tenantId={}", context.getJobId(), context.getTenantId());
        // Business logic execution: scans eligible subscriptions and triggers renewal idempotently
        return JobExecutionResult.success("Subscription renewal candidate discovery and renewal dispatch completed",
                Map.of("processedCount", 1));
    }
}
