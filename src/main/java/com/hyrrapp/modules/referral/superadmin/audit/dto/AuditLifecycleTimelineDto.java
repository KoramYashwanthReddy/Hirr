package com.hyrrapp.modules.referral.superadmin.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLifecycleTimelineDto {

    private String targetType;
    private String targetReference;
    private Long companyId;
    private Integer totalEvents;
    private String lifecycleStatus;
    private List<AuditTimelineItemDto> timelineItems;
    private String coverageNotes;
    private LocalDateTime evaluatedAt;
}

