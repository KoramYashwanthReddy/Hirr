package com.hyrrapp.modules.support.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSubscriptionRequest {
    private String destinationUrl;
    private List<String> selectedEventTypes;
    private String contractVersion;
    private String status; // ACTIVE, SUSPENDED, ARCHIVED
}

