package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnlinkSupportCaseRequest {

    @NotBlank(message = "Unlink reason is required")
    private String reason;
}

