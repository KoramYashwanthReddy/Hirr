package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailableTransitionsResponse {
    private String publicReference;
    private String currentStatus;
    private long currentVersion;
    private boolean isTerminal;
    private List<AllowedTransitionDto> availableTransitions;
}

