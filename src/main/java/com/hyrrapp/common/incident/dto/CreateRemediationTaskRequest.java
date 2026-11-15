package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRemediationTaskRequest {

    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    private String assignedOwner;

    private String verificationEvidence;
}

