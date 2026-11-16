package com.hyrrapp.modules.support.attachment.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
@Slf4j
public class AttachmentValidationPipelineImpl implements AttachmentValidationPipeline {

    private final AttachmentSecurityProperties properties;
    private final RuleBasedAttachmentScanner ruleBasedScanner;
    private final ClamAvAttachmentScanner clamAvScanner;
    private final SensitiveDataDetector sensitiveDataDetector;

    public AttachmentValidationPipelineImpl(
            AttachmentSecurityProperties properties,
            RuleBasedAttachmentScanner ruleBasedScanner,
            ClamAvAttachmentScanner clamAvScanner,
            SensitiveDataDetector sensitiveDataDetector) {
        this.properties = properties;
        this.ruleBasedScanner = ruleBasedScanner;
        this.clamAvScanner = clamAvScanner;
        this.sensitiveDataDetector = sensitiveDataDetector;
    }

    @Override
    public PipelineResult processAttachment(String attachmentId, String filename, String declaredMediaType, byte[] content, String checksum) {
        long start = System.currentTimeMillis();

        if (!properties.isEnabled()) {
            return new PipelineResult(
                    "SCAN_FAILED", "FAILED", "ERROR",
                    "SECURITY_DISABLED", "SECURITY_SCANNING_DISABLED_FAIL_CLOSED", "Scanning is required before download",
                    false, null, 0
            );
        }

        // 1. File Magic Byte / Signature Verification
        String signatureCheckError = verifyMagicBytes(filename, content);
        if (signatureCheckError != null) {
            long duration = System.currentTimeMillis() - start;
            log.warn("Attachment {} magic byte verification failed: {}", attachmentId, signatureCheckError);
            return new PipelineResult(
                    "QUARANTINED",
                    "FAILED",
                    "SUSPICIOUS",
                    "MAGIC_BYTE_VALIDATOR",
                    signatureCheckError,
                    "MIME_TYPE_SPOOFING_DETECTED: " + signatureCheckError,
                    false,
                    null,
                    duration
            );
        }

        // 2. Sensitive Data Detection (Pre-scan or parallel)
        boolean sensitiveDetected = false;
        String sensitiveCat = null;
        if (properties.isSensitiveDataDetectionEnabled()) {
            SensitiveDataDetector.DetectionResult det = sensitiveDataDetector.inspect(content, declaredMediaType);
            if (det.detected()) {
                sensitiveDetected = true;
                sensitiveCat = det.category();
            }
        }

        // 3. Malware Scanning Engine
        ScanResult scanResult;
        String provider = properties.getScannerProvider() != null ? properties.getScannerProvider().toLowerCase(Locale.ROOT) : "composite";

        if ("clamav".equals(provider)) {
            if (clamAvScanner.isAvailable()) {
                scanResult = clamAvScanner.scan(attachmentId, filename, declaredMediaType, content, checksum);
            } else if (properties.isFailClosed()) {
                long duration = System.currentTimeMillis() - start;
                log.error("ClamAV scanner unavailable and fail-closed is active for attachment: {}", attachmentId);
                return new PipelineResult(
                        "SCAN_FAILED", "PASSED", "ERROR",
                        clamAvScanner.getScannerName(), "CLAMAV_UNAVAILABLE_FAIL_CLOSED",
                        null, sensitiveDetected, sensitiveCat, duration
                );
            } else {
                scanResult = ruleBasedScanner.scan(attachmentId, filename, declaredMediaType, content, checksum);
            }
        } else if ("composite".equals(provider)) {
            // Tier 1: Deterministic Heuristics
            scanResult = ruleBasedScanner.scan(attachmentId, filename, declaredMediaType, content, checksum);
            // Tier 2: ClamAV Daemon if online
            if (scanResult.getOutcome() == ScanResult.ScanOutcome.CLEAN) {
                if (clamAvScanner.isAvailable()) {
                    ScanResult clamResult = clamAvScanner.scan(attachmentId, filename, declaredMediaType, content, checksum);
                    if (clamResult.getOutcome() != ScanResult.ScanOutcome.CLEAN) {
                        scanResult = clamResult;
                    }
                } else if (properties.isFailClosed()) {
                    scanResult = ScanResult.error(clamAvScanner.getScannerName(), "CLAMAV_UNAVAILABLE_FAIL_CLOSED", checksum,
                            System.currentTimeMillis() - start);
                }
            }
        } else {
            // Default: rule-based
            scanResult = ruleBasedScanner.scan(attachmentId, filename, declaredMediaType, content, checksum);
        }

        long duration = System.currentTimeMillis() - start;

        if (sensitiveDetected) {
            return new PipelineResult(
                    "QUARANTINED", "SUSPICIOUS", "SUSPICIOUS",
                    scanResult.getScannerName(), "Sensitive content detected: " + sensitiveCat,
                    "Sensitive data requires review before release", true, sensitiveCat, duration
            );
        }

        // 4. Evaluate Scanner Outcome & Determine Lifecycle Transition
        return switch (scanResult.getOutcome()) {
            case CLEAN -> new PipelineResult(
                    "AVAILABLE",
                    "PASSED",
                    "CLEAN",
                    scanResult.getScannerName(),
                    scanResult.getDetails(),
                    null,
                    sensitiveDetected,
                    sensitiveCat,
                    duration
            );
            case INFECTED -> new PipelineResult(
                    "QUARANTINED",
                    "FAILED",
                    "INFECTED",
                    scanResult.getScannerName(),
                    scanResult.getDetails(),
                    "CONFIRMED_MALWARE: " + scanResult.getDetails(),
                    sensitiveDetected,
                    sensitiveCat,
                    duration
            );
            case SUSPICIOUS -> new PipelineResult(
                    "QUARANTINED",
                    "SUSPICIOUS",
                    "SUSPICIOUS",
                    scanResult.getScannerName(),
                    scanResult.getDetails(),
                    "SUSPICIOUS_HEURISTICS: " + scanResult.getDetails(),
                    sensitiveDetected,
                    sensitiveCat,
                    duration
            );
            case TIMEOUT -> new PipelineResult(
                    "SCAN_FAILED",
                    "PASSED",
                    "TIMEOUT",
                    scanResult.getScannerName(),
                    scanResult.getDetails(),
                    null,
                    sensitiveDetected,
                    sensitiveCat,
                    duration
            );
            case ERROR, UNSUPPORTED -> new PipelineResult(
                    "SCAN_FAILED",
                    "FAILED",
                    "ERROR",
                    scanResult.getScannerName(),
                    scanResult.getDetails(),
                    null,
                    sensitiveDetected,
                    sensitiveCat,
                    duration
            );
        };
    }

