package com.hyrrapp.modules.billing.seat;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class DuplicateSeatAllocationException extends RuntimeException {
    public DuplicateSeatAllocationException(String message) {
        super(message);
    }
}
