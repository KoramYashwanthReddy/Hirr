package com.hyrrapp.modules.support.job.service;

import com.hyrrapp.modules.support.job.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface BackgroundJobRecoveryService {
    int recoverStaleLeases();
    BackgroundJobDto requeueDeadLetterJob(String jobId, RequeueJobRequest request, String performedBy);
    BackgroundJobDto cancelJob(String jobId, CancelJobRequest request, String performedBy);
    Page<JobDeadLetterDto> getDeadLetterJobs(Pageable pageable);
    List<JobRetryPolicyDto> getAllRetryPolicies();
    JobRetryPolicyDto createRetryPolicy(CreateRetryPolicyRequest request, String performedBy);
    JobRetryPolicyDto updateRetryPolicy(String policyId, UpdateRetryPolicyRequest request, String performedBy);
}

