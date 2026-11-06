package com.hyrrapp.modules.resumeintelligence.orchestration.service;

public interface ResumeProcessingQueueService {

    /**
     * Enqueues a job for asynchronous execution on the worker thread pool.
     *
     * @param jobId ID of the processing job
     */
    void enqueueJob(Long jobId);

    /**
     * Scans and dispatches queued jobs.
     */
    void processQueuedJobs();

    /**
     * Recovers jobs that were left RUNNING after a server restart or lease timeout.
     */
    void recoverStaleRunningJobs();

    /**
     * Retries jobs in RETRY_WAIT whose nextRetryAt has elapsed.
     */
    void processRetryJobs();
}

