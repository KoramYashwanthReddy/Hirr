package com.hyrrapp.modules.billing.invoice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.UUID;

@Service
@Slf4j
public class LocalFileSystemInvoiceStorageService implements InvoiceStorageService {

    private final Path basePath;

    public LocalFileSystemInvoiceStorageService(
            @Value("${hyrrapp.billing.invoice.storage-dir:data/invoices}") String storageDir
    ) {
        this.basePath = Paths.get(storageDir).toAbsolutePath().normalize();
        initStorageDirectory();
    }

    private void initStorageDirectory() {
        try {
            if (!Files.exists(basePath)) {
                Files.createDirectories(basePath);
                log.info("Initialized invoice storage root directory at: {}", basePath);
            }
        } catch (IOException e) {
            log.error("Failed to initialize invoice storage root directory: {}", basePath, e);
            throw new IllegalStateException("Could not create invoice storage directory", e);
        }
    }

    @Override
    public String storeDocument(String invoiceNumber, Integer version, byte[] content) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Cannot store empty or null document content");
        }
        if (invoiceNumber == null || invoiceNumber.isBlank()) {
            throw new IllegalArgumentException("Invoice number is required for document storage");
        }

        int docVer = version != null && version > 0 ? version : 1;
        String sanitizedInvoiceNo = invoiceNumber.replaceAll("[^a-zA-Z0-9_-]", "_");

        LocalDate today = LocalDate.now();
        String yearMonth = today.format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        String relativePath = String.format("invoices/%s/%s-v%d-%s.pdf", yearMonth, sanitizedInvoiceNo, docVer, uniqueSuffix);

        Path targetPath = resolveAndValidate(relativePath);

        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }

            Path tempFile = null;
            try {
                tempFile = Files.createTempFile(parentDir, "inv-write-", ".tmp");
                Files.write(tempFile, content, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);

                try {
                    Files.move(tempFile, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(tempFile, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }

                tempFile = null; // Successfully transferred, no cleanup needed
                log.info("Stored invoice document {} at: {}", invoiceNumber, relativePath);
                return relativePath;
            } finally {
                if (tempFile != null) {
                    try {
                        Files.deleteIfExists(tempFile);
                    } catch (IOException ignored) {
                        // Suppress cleanup error to preserve primary flow
                    }
                }
            }
        } catch (IOException e) {
            log.error("I/O error storing invoice document {} at {}", invoiceNumber, targetPath, e);
            throw new RuntimeException("Failed to persist invoice document to storage: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] retrieveDocument(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            throw new IllegalArgumentException("Storage reference must not be blank");
        }

        Path targetPath = resolveAndValidate(storageReference);
        if (!Files.exists(targetPath) || !Files.isRegularFile(targetPath)) {
            throw new IllegalArgumentException("Invoice document does not exist at reference: " + storageReference);
        }

        try {
            return Files.readAllBytes(targetPath);
        } catch (IOException e) {
            log.error("Failed to read invoice document at: {}", targetPath, e);
            throw new RuntimeException("Failed to read invoice document from storage: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean exists(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            return false;
        }
        try {
            Path targetPath = resolveAndValidate(storageReference);
            return Files.exists(targetPath) && Files.isRegularFile(targetPath);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public boolean verifyIntegrity(String storageReference, String expectedSha256) {
        if (expectedSha256 == null || expectedSha256.isBlank()) {
            return false;
        }
        if (!exists(storageReference)) {
            return false;
        }

        try {
            byte[] bytes = retrieveDocument(storageReference);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            String actualHash = HexFormat.of().formatHex(hash);
            boolean match = actualHash.equalsIgnoreCase(expectedSha256.trim());
            if (!match) {
                log.warn("Integrity check failed for {}. Expected: {}, Actual: {}", storageReference, expectedSha256, actualHash);
            }
            return match;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 digest algorithm not available", e);
        } catch (Exception e) {
            log.error("Error during integrity check of {}: {}", storageReference, e.getMessage());
            return false;
        }
    }

    @Override
    public void deleteDocument(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            return;
        }
        try {
            Path targetPath = resolveAndValidate(storageReference);
            Files.deleteIfExists(targetPath);
            log.info("Deleted invoice document at: {}", storageReference);
        } catch (IOException e) {
            log.warn("Failed to delete invoice document at {}: {}", storageReference, e.getMessage());
        }
    }

    private Path resolveAndValidate(String storageReference) {
        if (storageReference.contains("\0")) {
            throw new SecurityException("Null byte detected in storage reference");
        }

        // Normalize separators
        String normalizedRef = storageReference.replace('\\', '/').trim();
        if (normalizedRef.startsWith("/")) {
            normalizedRef = normalizedRef.substring(1);
        }

        Path resolved = basePath.resolve(normalizedRef).normalize();
        if (!resolved.startsWith(basePath)) {
            log.error("Path traversal attempt detected: {} -> {}", storageReference, resolved);
            throw new SecurityException("Path traversal prohibited: " + storageReference);
        }
        return resolved;
    }
}
