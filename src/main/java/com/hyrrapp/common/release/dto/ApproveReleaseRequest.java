package com.hyrrapp.common.release.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveReleaseRequest {

    @NotBlank(message = "Approver is required")
    private String approver;

    private String twoPersonApprover;

    private String notes;
}

