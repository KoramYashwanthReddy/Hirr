package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AllowedTransitionDto {
    private Long id;
    private String transitionKey;
    private String fromStatus;
    private String toStatus;
    private List<String> allowedRoles;
    @JsonProperty("requiresReason")
    private Boolean requiresReason;
    @JsonProperty("requiresResolutionSummary")
    private Boolean requiresResolutionSummary;
    private String description;
    @JsonProperty("isActive")
    private Boolean isActive;
    private Instant createdAt;
    private Instant updatedAt;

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

