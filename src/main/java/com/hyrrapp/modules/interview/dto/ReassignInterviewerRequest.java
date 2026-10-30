package com.hyrrapp.modules.interview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReassignInterviewerRequest {

    @NotNull(message = "New interviewer ID is required")
    private Long newInterviewerId;

    @NotBlank(message = "Reassignment reason is required")
    @Size(max = 1000, message = "Reassignment reason cannot exceed 1000 characters")
    private String reason;

    @Size(max = 1000, message = "Notes cannot exceed 1000 characters")
    private String notes;
}

