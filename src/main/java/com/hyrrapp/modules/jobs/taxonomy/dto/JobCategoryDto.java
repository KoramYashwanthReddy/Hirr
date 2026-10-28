package com.hyrrapp.modules.jobs.taxonomy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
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
public class JobCategoryDto {
    private Long id;
    private String name;
    private String slug;
    private String description;
    private Long parentId;
    private Boolean isActive;
    private Integer displayOrder;
    @Builder.Default
    private List<JobCategoryDto> children = new ArrayList<>();
}
