package com.hyrrapp.modules.support.attachment.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
@Slf4j
public class RuleBasedAttachmentScanner implements SupportAttachmentSecurityScanner {

    public static final String EICAR_TEST_STRING =
            "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";

    private final AttachmentSecurityProperties properties;

    public RuleBasedAttachmentScanner(AttachmentSecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    public String getScannerName() {
        return "HEURISTIC_RULE_SCANNER_V1";
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    @Override
    public ScanResult scan(String attachmentId, String filename, String mediaType, byte[] content, String checksum) {
        long start = System.currentTimeMillis();
        if (content == null || content.length == 0) {
            return ScanResult.error(getScannerName(), "EMPTY_CONTENT", checksum, 0);
        }

        // 1. EICAR Standard Antivirus Test String Check
        String asciiPrefix = new String(content, 0, Math.min(content.length, 4096), StandardCharsets.US_ASCII);
        if (asciiPrefix.contains(EICAR_TEST_STRING) || new String(content, StandardCharsets.US_ASCII).contains(EICAR_TEST_STRING)) {
            long duration = System.currentTimeMillis() - start;
            log.warn("EICAR test signature detected in attachment: {}", attachmentId);
            return ScanResult.infected(getScannerName(), "EICAR-Test-Signature", checksum, duration);
        }

        // 2. Binary Executable Header Injection Check
        if (content.length >= 2 && content[0] == 0x4D && content[1] == 0x5A) {
            // MZ header
            String ext = extractExtension(filename);
            if (!"exe".equals(ext) && !"dll".equals(ext)) {
                long duration = System.currentTimeMillis() - start;
                log.warn("Disguised PE/MZ executable detected in non-exe attachment: {}", filename);
                return ScanResult.infected(getScannerName(), "Win32.DisguisedExecutable.MZ", checksum, duration);
            }
        }

        if (content.length >= 4 && content[0] == 0x7F && content[1] == 0x45 && content[2] == 0x4C && content[3] == 0x46) {
            long duration = System.currentTimeMillis() - start;
            log.warn("Disguised ELF executable detected in attachment: {}", filename);
            return ScanResult.infected(getScannerName(), "Linux.DisguisedExecutable.ELF", checksum, duration);
        }

        // 3. Dangerous Script / Shell command sequences in text or documents
        String lowerAscii = asciiPrefix.toLowerCase(Locale.ROOT);
        if (lowerAscii.contains("<script") || lowerAscii.contains("powershell -enc") || lowerAscii.contains("cmd.exe /c") || lowerAscii.contains("eval(base64_decode")) {
            long duration = System.currentTimeMillis() - start;
            log.warn("Dangerous script injection pattern detected in attachment: {}", filename);
            return ScanResult.suspicious(getScannerName(), "SUSPICIOUS_SCRIPT_EXEC_PATTERN", checksum, duration);
        }

        // 4. Archive Decompression Bomb / Zip Slip / Ratio Protection
        if (content.length >= 4 && content[0] == 0x50 && content[1] == 0x4B && (content[2] == 0x03 || content[2] == 0x05)) {
            ScanResult zipCheck = inspectArchive(content, checksum, start);
            if (zipCheck != null) {
                return zipCheck;
            }
        }

        long duration = System.currentTimeMillis() - start;
        return ScanResult.clean(getScannerName(), checksum, duration);
    }

    private ScanResult inspectArchive(byte[] content, String checksum, long start) {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            int count = 0;
            long totalUncompressed = 0;

            while ((entry = zis.getNextEntry()) != null) {
                count++;
                if (count > properties.getMaxArchiveEntries()) {
                    long duration = System.currentTimeMillis() - start;
                    log.warn("Archive entry limit exceeded: {} entries", count);
                    return ScanResult.suspicious(getScannerName(), "ARCHIVE_ENTRY_COUNT_EXCEEDED", checksum, duration);
                }

                // Zip Slip path traversal check
                String entryName = entry.getName();
                if (entryName.contains("..") || entryName.startsWith("/") || entryName.startsWith("\\")) {
                    long duration = System.currentTimeMillis() - start;
                    log.warn("Zip Slip path traversal entry detected: {}", entryName);
                    return ScanResult.infected(getScannerName(), "ZipSlip.PathTraversal.Exploit", checksum, duration);
                }

                byte[] buf = new byte[2048];
                int read;
                while ((read = zis.read(buf)) != -1) {
                    totalUncompressed += read;
                    if (totalUncompressed > properties.getMaxArchiveTotalBytes()) {
                        long duration = System.currentTimeMillis() - start;
                        log.warn("Decompression bomb detected! Exceeded {} bytes", properties.getMaxArchiveTotalBytes());
                        return ScanResult.infected(getScannerName(), "DecompressionBomb.ZipBomb", checksum, duration);
                    }
                }
                zis.closeEntry();
            }
        } catch (IOException e) {
            log.debug("Archive inspection stream ended: {}", e.getMessage());
        }
        return null;
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}

