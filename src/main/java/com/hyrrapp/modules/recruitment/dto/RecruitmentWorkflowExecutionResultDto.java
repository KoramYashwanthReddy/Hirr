package com.hyrrapp.modules.recruitment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecruitmentWorkflowExecutionResultDto {

    private Long applicationId;
    private Long companyId;
    private String triggerEvent;
    private boolean actionExecuted;
    private String executionMessage;
    private ApplicationStatus resultingStatus;
    private Long createdTaskId;
    private String createdTaskType;
    private LocalDateTime timestamp;
}

