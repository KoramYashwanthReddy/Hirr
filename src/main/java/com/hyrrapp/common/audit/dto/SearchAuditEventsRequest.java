package com.hyrrapp.common.audit.dto;

import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchAuditEventsRequest {
    private String category;
    private String actorEmail;
    private String companyScope;
    private String outcome;
    private Instant startTime;
    private Instant endTime;
    @Builder.Default
    private int page = 0;
    @Builder.Default
    private int size = 20;
}

