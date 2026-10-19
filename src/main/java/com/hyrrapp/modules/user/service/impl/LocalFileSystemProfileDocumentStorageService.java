package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@Slf4j
public class LocalFileSystemProfileDocumentStorageService implements ProfileDocumentStorageService {

    private final Path basePath;

    public LocalFileSystemProfileDocumentStorageService(
            @Value("${hyrrapp.profile.document.storage-dir:data/documents}") String storageDir
    ) {
        this.basePath = Paths.get(storageDir).toAbsolutePath().normalize();
        initStorageDirectory();
    }

    private void initStorageDirectory() {
        try {
            if (!Files.exists(basePath)) {
                Files.createDirectories(basePath);
                log.info("Initialized profile document storage directory at: {}", basePath);
            }
        } catch (IOException e) {
            log.error("Failed to initialize profile document storage directory: {}", basePath, e);
            throw new IllegalStateException("Could not create profile document storage directory", e);
        }
    }

    @Override
    public String storeDocument(Long userId, String originalFilename, byte[] content) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Cannot store empty document content");
        }
        if (userId == null) {
            throw new IllegalArgumentException("User ID is required for document storage");
        }

        String safeFilename = originalFilename != null ? originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_") : "doc.bin";
        LocalDate today = LocalDate.now();
        String yearMonth = today.format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        String relativePath = String.format("users/%d/%s/%s-%s", userId, yearMonth, uniqueSuffix, safeFilename);

        Path targetPath = resolveAndValidate(relativePath);

        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }

            Path tempFile = Files.createTempFile(parentDir, "doc-write-", ".tmp");
            Files.write(tempFile, content, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);

            try {
                Files.move(tempFile, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            log.info("Stored profile document for user {} at: {}", userId, relativePath);
            return relativePath;
        } catch (IOException e) {
            log.error("I/O error storing profile document for user {} at {}", userId, targetPath, e);
            throw new RuntimeException("Failed to persist document to storage: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] retrieveDocument(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            throw new IllegalArgumentException("Storage reference must not be blank");
        }

        Path targetPath = resolveAndValidate(storageReference);
        if (!Files.exists(targetPath) || !Files.isRegularFile(targetPath)) {
            throw new IllegalArgumentException("Profile document does not exist at reference: " + storageReference);
        }

        try {
            return Files.readAllBytes(targetPath);
        } catch (IOException e) {
            log.error("Failed to read profile document at: {}", targetPath, e);
            throw new RuntimeException("Failed to read document from storage: " + e.getMessage(), e);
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
    public void deleteDocument(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            return;
        }
        try {
            Path targetPath = resolveAndValidate(storageReference);
            Files.deleteIfExists(targetPath);
            log.info("Deleted profile document at: {}", storageReference);
        } catch (IOException e) {
            log.warn("Failed to delete profile document at {}: {}", storageReference, e.getMessage());
        }
    }

    private Path resolveAndValidate(String storageReference) {
        if (storageReference.contains("\0")) {
            throw new SecurityException("Null byte detected in storage reference");
        }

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
