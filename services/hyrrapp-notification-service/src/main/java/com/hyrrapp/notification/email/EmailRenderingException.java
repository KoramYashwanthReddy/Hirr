package com.hyrrapp.notification.email;

import lombok.Getter;

@Getter
public class EmailRenderingException extends RuntimeException {

    private final EmailRenderErrorCode errorCode;
    private final String templateId;
    private final String fieldName;

    public EmailRenderingException(EmailRenderErrorCode errorCode, String templateId, String fieldName, String message) {
        super(message);
        this.errorCode = errorCode;
        this.templateId = templateId;
        this.fieldName = fieldName;
    }

    public EmailRenderingException(EmailRenderErrorCode errorCode, String message) {
        this(errorCode, null, null, message);
    }
}

