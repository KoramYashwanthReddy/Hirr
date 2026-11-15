package com.hyrrapp.modules.support.ticket.priority.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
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
public class CreateClassificationDefinitionRequest {

    @NotBlank(message = "Dimension type is required (PRIORITY, SEVERITY, URGENCY, IMPACT)")
    private String dimension;

    @NotBlank(message = "Code is required")
    @Size(min = 2, max = 32, message = "Code must be between 2 and 32 characters")
    private String code;

    @NotBlank(message = "Name is required")
    @Size(min = 2, max = 64, message = "Name must be between 2 and 64 characters")
    private String name;

    @Size(max = 500, message = "Description must be at most 500 characters")
    private String description;

    @NotNull(message = "Rank order is required")
    private Integer rankOrder;

    @JsonProperty("isActive")
    private Boolean active;

    private String displayColor;
    private String scopeLevel;

    @JsonProperty("requiresAdminOverride")
    private Boolean requiresAdminOverride;

    @JsonProperty("customerSelectable")
    private Boolean customerSelectable;

    public boolean isActive() {
        return active == null || active;
    }

    public boolean isRequiresAdminOverride() {
        return requiresAdminOverride != null && requiresAdminOverride;
    }

    public boolean isCustomerSelectable() {
        return customerSelectable == null || customerSelectable;
    }
}

