package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.ProviderLifecycleStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload to transition a provider's lifecycle status (Admin only).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChangeProviderStatusRequest {

    @NotNull(message = "Target lifecycle status is required")
    private ProviderLifecycleStatus status;

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;

    public ProviderLifecycleStatus getTargetStatus() {
        return status;
    }

    public void setTargetStatus(ProviderLifecycleStatus targetStatus) {
        this.status = targetStatus;
    }

    public static class ChangeProviderStatusRequestBuilder {
        public ChangeProviderStatusRequestBuilder targetStatus(ProviderLifecycleStatus targetStatus) {
            this.status = targetStatus;
            return this;
        }
    }
}
