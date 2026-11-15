package com.hyrrapp.modules.support.ticket.classification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCategoryRequest {

    @NotBlank(message = "Category code is required")
    @Pattern(regexp = "^[A-Z0-9_]{3,64}$", message = "Category code must be uppercase alphanumeric with underscores (3-64 chars)")
    private String code;

    @NotBlank(message = "Category name is required")
    @Size(min = 2, max = 128, message = "Category name must be between 2 and 128 characters")
    private String name;

    private String description;

    @Builder.Default
    @JsonProperty("isActive")
    private Boolean isActive = true;

    @Builder.Default
    private int displayOrder = 0;

    @Builder.Default
    private String applicableScope = "ALL";

    public boolean isActive() {
        return isActive != null && isActive;
    }
}
