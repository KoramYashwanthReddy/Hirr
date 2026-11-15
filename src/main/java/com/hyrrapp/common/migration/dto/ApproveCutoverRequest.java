package com.hyrrapp.common.migration.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveCutoverRequest {
    @NotBlank
    private String approvedBy;
    @NotBlank
    private String twoPersonApprover;
    private String cutoverNotes;
}

