package com.hyrrapp.modules.integration.adapter.core;

import com.hyrrapp.modules.integration.model.IntegrationCapability;

public class CapabilityNotSupportedException extends AdapterException {

    public CapabilityNotSupportedException(String providerId, IntegrationCapability capability) {
        super(AdapterErrorCode.CAPABILITY_NOT_SUPPORTED, providerId,
                String.format("Provider '%s' does not support capability '%s'", providerId, capability));
    }

    public CapabilityNotSupportedException(String providerId, String operation) {
        super(AdapterErrorCode.CAPABILITY_NOT_SUPPORTED, providerId,
                String.format("Provider '%s' does not support operation '%s'", providerId, operation));
    }
}
