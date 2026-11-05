package com.hyrrapp.search.querybuilder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StructuredQueryBuilderRequest implements Serializable {
    private String domain;
    private ConditionGroupDto rootGroup;
    @Builder.Default
    private Integer page = 0;
    @Builder.Default
    private Integer size = 20;
    @Builder.Default
    private String sort = "relevance";
}

