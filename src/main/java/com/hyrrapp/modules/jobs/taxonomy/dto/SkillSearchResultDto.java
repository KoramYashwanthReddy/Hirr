package com.hyrrapp.modules.jobs.taxonomy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SkillSearchResultDto {
    private Long id;
    private String name;
    private String canonicalName;
    private String category;
    private String matchedAlias;
    private Boolean isAliasMatch;
}
