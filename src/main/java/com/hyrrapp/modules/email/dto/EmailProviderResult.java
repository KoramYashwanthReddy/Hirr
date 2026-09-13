package com.hyrrapp.modules.email.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailProviderResult {

    private boolean success;
    private String providerMessageId;
    private String errorMessage;

    public static EmailProviderResult success(String providerMessageId) {
        return EmailProviderResult.builder()
                .success(true)
                .providerMessageId(providerMessageId)
                .build();
    }

    public static EmailProviderResult failure(String errorMessage) {
        return EmailProviderResult.builder()
                .success(false)
                .errorMessage(errorMessage)
                .build();
    }
}
