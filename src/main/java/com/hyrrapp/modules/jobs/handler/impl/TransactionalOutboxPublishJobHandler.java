package com.hyrrapp.modules.jobs.handler.impl;

import com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher;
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
public class TransactionalOutboxPublishJobHandler implements JobHandler {

    private final ReliableOutboxEventPublisher outboxPublisher;

    @Override
    public JobType getJobType() {
        return JobType.TRANSACTIONAL_OUTBOX_PUBLISH;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        log.info("Executing TransactionalOutboxPublishJobHandler: jobId={}", context.getJobId());
        int count = outboxPublisher.publishPendingEvents();
        return JobExecutionResult.success("Outbox publication sweep completed", Map.of("publishedEvents", count));
    }
}
