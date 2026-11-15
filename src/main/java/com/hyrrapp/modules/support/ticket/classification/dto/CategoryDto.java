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
public class CategoryDto {
    private Long id;
    private String code;
    private String name;
    private String description;
    @com.fasterxml.jackson.annotation.JsonProperty("isActive")
    private boolean isActive;
    private int displayOrder;
    private String applicableScope;
    private int subcategoriesCount;
    private Instant createdAt;
    private Instant updatedAt;
}

