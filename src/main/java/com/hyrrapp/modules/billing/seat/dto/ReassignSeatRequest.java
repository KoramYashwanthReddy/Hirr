package com.hyrrapp.modules.billing.seat.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReassignSeatRequest {
    @NotNull(message = "Target company member ID is required")
    private Long targetCompanyMemberId;

    private String reason;

    private String notes;
}
