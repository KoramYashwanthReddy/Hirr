package com.hyrrapp.modules.jobs.authenticity.service;

import com.hyrrapp.modules.jobs.authenticity.dto.JobModerationDecisionDto;
import com.hyrrapp.modules.jobs.dto.JobResponse;

public interface JobModerationService {

    JobResponse takeModerationDecision(Long jobId, JobModerationDecisionDto decision, String actorEmail);
}
