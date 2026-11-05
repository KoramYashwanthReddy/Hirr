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
public class SaveSearchQueryCommand implements Serializable {
    private String name;
    private String description;
    private String domain;
    private ConditionGroupDto rootGroup;
    @Builder.Default
    private String visibility = "PRIVATE";
    @Builder.Default
    private List<String> labels = new ArrayList<>();
}

