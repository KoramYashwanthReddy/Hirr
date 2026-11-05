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
public class QueryBuilderPreviewDto implements Serializable {
    private String humanReadable;
    private String compiledBooleanQuery;
    private String domain;
    private boolean valid;
    @Builder.Default
    private List<String> validationMessages = new ArrayList<>();
}

