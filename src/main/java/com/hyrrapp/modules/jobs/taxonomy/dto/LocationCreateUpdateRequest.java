package com.hyrrapp.modules.jobs.taxonomy.dto;

import com.hyrrapp.modules.jobs.taxonomy.enums.LocationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LocationCreateUpdateRequest {

    @NotNull(message = "Location type is required")
    private LocationType type;

    @Size(max = 50, message = "Code cannot exceed 50 characters")
    private String code;

    @NotBlank(message = "Location name is required")
    @Size(min = 2, max = 150, message = "Location name must be between 2 and 150 characters")
    private String name;

    @Size(max = 10, message = "Country code cannot exceed 10 characters")
    private String countryCode;

    private Long parentId;

    private Boolean isActive;

    private Integer displayOrder;
}
