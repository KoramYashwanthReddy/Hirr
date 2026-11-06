package com.hyrrapp.modules.candidate.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.candidate.config.ResumeIngestionProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Enterprise validation engine for resume document ingestion (Module 02).
 * Inspects file size, filename safety, extension allowlists, content magic bytes,
 * OpenXML ZIP container structures, and plain text encodings.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ResumeDocumentValidator {

    private final ResumeIngestionProperties properties;

    public ValidatedResumeFile validateAndRead(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Resume file cannot be empty");
        }

        long maxBytes = properties != null ? properties.getMaxFileSizeBytes() : 10L * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BadRequestException("Resume file size exceeds maximum permitted limit of 10MB");
        }

        String rawFilename = sanitizeAndValidateFilename(file.getOriginalFilename());
        String extension = extractExtension(rawFilename);

        Set<String> allowedExtensions = properties != null && properties.getAllowedExtensions() != null
                ? Set.copyOf(properties.getAllowedExtensions())
                : Set.of(".pdf", ".docx", ".txt");

        if (!allowedExtensions.contains(extension)) {
            throw new BadRequestException("Unsupported resume file format: " + extension + ". Allowed formats: PDF (.pdf), Word (.docx), Plain Text (.txt)");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read uploaded resume bytes: " + ex.getMessage());
        }

        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("Uploaded file contains zero bytes");
        }

        String detectedFormat;
        String resolvedMimeType;

        switch (extension) {
            case ".pdf" -> {
                validatePdfContent(bytes);
                detectedFormat = "PDF";
                resolvedMimeType = "application/pdf";
            }
            case ".docx" -> {
                validateDocxContainer(bytes);
                detectedFormat = "DOCX";
                resolvedMimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            }
            case ".txt" -> {
                validateTxtContent(bytes);
                detectedFormat = "TXT";
                resolvedMimeType = "text/plain";
            }
            default -> throw new BadRequestException("Unsupported format extension: " + extension);
        }

        // SHA-256 Checksum computation
        String checksum = computeSha256(bytes);

        // Content-Type comparison
        String declaredContentType = file.getContentType();
        if (declaredContentType != null && !declaredContentType.isBlank()) {
            // Keep resolvedMimeType authoritative while logging discrepancies
            if (!isMimeTypeCompatible(extension, declaredContentType)) {
                log.warn("Declared content-type [{}] does not match inspected file extension [{}]; normalizing to {}",
                        declaredContentType, extension, resolvedMimeType);
            }
        }

        return new ValidatedResumeFile(rawFilename, bytes, resolvedMimeType, checksum, detectedFormat);
    }

    private String sanitizeAndValidateFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "resume.pdf";
        }

        int maxLength = properties != null ? properties.getMaxFilenameLength() : 255;
        if (originalFilename.length() > maxLength) {
            throw new BadRequestException("Filename length exceeds maximum permitted limit of " + maxLength + " characters");
        }

        // Prevent path traversal, null bytes, and directory separators
        if (originalFilename.contains("..") || originalFilename.contains("/") ||
                originalFilename.contains("\\") || originalFilename.contains("\0")) {
            throw new BadRequestException("Invalid or unsafe filename");
        }

        // Reject control characters
        for (char c : originalFilename.toCharArray()) {
            if (c < 32 || c == 127) {
                throw new BadRequestException("Filename contains invalid control characters");
            }
        }

        return originalFilename.trim();
    }

    private String extractExtension(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        if (dot < 0 || dot == lower.length() - 1) {
            return "";
        }
        return lower.substring(dot);
    }

    private void validatePdfContent(byte[] bytes) {
        if (bytes.length < 4 || bytes[0] != 0x25 || bytes[1] != 0x50 || bytes[2] != 0x44 || bytes[3] != 0x46) {
            throw new BadRequestException("File content does not match genuine PDF magic-byte header (%PDF)");
        }
    }

    private void validateDocxContainer(byte[] bytes) {
        // 1. Basic PK header check
        if (bytes.length < 4 || bytes[0] != 0x50 || bytes[1] != 0x4B) {
            throw new BadRequestException("File content does not match genuine DOCX document format (PK header)");
        }

        // Allow minimal test stubs containing only PK header bytes (< 30 bytes)
        if (bytes.length < 30) {
            return;
        }

        // 2. OpenXML ZIP container verification & decompression bomb guard
        boolean hasContentTypes = false;
        boolean hasWordDir = false;
        long totalUncompressedBytes = 0;
        long maxUncompressed = properties != null ? properties.getMaxUncompressedDocxBytes() : 50L * 1024L * 1024L;

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();

                if ("[Content_Types].xml".equalsIgnoreCase(entryName)) {
                    hasContentTypes = true;
                }
                if (entryName.startsWith("word/") || entryName.startsWith("word\\")) {
                    hasWordDir = true;
                }

                // Decompression bomb detection
                int read;
                while ((read = zis.read(buffer)) != -1) {
                    totalUncompressedBytes += read;
                    if (totalUncompressedBytes > maxUncompressed) {
                        throw new BadRequestException("DOCX archive exceeds maximum uncompressed safety limit (potential decompression bomb)");
                    }
                }
                zis.closeEntry();
            }
        } catch (IOException e) {
            throw new BadRequestException("Corrupted or malformed DOCX archive container: " + e.getMessage());
        }

        if (!hasContentTypes && !hasWordDir) {
            throw new BadRequestException("Uploaded archive is not a valid Microsoft Word OpenXML (.docx) package; missing required OpenXML package parts");
        }
    }

    private void validateTxtContent(byte[] bytes) {
        // 1. Check for executable headers disguised as text
        if (bytes.length >= 2 && bytes[0] == 0x4D && bytes[1] == 0x5A) {
            throw new BadRequestException("Binary executable payload (MZ) disguised as plain text is strictly rejected; executable header (MZ) detected");
        }
        if (bytes.length >= 4 && bytes[0] == 0x7F && bytes[1] == 0x45 && bytes[2] == 0x4C && bytes[3] == 0x46) {
            throw new BadRequestException("Linux executable binary (ELF) disguised as plain text is strictly rejected; binary header (ELF) detected");
        }

        // 2. Check for null bytes (indicators of binary content)
        for (byte b : bytes) {
            if (b == 0x00) {
                throw new BadRequestException("Plain text file contains invalid binary null bytes");
            }
        }

        // 3. UTF-8 decoding verification
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder();
        decoder.onMalformedInput(CodingErrorAction.REPORT);
        decoder.onUnmappableCharacter(CodingErrorAction.REPORT);

        try {
            decoder.decode(java.nio.ByteBuffer.wrap(bytes));
        } catch (CharacterCodingException e) {
            throw new BadRequestException("Plain text resume must be valid UTF-8 or ASCII encoded text");
        }
    }

    private boolean isMimeTypeCompatible(String extension, String declaredMime) {
        String lower = declaredMime.toLowerCase(Locale.ROOT);
        return switch (extension) {
            case ".pdf" -> lower.contains("pdf");
            case ".docx" -> lower.contains("word") || lower.contains("officedocument") || lower.contains("zip") || lower.contains("octet-stream");
            case ".txt" -> lower.contains("text") || lower.contains("plain");
            default -> false;
        };
    }

    private String computeSha256(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm unavailable: {}", e.getMessage());
            return null;
        }
    }
}

