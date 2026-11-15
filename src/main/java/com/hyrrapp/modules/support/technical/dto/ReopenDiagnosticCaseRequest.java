package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReopenDiagnosticCaseRequest {

    @NotBlank(message = "Reopen reason is required")
    private String reason;
}

