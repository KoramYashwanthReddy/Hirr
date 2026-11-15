package com.hyrrapp.modules.support.attachment.storage;

import com.hyrrapp.config.StorageProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

@Service
@Slf4j
public class LocalFileSystemSupportAttachmentStorageService implements SupportAttachmentStorageService {

    private final Path basePath;

    @org.springframework.beans.factory.annotation.Autowired
    public LocalFileSystemSupportAttachmentStorageService(@org.springframework.beans.factory.annotation.Autowired(required = false) StorageProperties storageProperties) {
        String dir = (storageProperties != null && storageProperties.getAttachments() != null)
                ? storageProperties.getAttachments()
                : "data/support-attachments";
        this.basePath = Paths.get(dir).toAbsolutePath().normalize();
        initStorageDirectory();
    }

    // Secondary constructor for flexible test configurations
    public LocalFileSystemSupportAttachmentStorageService(String storageDirectory) {
        this.basePath = Paths.get(storageDirectory != null ? storageDirectory : "data/support-attachments")
                .toAbsolutePath().normalize();
        initStorageDirectory();
    }

    private void initStorageDirectory() {
        try {
            if (!Files.exists(basePath)) {
                Files.createDirectories(basePath);
                log.info("Initialized support attachment storage directory at: {}", basePath);
            }
        } catch (IOException e) {
            log.error("Failed to initialize support attachment storage directory: {}", basePath, e);
            throw new IllegalStateException("Could not create support attachment storage directory", e);
        }
    }

    @Override
    public String storeAttachment(String ticketReference, String attachmentId, String sanitizedFilename, byte[] content, String mediaType) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Cannot store empty attachment content");
        }
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new IllegalArgumentException("Ticket reference is required");
        }
        if (attachmentId == null || attachmentId.isBlank()) {
            throw new IllegalArgumentException("Attachment ID is required");
        }

        String safeName = (sanitizedFilename != null && !sanitizedFilename.isBlank())
                ? sanitizedFilename.replaceAll("[^a-zA-Z0-9._-]", "_")
                : "attachment.bin";

        String yearMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String safeRef = ticketReference.replaceAll("[^a-zA-Z0-9_-]", "_");
        String relativeKey = String.format("tickets/%s/%s/%s-%s", safeRef, yearMonth, attachmentId, safeName);

        Path targetPath = resolveAndValidate(relativeKey);

        try {
            Path parent = targetPath.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }

            Path tempFile = Files.createTempFile(parent, "att-upload-", ".tmp");
            Files.write(tempFile, content, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);

            try {
                Files.move(tempFile, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            log.info("Stored attachment {} for ticket {} at key: {}", attachmentId, ticketReference, relativeKey);
            return relativeKey;
        } catch (IOException e) {
            log.error("I/O error persisting attachment {} to {}", attachmentId, targetPath, e);
            throw new RuntimeException("Failed to store attachment file: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] retrieveAttachment(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new IllegalArgumentException("Storage key must not be blank");
        }

        Path targetPath = resolveAndValidate(storageKey);
        if (!Files.exists(targetPath) || !Files.isRegularFile(targetPath)) {
            log.warn("Attachment file not found at storage key: {}", storageKey);
            throw new IllegalArgumentException("Attachment storage object does not exist");
        }

        try {
            return Files.readAllBytes(targetPath);
        } catch (IOException e) {
            log.error("I/O error reading attachment from {}", targetPath, e);
            throw new RuntimeException("Failed to read attachment file: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean exists(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return false;
        }
        try {
            Path targetPath = resolveAndValidate(storageKey);
            return Files.exists(targetPath) && Files.isRegularFile(targetPath);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void deleteAttachment(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        try {
            Path targetPath = resolveAndValidate(storageKey);
            Files.deleteIfExists(targetPath);
            log.info("Deleted attachment at key: {}", storageKey);
        } catch (IOException e) {
            log.warn("Failed to delete attachment at {}: {}", storageKey, e.getMessage());
        }
    }

    @Override
    public long getAttachmentSize(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return 0L;
        }
        try {
            Path targetPath = resolveAndValidate(storageKey);
            if (Files.exists(targetPath) && Files.isRegularFile(targetPath)) {
                return Files.size(targetPath);
            }
        } catch (IOException e) {
            log.warn("Could not determine size for {}: {}", storageKey, e.getMessage());
        }
        return 0L;
    }

    @Override
    public String calculateSha256(byte[] content) {
        if (content == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm not available", e);
            return null;
        }
    }

    private Path resolveAndValidate(String storageKey) {
        if (storageKey.contains("\0")) {
            throw new SecurityException("Null byte detected in storage key");
        }

        String normalized = storageKey.replace('\\', '/').trim();
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }

        Path resolved = basePath.resolve(normalized).normalize();
        if (!resolved.startsWith(basePath)) {
            log.error("Path traversal attempt detected in attachment storage: {} -> {}", storageKey, resolved);
            throw new SecurityException("Path traversal prohibited: " + storageKey);
        }
        return resolved;
    }
}

