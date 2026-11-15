package com.hyrrapp.modules.support.ai.provider;

public interface AiModelProvider {
    String getProviderId();
    String getDefaultModelIdentifier();
    boolean isAvailable();
    AiRawResponse execute(AiRawRequest request);
    AiRawResponse probeConnectivity();
}

