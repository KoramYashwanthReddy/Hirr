package com.hyrrapp.modules.recruitment.jobs.handler;

import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import com.hyrrapp.modules.recruitment.notification.entity.RecruitmentNotificationDelivery;
import com.hyrrapp.modules.recruitment.notification.repository.RecruitmentNotificationDeliveryRepository;
import com.hyrrapp.modules.recruitment.notification.service.RecruitmentNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentRetryJobHandler implements JobHandler {

    private final RecruitmentNotificationDeliveryRepository deliveryRepository;
    private final RecruitmentNotificationService notificationService;

    @Override
    public JobType getJobType() {
        return JobType.RECRUITMENT_RETRY_PROCESSOR;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        LocalDateTime now = LocalDateTime.now();
        List<RecruitmentNotificationDelivery> pendingRetries =
                deliveryRepository.findByStatusAndNextRetryAtBefore("RETRY_SCHEDULED", now);

        log.info("Executing RECRUITMENT_RETRY_PROCESSOR: found {} eligible retries", pendingRetries.size());

        int retriedCount = 0;
        for (RecruitmentNotificationDelivery delivery : pendingRetries) {
            try {
                notificationService.retryDelivery(delivery.getDeliveryRef());
                retriedCount++;
            } catch (Exception ex) {
                log.warn("Failed to execute retry for delivery {}: {}", delivery.getDeliveryRef(), ex.getMessage());
            }
        }

        return JobExecutionResult.success("Processed " + retriedCount + " notification retries");
    }
}

