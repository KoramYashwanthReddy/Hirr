package com.hyrrapp.modules.support.sla.dto;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class AmbiguousSlaPolicyException extends RuntimeException {

    public AmbiguousSlaPolicyException(String message) {
        super(message);
    }
}

