package com.hyrrapp.common.observability.async;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Asynchronous execution configuration ensuring MDC context propagation to background tasks (Module 12).
 */
@Configuration
@Slf4j
public class AsyncObservabilityConfig implements AsyncConfigurer {

    @Primary
    @Bean(name = {"taskExecutor", "applicationTaskExecutor"})
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(32);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("hyrrapp-async-");
        executor.setTaskDecorator(new com.hyrrapp.common.observability.tracing.TraceContextDecorator());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (throwable, method, params) -> {
            log.error("[ASYNC-OBSERVABILITY] Uncaught exception in async method '{}': {}",
                    method.getName(), throwable.getMessage(), throwable);
        };
    }
}
