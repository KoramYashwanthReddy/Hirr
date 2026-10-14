package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferOwnershipRequest {

    @NotNull(message = "Target ownership scope is required")
    private IntegrationScope targetScope;

    /**
     * Target company ID when targetScope == COMPANY.
     */
    private Long targetCompanyId;

    /**
     * Target user ID when targetScope == PERSONAL_USER.
     */
    private Long targetUserId;

    @Size(max = 500, message = "Transfer reason must not exceed 500 characters")
    private String reason;
}
