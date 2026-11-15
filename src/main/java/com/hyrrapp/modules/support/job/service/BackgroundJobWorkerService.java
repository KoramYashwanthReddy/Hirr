package com.hyrrapp.modules.support.job.service;

import com.hyrrapp.modules.support.job.dto.BackgroundJobDto;

import java.time.Duration;
import java.util.Optional;

public interface BackgroundJobWorkerService {
    Optional<BackgroundJobDto> claimNextJob(String workerId, Duration leaseDuration);
    BackgroundJobDto executeJob(String jobId, String workerId);
    boolean renewLease(String jobId, String workerId, Duration extension);
    int pollAndExecuteBatch(String workerId, int batchSize, Duration leaseDuration);
}

