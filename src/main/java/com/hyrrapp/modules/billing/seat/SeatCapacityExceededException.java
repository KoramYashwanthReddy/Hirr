package com.hyrrapp.modules.billing.seat;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class SeatCapacityExceededException extends RuntimeException {
    public SeatCapacityExceededException(String message) {
        super(message);
    }
}
