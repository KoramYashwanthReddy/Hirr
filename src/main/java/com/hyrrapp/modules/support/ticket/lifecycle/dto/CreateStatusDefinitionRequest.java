package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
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
public class CreateStatusDefinitionRequest {
    @NotBlank(message = "code is required")
    private String code;

    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "description is required")
    private String description;

    @JsonProperty("isTerminal")
    private Boolean isTerminal;

    private String displayColor;

    @NotNull(message = "rankOrder is required")
    private Integer rankOrder;

    @JsonProperty("isActive")
    private Boolean isActive;

    public boolean isTerminal() {
        return Boolean.TRUE.equals(isTerminal);
    }

    public boolean isActive() {
        return isActive == null || Boolean.TRUE.equals(isActive);
    }
}

