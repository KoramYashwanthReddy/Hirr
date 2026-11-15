package com.hyrrapp.modules.support.ticket.history.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketHistoryRecordDto {
    private String historyId;
    private Long ticketId;
    private String publicReference;
    private String activityType;
    private String summary;
    private String description;
    private Long actorUserId;
    private String actorEmail;
    private String actorDisplayName;
    private String actorType;
    private String previousValue;
    private String newValue;
    private String fieldName;
    private String reason;
    private String visibility;
    private Map<String, Object> metadata;
    private String correlationId;
    private Instant createdAt;

    public boolean isCustomerVisible() {
        return "CUSTOMER_VISIBLE".equalsIgnoreCase(visibility);
    }
}

