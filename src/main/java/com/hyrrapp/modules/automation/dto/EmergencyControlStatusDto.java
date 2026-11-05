package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.enums.ActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

/**
 * Real-time operational status of emergency controls and kill switches (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyControlStatusDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean globalKillSwitchActive;
    private String globalKillSwitchReason;
    private String globalKillSwitchUpdatedBy;
    private LocalDateTime globalKillSwitchUpdatedAt;

    @Builder.Default
    private Set<ActionType> disabledActionTypes = new HashSet<>();

    private long pausedWorkflowsCount;
    private long totalWorkflowsCount;
}

