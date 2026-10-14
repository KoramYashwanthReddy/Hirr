package com.hyrrapp.modules.integration.adapter.core;

public class ProviderNotSupportedException extends AdapterException {

    public ProviderNotSupportedException(String providerId) {
        super(AdapterErrorCode.PROVIDER_NOT_SUPPORTED, providerId,
                "No runtime executable adapter registered for provider: " + providerId);
    }
}
