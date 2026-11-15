package com.hyrrapp.modules.jobs.postlaunch.dto;

import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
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
public class UpdateDefectStatusRequest {

    @NotNull(message = "Target status is required")
    private DefectStatus targetStatus;

    @Size(max = 2000, message = "Resolution details cannot exceed 2000 characters")
    private String resolutionDetails;

    @Size(max = 1000, message = "Verification notes cannot exceed 1000 characters")
    private String verificationNotes;
}

