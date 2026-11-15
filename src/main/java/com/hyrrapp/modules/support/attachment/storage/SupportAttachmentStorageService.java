package com.hyrrapp.modules.support.attachment.storage;

public interface SupportAttachmentStorageService {

    /**
     * Stores the attachment content securely and returns the opaque relative storage key.
     */
    String storeAttachment(String ticketReference, String attachmentId, String sanitizedFilename, byte[] content, String mediaType);

    /**
     * Retrieves the stored file bytes from the opaque storage key.
     */
    byte[] retrieveAttachment(String storageKey);

    /**
     * Checks if the storage object exists.
     */
    boolean exists(String storageKey);

    /**
     * Deletes the stored object if present.
     */
    void deleteAttachment(String storageKey);

    /**
     * Returns the object size in bytes.
     */
    long getAttachmentSize(String storageKey);

    /**
     * Computes the SHA-256 checksum for byte content integrity.
     */
    String calculateSha256(byte[] content);
}

