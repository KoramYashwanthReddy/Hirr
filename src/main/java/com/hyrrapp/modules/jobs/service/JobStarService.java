package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.jobs.dto.JobStarStatusResponse;
import com.hyrrapp.modules.jobs.dto.JobStarredItemDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface JobStarService {

    JobStarStatusResponse starJob(Long userId, Long jobId);

    JobStarStatusResponse unstarJob(Long userId, Long jobId);

    JobStarStatusResponse getStarStatus(Long userId, Long jobId);

    Page<JobStarredItemDto> getStarredJobs(Long userId, Pageable pageable);

    long reconcileStarCount(Long jobId);
}
