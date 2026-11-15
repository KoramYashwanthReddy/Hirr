package com.hyrrapp.modules.support.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateKnowledgeCategoryRequest {

    @NotBlank(message = "Category name cannot be blank")
    @Size(max = 128, message = "Category name cannot exceed 128 characters")
    private String name;

    private String description;
    private String parentCategoryId;
    private Integer displayOrder;
    private String status;
}
