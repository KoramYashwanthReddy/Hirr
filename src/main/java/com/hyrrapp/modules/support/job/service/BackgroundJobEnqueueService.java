package com.hyrrapp.modules.support.job.service;

import com.hyrrapp.modules.support.job.dto.BackgroundJobDto;
import com.hyrrapp.modules.support.job.dto.EnqueueJobRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface BackgroundJobEnqueueService {
    BackgroundJobDto enqueueJob(EnqueueJobRequest request, String performedBy);
    Optional<BackgroundJobDto> getJobById(String jobId);
    Page<BackgroundJobDto> getJobs(String jobType, String status, Long tenantId, String correlationId, Pageable pageable);
}

