package com.hyrrapp.modules.billing.seat.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdjustSeatLimitRequest {
    @NotNull(message = "New seat limit is required")
    private Integer newSeatLimit;

    private String reason;
}
