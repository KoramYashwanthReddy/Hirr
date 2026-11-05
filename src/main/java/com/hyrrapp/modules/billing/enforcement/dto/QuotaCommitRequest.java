package com.hyrrapp.modules.billing.enforcement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuotaCommitRequest {

    @NotBlank(message = "Reservation ID must not be blank")
    private String reservationId;

    @NotNull(message = "Company ID must not be null")
    private Long companyId;

    private String idempotencyKey;

    private String reason;
}

