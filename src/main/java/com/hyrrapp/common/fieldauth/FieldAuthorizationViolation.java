package com.hyrrapp.common.fieldauth;

import org.springframework.security.access.AccessDeniedException;

public class FieldAuthorizationViolation extends AccessDeniedException {
    public FieldAuthorizationViolation(String message) {
        super(message);
    }
}
