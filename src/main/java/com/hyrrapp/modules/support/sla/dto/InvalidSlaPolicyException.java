package com.hyrrapp.modules.support.sla.dto;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidSlaPolicyException extends RuntimeException {

    public InvalidSlaPolicyException(String message) {
        super(message);
    }
}

