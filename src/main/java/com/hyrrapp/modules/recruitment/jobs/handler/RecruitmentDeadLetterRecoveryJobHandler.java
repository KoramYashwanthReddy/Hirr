package com.hyrrapp.modules.recruitment.jobs.handler;

import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.JobExecutionContext;
import com.hyrrapp.modules.jobs.handler.JobExecutionResult;
import com.hyrrapp.modules.jobs.handler.JobHandler;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentDeadLetterRecoveryJobHandler implements JobHandler {

    private final BackgroundJobRepository jobRepository;

    @Override
    public JobType getJobType() {
        return JobType.RECRUITMENT_DEAD_LETTER_RECOVERY;
    }

    @Override
    public JobExecutionResult execute(JobExecutionContext context) throws Exception {
        Page<BackgroundJobEntity> deadLetterJobs =
                jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.DEAD_LETTER, PageRequest.of(0, 50));

        long totalDeadLetters = deadLetterJobs.getTotalElements();
        log.info("Executing RECRUITMENT_DEAD_LETTER_RECOVERY: current dead letter backlog count = {}", totalDeadLetters);

        return JobExecutionResult.success("Dead letter scan completed. Total backlog: " + totalDeadLetters,
                Map.of("totalDeadLetters", totalDeadLetters, "sampleCount", deadLetterJobs.getNumberOfElements()));
    }
}

