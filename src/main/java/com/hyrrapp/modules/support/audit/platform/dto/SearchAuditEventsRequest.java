package com.hyrrapp.modules.support.audit.platform.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SearchAuditEventsRequest {

    private String eventCategory;
    private String eventType;
    private String actorEmail;
    private String companyScope;
    private String targetResourceType;
    private String targetResourceId;
    private String outcome;
    private String requestCorrelationId;
    private Instant startDate;
    private Instant endDate;

    @Builder.Default
    private Integer page = 0;

    @Builder.Default
    private Integer size = 20;

    @Builder.Default
    private String sortBy = "createdAt";

    @Builder.Default
    private String sortDirection = "DESC";
}

