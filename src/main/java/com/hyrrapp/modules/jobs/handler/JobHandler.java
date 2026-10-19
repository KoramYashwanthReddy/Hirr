package com.hyrrapp.modules.jobs.handler;

import com.hyrrapp.modules.jobs.enums.JobType;

public interface JobHandler {

    JobType getJobType();

    JobExecutionResult execute(JobExecutionContext context) throws Exception;
}
