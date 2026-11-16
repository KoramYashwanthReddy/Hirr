package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAllowedTransitionRequest {
    private String transitionKey;

    @NotBlank(message = "fromStatus is required")
    private String fromStatus;

    @NotBlank(message = "toStatus is required")
    private String toStatus;

    private List<String> allowedRoles;

    @JsonProperty("requiresReason")
    private Boolean requiresReason;

    @JsonProperty("requiresResolutionSummary")
    private Boolean requiresResolutionSummary;

    private String description;

    @JsonProperty("isActive")
    private Boolean isActive;

    @NotBlank(message = "changeReason is required")
    @Size(max = 500, message = "changeReason must not exceed 500 characters")
    private String changeReason;

    public boolean isRequiresReason() {
        return Boolean.TRUE.equals(requiresReason);
    }

    public boolean isRequiresResolutionSummary() {
        return Boolean.TRUE.equals(requiresResolutionSummary);
    }

    public boolean isActive() {
        return isActive == null || Boolean.TRUE.equals(isActive);
    }
}

