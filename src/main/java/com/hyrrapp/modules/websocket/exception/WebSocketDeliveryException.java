package com.hyrrapp.modules.websocket.exception;

public class WebSocketDeliveryException extends RuntimeException {

    public WebSocketDeliveryException(String message) {
        super(message);
    }

    public WebSocketDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
