package com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerLifecycleOptionsDto {
    private String publicReference;
    private String currentStatus;
    private long currentVersion;
    private boolean canReopen;
    private boolean canCancel;
    private boolean canFollowUp;
    private boolean canConfirmResolution;
    private String latestResolutionSummary;
    private List<String> availableActions;
}

