package com.hyrrapp.modules.jobs.handler;

import com.hyrrapp.modules.jobs.enums.JobType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Slf4j
public class JobHandlerRegistry {

    private final Map<JobType, JobHandler> handlers = new ConcurrentHashMap<>();

    public JobHandlerRegistry(List<JobHandler> handlerList) {
        if (handlerList != null) {
            for (JobHandler handler : handlerList) {
                register(handler);
            }
        }
    }

    public void register(JobHandler handler) {
        if (handler != null && handler.getJobType() != null) {
            handlers.put(handler.getJobType(), handler);
            log.info("Registered background JobHandler for type: {}", handler.getJobType());
        }
    }

    public Optional<JobHandler> getHandler(JobType jobType) {
        if (jobType == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlers.get(jobType));
    }

    public boolean hasHandler(JobType jobType) {
        return jobType != null && handlers.containsKey(jobType);
    }
}
