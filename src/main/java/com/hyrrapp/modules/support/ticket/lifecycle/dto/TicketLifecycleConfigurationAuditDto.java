package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import lombok.Builder;
import lombok.Value;

import java.time.Instant;

@Value
@Builder
public class TicketLifecycleConfigurationAuditDto {
    String auditId;
    String configurationType;
    String configurationKey;
    String action;
    Long actorUserId;
    String actorEmail;
    String changeReason;
    String previousConfiguration;
    String newConfiguration;
    Instant createdAt;
}
