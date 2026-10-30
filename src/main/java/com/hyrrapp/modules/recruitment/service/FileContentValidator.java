package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Component
public class FileContentValidator {

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L; // 10MB
    public static final List<String> ALLOWED_EXTENSIONS = List.of(".pdf", ".docx", ".doc", ".png", ".jpg", ".jpeg");

    public record ValidatedFilePayload(
            String originalFilename,
            String sanitizedFilename,
            String mimeType,
            long size,
            String checksum,
            byte[] bytes
    ) {}

    public ValidatedFilePayload validateAndRead(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("File size exceeds maximum permitted limit of 10MB");
        }

        String rawFilename = file.getOriginalFilename();
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new BadRequestException("Original filename must be provided");
        }

        if (rawFilename.length() > 255) {
            throw new BadRequestException("Filename length cannot exceed 255 characters");
        }

        if (rawFilename.contains("\0") || rawFilename.contains("..") || rawFilename.contains("/") || rawFilename.contains("\\")) {
            throw new BadRequestException("Filename contains illegal or dangerous path traversal characters");
        }

        String lowerName = rawFilename.toLowerCase(Locale.ROOT);
        boolean hasAllowedExt = ALLOWED_EXTENSIONS.stream().anyMatch(lowerName::endsWith);
        if (!hasAllowedExt) {
            throw new BadRequestException("File extension not permitted. Allowed extensions: " + String.join(", ", ALLOWED_EXTENSIONS));
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded file contents: " + e.getMessage());
        }

        if (bytes.length == 0) {
            throw new BadRequestException("File bytes cannot be empty");
        }

        validateMagicBytes(lowerName, bytes);

        String detectedMime = detectMimeType(lowerName, bytes);
        String checksum = calculateSha256(bytes);
        String sanitizedFilename = rawFilename.replaceAll("[^a-zA-Z0-9._-]", "_");

        return new ValidatedFilePayload(
                rawFilename,
                sanitizedFilename,
                detectedMime,
                bytes.length,
                checksum,
                bytes
        );
    }

    private void validateMagicBytes(String lowerName, byte[] bytes) {
        // Disallow dangerous executables and scripts immediately
        if (bytes.length >= 2 && bytes[0] == 0x4D && bytes[1] == 0x5A) { // MZ header
            throw new BadRequestException("Executable binary files (MZ) are strictly prohibited");
        }

        // Check for active HTML/script injection
        String head = new String(bytes, 0, Math.min(bytes.length, 512), java.nio.charset.StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        if (head.contains("<script") || head.contains("<html") || head.contains("<!doctype html")) {
            throw new BadRequestException("Active HTML/Script content is strictly prohibited in uploaded documents");
        }

        if (lowerName.endsWith(".pdf")) {
            if (bytes.length < 4 || bytes[0] != 0x25 || bytes[1] != 0x50 || bytes[2] != 0x44 || bytes[3] != 0x46) {
                throw new BadRequestException("Corrupted or invalid PDF: missing standard %PDF signature");
            }
        } else if (lowerName.endsWith(".png")) {
            if (bytes.length < 4 || bytes[0] != (byte) 0x89 || bytes[1] != 0x50 || bytes[2] != 0x4E || bytes[3] != 0x47) {
                throw new BadRequestException("Corrupted or invalid PNG: missing standard PNG signature");
            }
        } else if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
            if (bytes.length < 3 || bytes[0] != (byte) 0xFF || bytes[1] != (byte) 0xD8 || bytes[2] != (byte) 0xFF) {
                throw new BadRequestException("Corrupted or invalid JPEG: missing standard JPEG signature");
            }
        } else if (lowerName.endsWith(".docx")) {
            // DOCX is a zip archive starting with PK\x03\x04
            if (bytes.length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B || bytes[2] != 0x03 || bytes[3] != 0x04) {
                throw new BadRequestException("Corrupted or invalid DOCX: missing standard ZIP/DOCX signature");
            }
        }
    }

    private String detectMimeType(String lowerName, byte[] bytes) {
        if (lowerName.endsWith(".pdf")) return "application/pdf";
        if (lowerName.endsWith(".png")) return "image/png";
        if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) return "image/jpeg";
        if (lowerName.endsWith(".docx")) return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if (lowerName.endsWith(".doc")) return "application/msword";
        return "application/octet-stream";
    }

    private String calculateSha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(bytes);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}

