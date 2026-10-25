package com.hyrrapp.common.recovery;

public class RestoreSafetyException extends RuntimeException {
    public RestoreSafetyException(String message) {
        super(message);
    }

    public RestoreSafetyException(String message, Throwable cause) {
        super(message, cause);
    }
}
