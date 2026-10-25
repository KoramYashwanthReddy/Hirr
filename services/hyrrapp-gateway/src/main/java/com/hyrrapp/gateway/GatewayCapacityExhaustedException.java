package com.hyrrapp.gateway;

public class GatewayCapacityExhaustedException extends RuntimeException {
    public GatewayCapacityExhaustedException(String message) {
        super(message);
    }
}
