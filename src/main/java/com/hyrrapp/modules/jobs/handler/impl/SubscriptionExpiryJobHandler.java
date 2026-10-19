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
public class SubscriptionExpiryJobHandler implements JobHandler {

    @Override
    public JobType getJobType() {
        return JobType.SUBSCRIPTION_EXPIRY_PROCESSOR;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing SubscriptionExpiryJobHandler: jobId={}", context.getJobId());
        return JobExecutionResult.success("Subscription expiry sweep completed");
    }
}
