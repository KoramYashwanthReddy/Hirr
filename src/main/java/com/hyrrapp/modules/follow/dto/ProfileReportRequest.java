package com.hyrrapp.modules.follow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileReportRequest {

    @NotNull(message = "Target ID is required")
    private Long targetId;

    @NotBlank(message = "Target type is required (USER or COMPANY)")
    private String targetType;

    @NotBlank(message = "Report reason/category is required")
    private String reason; // e.g. SPAM, HARASSMENT, IMPERSONATION, INAPPROPRIATE_CONTENT, FRAUD, OTHER

    @Size(max = 2000, message = "Details cannot exceed 2000 characters")
    private String details;
}
