package com.hyrrapp.modules.automation.dto;

import com.hyrrapp.modules.automation.enums.EventType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * Payload to execute a safe workflow dry-run (Module 33).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowDryRunRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long workflowId;

    private EventType eventType;

    @NotNull(message = "Simulated event payload is required")
    @Builder.Default
    private Map<String, Object> payload = new HashMap<>();

    @Builder.Default
    private boolean strictNoSideEffects = true;
}

