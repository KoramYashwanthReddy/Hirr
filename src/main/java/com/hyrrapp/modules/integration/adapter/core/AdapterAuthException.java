package com.hyrrapp.modules.integration.adapter.core;

import lombok.Getter;

@Getter
public class AdapterAuthException extends AdapterException {

    private final boolean expired;
    private final boolean revoked;

    public AdapterAuthException(String providerId, String message, boolean expired, boolean revoked, String correlationId) {
        super(expired ? AdapterErrorCode.AUTHORIZATION_EXPIRED :
                        (revoked ? AdapterErrorCode.AUTHORIZATION_REVOKED : AdapterErrorCode.AUTHENTICATION_REQUIRED),
                providerId, message, null, 401, correlationId, null);
        this.expired = expired;
        this.revoked = revoked;
    }
}
