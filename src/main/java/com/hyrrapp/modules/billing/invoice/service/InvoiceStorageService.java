package com.hyrrapp.modules.billing.invoice.service;

/**
 * Service abstraction for secure invoice document storage and retrieval.
 */
public interface InvoiceStorageService {

    /**
     * Stores an invoice PDF document content securely and returns the storage reference key.
     *
     * @param invoiceNumber The invoice number
     * @param version       The document version
     * @param content       The raw PDF binary bytes
     * @return The storage reference identifier (key)
     */
    String storeDocument(String invoiceNumber, Integer version, byte[] content);

    /**
     * Retrieves the binary PDF content for a given storage reference.
     *
     * @param storageReference The storage reference key
     * @return Raw PDF binary bytes
     */
    byte[] retrieveDocument(String storageReference);

    /**
     * Checks if a document exists at the given storage reference.
     *
     * @param storageReference The storage reference key
     * @return true if the document exists and is readable
     */
    boolean exists(String storageReference);

    /**
     * Verifies that the stored document content matches the expected SHA-256 hash.
     *
     * @param storageReference The storage reference key
     * @param expectedSha256   The expected SHA-256 hexadecimal hash
     * @return true if checksum matches exactly
     */
    boolean verifyIntegrity(String storageReference, String expectedSha256);

    /**
     * Deletes a stored document if retention policy allows.
     *
     * @param storageReference The storage reference key
     */
    void deleteDocument(String storageReference);
}
