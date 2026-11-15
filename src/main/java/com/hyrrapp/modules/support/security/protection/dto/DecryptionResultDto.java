package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DecryptionResultDto {

    private String plaintext;

    private String keyIdentifier;

    private boolean verified;

    private String algorithm;
}

