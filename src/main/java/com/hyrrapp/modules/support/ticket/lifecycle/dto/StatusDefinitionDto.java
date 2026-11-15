package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatusDefinitionDto {
    private Long id;
    private String code;
    private String name;
    private String description;
    @JsonProperty("isTerminal")
    private Boolean isTerminal;
    private String displayColor;
    private Integer rankOrder;
    @JsonProperty("isActive")
    private Boolean isActive;
    private Instant createdAt;
    private Instant updatedAt;

    public boolean isTerminal() {
        return Boolean.TRUE.equals(isTerminal);
    }

    public boolean isActive() {
        return isActive == null || Boolean.TRUE.equals(isActive);
    }
}

