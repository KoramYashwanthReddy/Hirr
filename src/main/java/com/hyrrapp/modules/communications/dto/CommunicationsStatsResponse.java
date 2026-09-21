package com.hyrrapp.modules.communications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunicationsStatsResponse {
    private long totalMessages;
    private long unreadMessages;
    private long announcements;
    private long activeRecipients;
}
