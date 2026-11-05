package com.hyrrapp.notification.dto;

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
public class EmailStudioPublishRequest {

    private Integer targetVersionNumber;

    private Long expectedLockVersion;

    @NotBlank(message = "Change reason is required for publishing or rolling back a template version")
    @Size(max = 500, message = "Change reason must not exceed 500 characters")
    private String changeReason;

    private boolean confirmed;
}

