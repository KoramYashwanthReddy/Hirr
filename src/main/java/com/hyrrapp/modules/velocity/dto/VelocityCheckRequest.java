package com.hyrrapp.modules.velocity.dto;

import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VelocityCheckRequest {

    @NotNull(message = "Activity type is required")
    private VelocityActivityType activityType;

    @Size(max = 128)
    private String actorId;

    private Long companyId;

    @Size(max = 128)
    private String resourceId;

    @Size(max = 64)
    private String clientIp;

    @Builder.Default
    private Boolean recordTelemetry = true;
}

