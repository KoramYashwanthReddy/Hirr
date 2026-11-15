package com.hyrrapp.modules.support.security.operations.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchIncidentsRequest {

    private String status;
    private String severity;
    private String category;
    private Long companyId;
    private String query;

    @Builder.Default
    private Integer page = 0;

    @Builder.Default
    private Integer size = 20;
}

