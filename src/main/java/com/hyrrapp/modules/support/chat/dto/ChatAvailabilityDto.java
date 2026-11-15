package com.hyrrapp.modules.support.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatAvailabilityDto {

    private boolean available;
    private int onlineAgentsCount;
    private int queuedSessionsCount;
    private int estimatedWaitTimeSeconds;
    private List<String> availableQueues;
    private String operatingHoursNotice;
}

