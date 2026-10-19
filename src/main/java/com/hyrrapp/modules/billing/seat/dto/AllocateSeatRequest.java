package com.hyrrapp.modules.billing.seat.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AllocateSeatRequest {
    @NotNull(message = "Company member ID is required")
    private Long companyMemberId;

    private String seatType;

    private String notes;
}
