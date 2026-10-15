package com.hyrrapp.modules.websocket.dto;

/**
 * Real-time event types delivered over WebSocket.
 * These correspond to Module 14 EventType values that are relevant for real-time delivery.
 */
public enum RealtimeEventType {
    APPLICATION_CREATED,
    APPLICATION_STATUS_CHANGED,
    INTERVIEW_CREATED,
    INTERVIEW_RESCHEDULED,
    INTERVIEW_CANCELLED,
    INTERVIEW_COMPLETED,
    INTERVIEW_NO_SHOW,
    INTERVIEW_REMINDER_DUE,
    AUTOMATION_EXECUTION_UPDATED,
    VERIFICATION_MESSAGE_RECEIVED,
    NOTIFICATION_RECEIVED
}
