package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.modules.company.service.CompanyBrandingStorageService;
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
public class LocalFileSystemCompanyBrandingStorageService implements CompanyBrandingStorageService {

    private final Path basePath;

    public LocalFileSystemCompanyBrandingStorageService(
            @Value("${hyrrapp.company.branding.storage-dir:data/company-branding}") String storageDir
    ) {
        this.basePath = Paths.get(storageDir).toAbsolutePath().normalize();
        initStorageDirectory();
    }

    private void initStorageDirectory() {
        try {
            if (!Files.exists(basePath)) {
                Files.createDirectories(basePath);
                log.info("Initialized company branding storage directory at: {}", basePath);
            }
        } catch (IOException e) {
            log.error("Failed to initialize company branding storage directory: {}", basePath, e);
            throw new IllegalStateException("Could not create company branding storage directory", e);
        }
    }

    @Override
    public String storeAsset(Long companyId, String assetType, String originalFilename, byte[] content) {
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("Cannot store empty asset content");
        }
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID is required for asset storage");
        }

        validateImageBytes(content);

        String safeType = (assetType != null && !assetType.isBlank())
                ? assetType.replaceAll("[^a-zA-Z0-9_-]", "").toLowerCase()
                : "misc";

        String extension = detectImageExtension(content);
        String safeBasename = "asset";
        if (originalFilename != null && !originalFilename.isBlank()) {
            String sanitized = originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_");
            int lastDot = sanitized.lastIndexOf('.');
            if (lastDot > 0) {
                safeBasename = sanitized.substring(0, lastDot);
            } else {
                safeBasename = sanitized;
            }
        }

        LocalDate today = LocalDate.now();
        String yearMonth = today.format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        String relativePath = String.format("companies/%d/%s/%s/%s-%s.%s",
                companyId, safeType, yearMonth, uniqueSuffix, safeBasename, extension);

        Path targetPath = resolveAndValidate(relativePath);

        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }

            Path tempFile = Files.createTempFile(parentDir, "brand-write-", ".tmp");
            Files.write(tempFile, content, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);

            try {
                Files.move(tempFile, targetPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }

            log.info("Stored branding asset for company {} [{}] at: {}", companyId, safeType, relativePath);
            return relativePath;
        } catch (IOException e) {
            log.error("I/O error storing branding asset for company {} at {}", companyId, targetPath, e);
            throw new RuntimeException("Failed to persist asset to storage: " + e.getMessage(), e);
        }
    }

    @Override
    public byte[] retrieveAsset(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            throw new IllegalArgumentException("Storage reference must not be blank");
        }

        Path targetPath = resolveAndValidate(storageReference);
        if (!Files.exists(targetPath) || !Files.isRegularFile(targetPath)) {
            throw new IllegalArgumentException("Branding asset does not exist at reference: " + storageReference);
        }

        try {
            return Files.readAllBytes(targetPath);
        } catch (IOException e) {
            log.error("Failed to read branding asset at: {}", targetPath, e);
            throw new RuntimeException("Failed to read asset from storage: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteAsset(String storageReference) {
        if (storageReference == null || storageReference.isBlank()) {
            return false;
        }

        try {
            Path targetPath = resolveAndValidate(storageReference);
            if (Files.exists(targetPath)) {
                boolean deleted = Files.deleteIfExists(targetPath);
                log.info("Deleted branding asset at: {}", storageReference);
                return deleted;
            }
            return true;
        } catch (Exception e) {
            log.warn("Failed to delete branding asset at reference {}: {}", storageReference, e.getMessage());
            return false;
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

    private Path resolveAndValidate(String relativePath) {
        Path resolved = basePath.resolve(relativePath).normalize();
        if (!resolved.startsWith(basePath)) {
            log.error("Path traversal attempt detected in branding storage: {}", relativePath);
            throw new SecurityException("Invalid asset path traversal attempt: " + relativePath);
        }
        return resolved;
    }

    private void validateImageBytes(byte[] bytes) {
        if (bytes.length < 8) {
            throw new IllegalArgumentException("Asset file content is too small to be a valid image");
        }

        // JPEG: FF D8 FF
        boolean isJpeg = (bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF);

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        boolean isPng = (bytes[0] == (byte) 0x89 && bytes[1] == (byte) 0x50 && bytes[2] == (byte) 0x4E && bytes[3] == (byte) 0x47);

        // GIF: 47 49 46 38
        boolean isGif = (bytes[0] == (byte) 0x47 && bytes[1] == (byte) 0x49 && bytes[2] == (byte) 0x46 && bytes[3] == (byte) 0x38);

        // WEBP: RIFF....WEBP (52 49 46 46 .... 57 45 42 50)
        boolean isWebp = bytes.length >= 12
                && bytes[0] == (byte) 0x52 && bytes[1] == (byte) 0x49 && bytes[2] == (byte) 0x46 && bytes[3] == (byte) 0x46
                && bytes[8] == (byte) 0x57 && bytes[9] == (byte) 0x45 && bytes[10] == (byte) 0x42 && bytes[11] == (byte) 0x50;

        if (!isJpeg && !isPng && !isGif && !isWebp) {
            throw new IllegalArgumentException("Unsupported or invalid image file. Allowed image formats are PNG, JPEG, WEBP, and GIF.");
        }
    }

    private String detectImageExtension(byte[] bytes) {
        if (bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF) {
            return "jpg";
        }
        if (bytes[0] == (byte) 0x89 && bytes[1] == (byte) 0x50 && bytes[2] == (byte) 0x4E && bytes[3] == (byte) 0x47) {
            return "png";
        }
        if (bytes[0] == (byte) 0x47 && bytes[1] == (byte) 0x49 && bytes[2] == (byte) 0x46 && bytes[3] == (byte) 0x38) {
            return "gif";
        }
        if (bytes.length >= 12 && bytes[8] == (byte) 0x57 && bytes[9] == (byte) 0x45 && bytes[10] == (byte) 0x42 && bytes[11] == (byte) 0x50) {
            return "webp";
        }
        return "png";
    }
}
