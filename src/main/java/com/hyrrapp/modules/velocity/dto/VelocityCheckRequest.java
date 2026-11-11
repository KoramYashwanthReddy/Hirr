package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VelocityCheckRequest {

    @NotNull(message = "Activity type is required")
    private VelocityActivityType activityType;

    private String actorId;

    private Long companyId;

    private String resourceId;

    private String clientIp;

    @Builder.Default
    private Boolean recordTelemetry = true;
}

