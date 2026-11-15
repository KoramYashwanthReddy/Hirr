package com.hyrrapp.modules.support.job.registry;

import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;

public interface JobHandler {
    String getSupportedJobType();
    JobExecutionResult execute(BackgroundJobEntity job);
}

