package com.hyrrapp.modules.jobs.authenticity.dto;

import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFraudReportStatusUpdateRequest {

    @NotNull(message = "Status is mandatory")
    private JobFraudReportStatus status;

    private String assignedTo;

    private String resolutionCategory;

    private String reviewerNotes;
}