    private String verifyMagicBytes(String filename, byte[] content) {
        if (content == null || content.length < 4) {
            return null; // Small text files or fragments
        }

        String ext = "";
        if (filename != null && filename.contains(".")) {
            ext = filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        }

        return switch (ext) {
            case "png" -> {
                // 89 50 4E 47
                if ((content[0] & 0xFF) == 0x89 && content[1] == 0x50 && content[2] == 0x4E && content[3] == 0x47) {
                    yield null;
                }
                yield "PNG magic header missing (expected 89 50 4E 47)";
            }
            case "jpg", "jpeg" -> {
                // FF D8 FF
                if ((content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
                    yield null;
                }
                yield "JPEG magic header missing (expected FF D8 FF)";
            }
            case "gif" -> {
                // 47 49 46 38
                if (content[0] == 'G' && content[1] == 'I' && content[2] == 'F' && content[3] == '8') {
                    yield null;
                }
                yield "GIF magic header missing (expected GIF8)";
            }
            case "webp" -> {
                if (content.length >= 12 && content[0] == 'R' && content[1] == 'I'
                        && content[2] == 'F' && content[3] == 'F'
                        && content[8] == 'W' && content[9] == 'E'
                        && content[10] == 'B' && content[11] == 'P') {
                    yield null;
                }
                yield "WebP RIFF/WEBP signature missing";
            }
            case "pdf" -> {
                // %PDF-
                if (content[0] == '%' && content[1] == 'P' && content[2] == 'D' && content[3] == 'F') {
                    yield null;
                }
                yield "PDF header missing (expected %PDF-)";
            }
            case "docx", "xlsx" -> {
                // PK.. (50 4B 03 04)
                if (content[0] == 0x50 && content[1] == 0x4B && content[2] == 0x03 && content[3] == 0x04) {
                    yield null;
                }
                yield "Office OpenXML archive header missing (expected PK..)";
            }
            default -> null; // Other formats (txt, csv, log, json)
        };
    }
}

