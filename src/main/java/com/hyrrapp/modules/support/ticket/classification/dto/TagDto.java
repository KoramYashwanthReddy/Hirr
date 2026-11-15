package com.hyrrapp.modules.support.ticket.classification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TagDto {
    private Long id;
    private String tagKey;
    private String name;
    private String description;
    @com.fasterxml.jackson.annotation.JsonProperty("isActive")
    private boolean isActive;
    private String scope;
    private int usageCount;
    private Instant createdAt;
    private Instant updatedAt;
}

