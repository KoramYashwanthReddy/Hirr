package com.hyrrapp.modules.support.escalation.dto;

public enum EscalationTriggerType {
    SLA_FIRST_RESPONSE_BREACH,
    SLA_RESOLUTION_BREACH,
    CRITICAL_SEVERITY,
    HIGH_IMPACT,
    MANUAL_ESCALATION,
    AGENT_UNAVAILABLE
}

