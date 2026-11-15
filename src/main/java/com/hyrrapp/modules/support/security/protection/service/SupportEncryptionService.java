package com.hyrrapp.modules.support.security.protection.service;

import com.hyrrapp.modules.support.security.protection.dto.*;

import java.util.List;

public interface SupportEncryptionService {

    EncryptionResultDto encrypt(EncryptionRequest request);

    EncryptionResultDto encrypt(String plaintext, String aadContext);

    DecryptionResultDto decrypt(DecryptionRequest request);

    String decrypt(String serializedEnvelope, String expectedAadContext);

    List<EncryptionKeyMetadataDto> listEncryptionKeys();

    EncryptionKeyMetadataDto getActiveKeyMetadata();

    KeyRotationStatusDto rotateEncryptionKey(String initiatedBy, int gracePeriodDays);
}

