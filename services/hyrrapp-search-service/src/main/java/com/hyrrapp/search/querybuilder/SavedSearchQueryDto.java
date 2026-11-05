package com.hyrrapp.search.querybuilder;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedSearchQueryDto implements Serializable {
    private String queryId;
    private String name;
    private String description;
    private String domain;
    private Long ownerUserId;
    private Long tenantId;
    private ConditionGroupDto rootGroup;
    private String humanReadable;
    private String compiledBooleanQuery;
    private Integer schemaVersion;
    private String visibility;
    @Builder.Default
    private List<String> labels = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastExecutedAt;
    private Integer executionCount;
}

