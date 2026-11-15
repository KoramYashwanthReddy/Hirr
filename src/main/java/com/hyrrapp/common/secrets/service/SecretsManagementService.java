package com.hyrrapp.common.secrets.service;

import com.hyrrapp.common.secrets.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface SecretsManagementService {

    SecretsCatalogDto getCatalog();

    SecretsSummaryDto getSummary();

    List<SecretMetadataDto> getSecretsMetadata();

    List<SecretVersionDto> getSecretVersions(String secretKey);

    RotateCredentialResultDto rotateCredential(RotateCredentialRequest request, UserPrincipal actor, String ipAddress);

    SecretVersionDto retireSecretVersion(RetireSecretVersionRequest request, UserPrincipal actor, String ipAddress);

    ProductionConfigValidationResultDto validateProductionConfiguration(UserPrincipal actor, String ipAddress);

    List<SecretsAuditDto> getAuditLedger();

    String maskSecretValue(String secretValue);

    void recordSecretAudit(String secretKey, String action, String actorUsername, String actorRole, String ipAddress, String outcome, String details);
}

