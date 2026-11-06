package com.hyrrapp.modules.resumeintelligence.orchestration.engine;

import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingJobEntity;

public interface ResumeProcessingOrchestrator {

    /**
     * Executes the processing job through its stage lifecycle until completion, failure, or pause.
     *
     * @param jobId ID of the processing job
     * @param workerId ID of the worker executing this attempt
     */
    void executeJob(Long jobId, String workerId);

    /**
     * Executes the next eligible ready stages for the given job.
     *
     * @param job Job entity
     * @param workerId ID of the worker executing this attempt
     */
    void executeNextReadyStages(ResumeProcessingJobEntity job, String workerId);
}

