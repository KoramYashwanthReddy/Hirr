package com.hyrrapp.search.index;

public record ProvisioningResult(
        ProvisioningStatus status,
        String indexName,
        String message,
        boolean success
) {
    public static ProvisioningResult created(String indexName) {
        return new ProvisioningResult(ProvisioningStatus.CREATED, indexName, "Index created successfully with aliases", true);
    }

    public static ProvisioningResult alreadyExists(String indexName) {
        return new ProvisioningResult(ProvisioningStatus.ALREADY_EXISTS, indexName, "Index already exists. Preserved without modification", true);
    }

    public static ProvisioningResult skippedDisabled(String indexName) {
        return new ProvisioningResult(ProvisioningStatus.SKIPPED_DISABLED, indexName, "OpenSearch integration is disabled (zero-dependency mode)", true);
    }

    public static ProvisioningResult error(String indexName, String message) {
        return new ProvisioningResult(ProvisioningStatus.ERROR, indexName, message, false);
    }
}

