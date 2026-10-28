package com.hyrrapp.modules.jobs.dto;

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
public class CreateJobCollectionRequest {

    @NotBlank(message = "Collection name is required")
    @Size(max = 150, message = "Collection name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    @Size(max = 30, message = "Color code must not exceed 30 characters")
    private String color;
}
