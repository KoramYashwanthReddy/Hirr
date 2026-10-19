package com.hyrrapp.modules.billing.risk.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddCaseNotesRequest {

    @NotBlank(message = "notes is required")
    private String notes;
}
