package com.hyrrapp.modules.jobs.taxonomy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.taxonomy.enums.LocationType;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LocationReferenceDto {
    private Long id;
    private LocationType type;
    private String code;
    private String name;
    private String countryCode;
    private Long parentId;
    private String parentName;
    private Boolean isActive;
    private Integer displayOrder;
    @Builder.Default
    private List<LocationReferenceDto> children = new ArrayList<>();
}
