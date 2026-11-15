package com.hyrrapp.modules.support.delivery.dto;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidDeliveryStateTransitionException extends RuntimeException {

    public InvalidDeliveryStateTransitionException(DeliveryState from, DeliveryState to) {
        super("Illegal delivery state transition from " + from + " to " + to);
    }

    public InvalidDeliveryStateTransitionException(String message) {
        super(message);
    }
}

