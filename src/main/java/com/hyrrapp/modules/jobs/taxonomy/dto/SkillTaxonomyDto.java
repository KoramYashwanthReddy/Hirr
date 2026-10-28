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
public class SkillTaxonomyDto {
    private Long id;
    private String name;
    private String searchKey;
    private String category;
    private Long categoryId;
    private String categoryName;
    private Boolean isActive;
    private String description;
    @Builder.Default
    private List<String> aliases = new ArrayList<>();
}
