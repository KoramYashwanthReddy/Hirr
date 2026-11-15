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
public class SubcategoryDto {
    private Long id;
    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private String code;
    private String name;
    private String description;
    @com.fasterxml.jackson.annotation.JsonProperty("isActive")
    private boolean isActive;
    private int displayOrder;
    private Instant createdAt;
    private Instant updatedAt;
}

