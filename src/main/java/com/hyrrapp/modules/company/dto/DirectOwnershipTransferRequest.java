package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for transferring company ownership to another active team member.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DirectOwnershipTransferRequest {

    @NotNull(message = "New owner user ID is required")
    private Long newOwnerUserId;

    private String reason;
}
