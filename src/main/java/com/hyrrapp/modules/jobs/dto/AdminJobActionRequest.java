package com.hyrrapp.modules.jobs.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminJobActionRequest {
    @NotBlank(message = "Action is required")
    private String action; // PUBLISH, PAUSE, RESUME, CLOSE, REOPEN, APPROVE, REJECT, SUSPEND, RESTORE
    private String reason;
    private String notes;
    private LocalDateTime scheduledPublishAt;
    private Long version;
}
