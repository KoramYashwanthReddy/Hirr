package com.hyrrapp.modules.resumeintelligence.orchestration.event;

import com.hyrrapp.modules.resumeintelligence.orchestration.dto.ResumeProcessingStageDto;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class ResumeProcessingStageEvent extends ApplicationEvent {
    private final Long jobId;
    private final ResumeProcessingStageDto stage;
    private final ProcessingStageStatus previousStatus;
    private final ProcessingStageStatus newStatus;

    public ResumeProcessingStageEvent(Object source, Long jobId, ResumeProcessingStageDto stage, ProcessingStageStatus previousStatus, ProcessingStageStatus newStatus) {
        super(source);
        this.jobId = jobId;
        this.stage = stage;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
    }
}

