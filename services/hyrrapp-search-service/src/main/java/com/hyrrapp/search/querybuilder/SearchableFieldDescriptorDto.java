package com.hyrrapp.search.querybuilder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchableFieldDescriptorDto implements Serializable {
    private String field;
    private String displayName;
    private String domain;
    private QueryBuilderFieldType fieldType;
    @Builder.Default
    private List<QueryBuilderOperator> allowedOperators = new ArrayList<>();
    private boolean requiresRecruiterOrAdmin;
    @Builder.Default
    private List<String> exampleValues = new ArrayList<>();
}

