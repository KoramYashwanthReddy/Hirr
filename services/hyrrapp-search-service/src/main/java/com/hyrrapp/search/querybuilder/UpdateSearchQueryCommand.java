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
public class UpdateSearchQueryCommand implements Serializable {
    private String name;
    private String description;
    private ConditionGroupDto rootGroup;
    private String visibility;
    @Builder.Default
    private List<String> labels = new ArrayList<>();
}

