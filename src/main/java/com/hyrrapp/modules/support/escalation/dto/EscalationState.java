package com.hyrrapp.modules.support.escalation.dto;

public enum EscalationState {
    PENDING,
    PROCESSING,
    ASSIGNED,
    AWAITING_ACKNOWLEDGEMENT,
    ACKNOWLEDGED,
    ESCALATED,
    COMPLETED,
    FAILED,
    CANCELLED
}

