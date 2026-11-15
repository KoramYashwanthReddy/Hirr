package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishCommunicationRequest {

    private LocalDateTime scheduledPublishAt;

    private List<String> targetChannels;

    private boolean dispatchNotificationsImmediately;
}

