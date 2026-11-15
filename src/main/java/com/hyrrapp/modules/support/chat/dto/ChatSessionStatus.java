package com.hyrrapp.modules.support.chat.dto;

public enum ChatSessionStatus {
    WAITING,
    QUEUED,
    ASSIGNED,
    ACTIVE,
    WAITING_FOR_CUSTOMER,
    WAITING_FOR_AGENT,
    ENDED,
    CONVERTED_TO_TICKET,
    EXPIRED;

    public boolean isTerminal() {
        return this == ENDED || this == CONVERTED_TO_TICKET || this == EXPIRED;
    }

    public boolean canAcceptMessages() {
        return this == ASSIGNED || this == ACTIVE || this == WAITING_FOR_CUSTOMER || this == WAITING_FOR_AGENT;
    }
}

