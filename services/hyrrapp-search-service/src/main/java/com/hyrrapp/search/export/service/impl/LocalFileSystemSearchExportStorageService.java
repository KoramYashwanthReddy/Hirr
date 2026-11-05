package com.hyrrapp.search.export.service.impl;

import com.hyrrapp.search.export.service.SearchExportStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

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
public class LocalFileSystemSearchExportStorageService implements SearchExportStorageService {

    private final Path basePath;

    public LocalFileSystemSearchExportStorageService(
            @Value("${hyrrapp.search.export.storage-dir:data/reports}") String storageDir
    ) {
        this.basePath = Paths.get(storageDir).toAbsolutePath().normalize();
        initStorageDirectory();
    }

    private void initStorageDirectory() {
        try {
            if (!Files.exists(basePath)) {
                Files.createDirectories(basePath);
                log.info("Initialized search export storage directory in search service at: {}", basePath);
            }
        } catch (IOException e) {
            log.error("Failed to initialize search export storage directory: {}", basePath, e);
            throw new IllegalStateException("Could not create search export storage directory", e);
        }
    }

    @Override
    public String storeReportFile(String reportId, String extension, byte[] content) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Cannot store empty or null report content");
        }
        if (reportId == null || reportId.isBlank()) {
            throw new IllegalArgumentException("Report ID is required for storage");
        }

        String ext = (extension != null && extension.startsWith(".")) ? extension : ".csv";
        String sanitizedReportId = reportId.replaceAll("[^a-zA-Z0-9_-]", "_");

        LocalDate today = LocalDate.now();
        String yearMonth = today.format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        String relativePath = String.format("reports/%s/%s-%s%s", yearMonth, sanitizedReportId, uniqueSuffix, ext);

        Path targetPath = resolveAndValidate(relativePath);

        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }

            Path tempFile = Files.createTempFile(parentDir, "rpt-write-", ".tmp");
            Files.write(tempFile, content, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);

            try {
                Files.move(tempFile, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            log.info("Stored search report {} at: {}", reportId, relativePath);
            return relativePath;
        } catch (IOException e) {
            log.error("I/O error storing search report {} at {}", reportId, targetPath, e);
            throw new RuntimeException("Failed to persist search report to storage: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] retrieveReportFile(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            throw new IllegalArgumentException("Storage path must not be blank");
        }

        Path targetPath = resolveAndValidate(storagePath);
        if (!Files.exists(targetPath) || !Files.isRegularFile(targetPath)) {
            throw new IllegalArgumentException("Search report file does not exist at path: " + storagePath);
        }

        try {
            return Files.readAllBytes(targetPath);
        } catch (IOException e) {
            log.error("Failed to read search report file at: {}", targetPath, e);
            throw new RuntimeException("Failed to read search report from storage: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean exists(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            return false;
        }
        try {
            Path targetPath = resolveAndValidate(storagePath);
            return Files.exists(targetPath) && Files.isRegularFile(targetPath);
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void deleteReportFile(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            return;
        }
        try {
            Path targetPath = resolveAndValidate(storagePath);
            Files.deleteIfExists(targetPath);
            log.info("Deleted search report file at: {}", storagePath);
        } catch (IOException e) {
            log.warn("Failed to delete search report file at {}: {}", storagePath, e.getMessage());
        }
    }

    @Override
    public boolean verifyIntegrity(String storagePath, String expectedSha256) {
        if (expectedSha256 == null || expectedSha256.isBlank()) {
            return false;
        }
        if (!exists(storagePath)) {
            return false;
        }

        try {
            byte[] bytes = retrieveReportFile(storagePath);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            String actualHash = HexFormat.of().formatHex(hash);
            boolean match = actualHash.equalsIgnoreCase(expectedSha256.trim());
            if (!match) {
                log.warn("Integrity check failed for {}. Expected: {}, Actual: {}", storagePath, expectedSha256, actualHash);
            }
            return match;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 digest algorithm not available", e);
        } catch (Exception e) {
            log.error("Error during integrity check of {}: {}", storagePath, e.getMessage());
            return false;
        }
    }

    private Path resolveAndValidate(String storagePath) {
        if (storagePath.contains("\0")) {
            throw new SecurityException("Null byte detected in storage path");
        }

        String normalizedRef = storagePath.replace('\\', '/').trim();
        if (normalizedRef.startsWith("/")) {
            normalizedRef = normalizedRef.substring(1);
        }

        Path resolved = basePath.resolve(normalizedRef).normalize();
        if (!resolved.startsWith(basePath)) {
            log.error("Path traversal attempt detected: {} -> {}", storagePath, resolved);
            throw new SecurityException("Path traversal prohibited: " + storagePath);
        }
        return resolved;
    }
}

