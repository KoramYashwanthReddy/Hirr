package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.FeatureAuditEventType;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditResourceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureAuditFilterRequest {

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;

    private String search;
    private FeatureAuditEventType eventType;
    private String action;
    private FeatureAuditResourceType resourceType;
    private Long resourceId;
    private String featureKey;
    private String environmentKey;
    private Long companyId;
    private String actorEmail;
    private AuditOutcome outcome;
    private Instant startDate;
    private Instant endDate;

    @Builder.Default
    private String sortBy = "timestamp";

    @Builder.Default
    private String sortDirection = "DESC";
}
