package com.hyrrapp.modules.support.ticket.classification.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class CreateSubcategoryRequest {

    @NotNull(message = "Parent Category ID is required")
    private Long categoryId;

    @NotBlank(message = "Subcategory code is required")
    @Pattern(regexp = "^[A-Z0-9_]{3,64}$", message = "Subcategory code must be uppercase alphanumeric with underscores (3-64 chars)")
    private String code;

    @NotBlank(message = "Subcategory name is required")
    @Size(min = 2, max = 128, message = "Subcategory name must be between 2 and 128 characters")
    private String name;

    private String description;

    @Builder.Default
    @JsonProperty("isActive")
    private Boolean isActive = true;

    @Builder.Default
    private int displayOrder = 0;

    public boolean isActive() {
        return isActive != null && isActive;
    }
}
