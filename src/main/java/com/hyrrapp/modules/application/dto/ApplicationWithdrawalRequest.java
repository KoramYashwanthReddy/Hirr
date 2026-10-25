package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload when a candidate withdraws their application.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationWithdrawalRequest {

    /**
     * Optional reason provided by the candidate for withdrawing.
     */
    private String reason;
}
