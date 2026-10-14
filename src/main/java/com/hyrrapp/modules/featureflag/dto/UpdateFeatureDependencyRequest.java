package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.DependencyStatus;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateFeatureDependencyRequest {

    private DependencyStatus status;

    @Size(max = 500, message = "Description cannot exceed 500 characters")
    private String description;
}
