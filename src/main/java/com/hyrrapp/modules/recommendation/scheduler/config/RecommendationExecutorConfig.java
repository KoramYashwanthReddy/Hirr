package com.hyrrapp.modules.recommendation.scheduler.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * Thread pool executor configuration for recommendation background workloads.
 * Enforces bounded concurrency, queue limits, rejection policies, and graceful shutdown.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class RecommendationExecutorConfig {

    private final RecommendationSchedulingProperties properties;

    @Bean(name = "recommendationTaskExecutor")
    public TaskExecutor recommendationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getWorkerPoolCoreSize());
        executor.setMaxPoolSize(properties.getWorkerPoolMaxSize());
        executor.setQueueCapacity(properties.getWorkerPoolQueueCapacity());
        executor.setThreadNamePrefix("rec-worker-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();

        log.info("Initialized recommendationTaskExecutor (core={}, max={}, queue={})",
                properties.getWorkerPoolCoreSize(),
                properties.getWorkerPoolMaxSize(),
                properties.getWorkerPoolQueueCapacity());

        return executor;
    }
}
