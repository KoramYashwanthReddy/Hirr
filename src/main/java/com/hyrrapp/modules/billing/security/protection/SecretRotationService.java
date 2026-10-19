package com.hyrrapp.modules.billing.security.protection;

public interface SecretRotationService {

    /**
     * Executes a controlled administrative secret rotation.
     * Validates input, encrypts at rest, updates setting, audits the operation, and records history.
     *
     * @param request rotation payload with target key, new plaintext value, and reason
     * @param actorEmail authenticated administrator email
     * @return rotation result with safe metadata
     */
    SecretRotationResultDto rotateSecret(SecretRotationRequest request, String actorEmail);
}
