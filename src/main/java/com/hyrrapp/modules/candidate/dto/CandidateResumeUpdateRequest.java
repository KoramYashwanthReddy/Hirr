package com.hyrrapp.modules.candidate.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateResumeUpdateRequest {

    @Size(max = 255, message = "Original filename display name must not exceed 255 characters")
    private String originalFilename;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;
}
