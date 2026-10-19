package com.hyrrapp.modules.billing.seat;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class IneligibleSeatMemberException extends RuntimeException {
    public IneligibleSeatMemberException(String message) {
        super(message);
    }
}
