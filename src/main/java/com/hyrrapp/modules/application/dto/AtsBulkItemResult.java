package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtsBulkItemResult {

    private Long applicationId;
    private boolean success;
    private ApplicationStatus status;
    private Long assignedRecruiterId;
    private String errorMessage;
}

