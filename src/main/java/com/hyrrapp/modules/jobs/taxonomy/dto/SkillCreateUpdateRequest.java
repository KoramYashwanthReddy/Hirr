package com.hyrrapp.modules.jobs.taxonomy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillCreateUpdateRequest {

    @NotBlank(message = "Skill name is required")
    @Size(min = 1, max = 100, message = "Skill name must be between 1 and 100 characters")
    private String name;

    @Size(max = 100, message = "Category name cannot exceed 100 characters")
    private String category;

    private Long categoryId;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;

    private Boolean isActive;

    @Builder.Default
    private List<String> aliases = new ArrayList<>();
}
