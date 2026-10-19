package com.hyrrapp.modules.billing.audit.dto;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditResourceTimelineDto {

    private String targetEntity;
    private String targetEntityId;
    private int totalEvents;
    @Builder.Default
    private List<BillingAuditLogDto> timeline = new ArrayList<>();
}
