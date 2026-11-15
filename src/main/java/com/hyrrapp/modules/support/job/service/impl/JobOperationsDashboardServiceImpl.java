package com.hyrrapp.modules.support.job.service.impl;

import com.hyrrapp.modules.support.job.dto.JobOperationsDashboardDto;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import com.hyrrapp.modules.support.job.repository.BackgroundJobRepository;
import com.hyrrapp.modules.support.job.repository.JobDeadLetterRepository;
import com.hyrrapp.modules.support.job.service.JobOperationsDashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobOperationsDashboardServiceImpl implements JobOperationsDashboardService {

    private final BackgroundJobRepository jobRepository;
    private final JobDeadLetterRepository deadLetterRepository;

    @Override
    @Transactional(readOnly = true)
    public JobOperationsDashboardDto getDashboardMetrics() {
        long totalJobs = jobRepository.count();
        long queuedCount = jobRepository.countByStatus("QUEUED");
        long processingCount = jobRepository.countByStatus("PROCESSING");
        long retryWaitCount = jobRepository.countByStatus("RETRY_WAIT");
        long succeededCount = jobRepository.countByStatus("SUCCEEDED");
        long failedCount = jobRepository.countByStatus("FAILED");
        long deadLetterCount = deadLetterRepository.count();
        long cancelledCount = jobRepository.countByStatus("CANCELLED");

        long completedTotal = succeededCount + failedCount + deadLetterCount;
        double successRate = completedTotal > 0 ? ((double) succeededCount / completedTotal) * 100.0 : 100.0;
        successRate = Math.round(successRate * 10.0) / 10.0;

        List<BackgroundJobEntity> allJobs = jobRepository.findAll();

        Map<String, Long> jobsByType = allJobs.stream()
                .collect(Collectors.groupingBy(BackgroundJobEntity::getJobType, Collectors.counting()));

        Map<String, Long> jobsByStatus = allJobs.stream()
                .collect(Collectors.groupingBy(BackgroundJobEntity::getStatus, Collectors.counting()));

        Map<String, Long> failuresByCategory = allJobs.stream()
                .filter(j -> j.getLastErrorCategory() != null && !"NONE".equals(j.getLastErrorCategory()))
                .collect(Collectors.groupingBy(BackgroundJobEntity::getLastErrorCategory, Collectors.counting()));

        return JobOperationsDashboardDto.builder()
                .totalJobs(totalJobs)
                .queuedCount(queuedCount)
                .processingCount(processingCount)
                .retryWaitCount(retryWaitCount)
                .succeededCount(succeededCount)
                .failedCount(failedCount)
                .deadLetterCount(deadLetterCount)
                .cancelledCount(cancelledCount)
                .successRatePercent(successRate)
                .jobsByType(jobsByType)
                .jobsByStatus(jobsByStatus)
                .failuresByCategory(failuresByCategory)
                .build();
    }
}

