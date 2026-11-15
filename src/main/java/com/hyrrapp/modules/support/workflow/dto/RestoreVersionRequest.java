package com.hyrrapp.modules.support.workflow.dto;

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
public class RestoreVersionRequest {

    @NotNull(message = "sourceVersionNumber is required")
    private Integer sourceVersionNumber;

    @NotBlank(message = "justification is required")
    private String justification;

    @Builder.Default
    private boolean publishImmediately = false;
}

