package com.hyrrapp.modules.resumeintelligence.orchestration.event;

import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingJobDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingJobStatus;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class ResumeProcessingJobEvent extends ApplicationEvent {
    private final ResumeProcessingJobDto job;
    private final ProcessingJobStatus previousStatus;
    private final ProcessingJobStatus newStatus;

    public ResumeProcessingJobEvent(Object source, ResumeProcessingJobDto job, ProcessingJobStatus previousStatus, ProcessingJobStatus newStatus) {
        super(source);
        this.job = job;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
    }
}

