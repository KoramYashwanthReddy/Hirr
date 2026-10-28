package com.hyrrapp.modules.superadmin.dto;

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
public class SuperAdminJobActionRequest {

    @NotBlank(message = "Action is mandatory (e.g. PUBLISH, PAUSE, RESUME, CLOSE, REOPEN, APPROVE, REJECT, SUSPEND, RESTORE)")
    private String action;

    private String reason;

    private String notes;

    private Long version;

    private LocalDateTime scheduledPublishAt;
}
