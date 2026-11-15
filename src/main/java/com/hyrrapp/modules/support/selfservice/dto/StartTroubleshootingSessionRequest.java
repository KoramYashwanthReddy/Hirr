package com.hyrrapp.modules.support.selfservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartTroubleshootingSessionRequest {

    @NotBlank(message = "Flow ID is required")
    @Size(max = 64, message = "Flow ID must not exceed 64 characters")
    private String flowId;

    @Size(max = 64, message = "Company ID must not exceed 64 characters")
    private String companyId;
}

