package com.hyrrapp.modules.jobs.authenticity.dto;

import com.hyrrapp.modules.jobs.authenticity.enums.JobModerationActionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobModerationDecisionDto {

    @NotNull(message = "Action type is mandatory")
    private JobModerationActionType action;

    @NotBlank(message = "Decision reason is mandatory")
    private String reason;

    private String notes;
}
