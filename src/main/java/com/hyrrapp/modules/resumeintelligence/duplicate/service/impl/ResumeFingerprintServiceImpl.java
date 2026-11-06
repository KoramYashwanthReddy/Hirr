package com.hyrrapp.modules.resumeintelligence.duplicate.service.impl;

import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeFingerprintService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;

@Slf4j
@Service
public class ResumeFingerprintServiceImpl implements ResumeFingerprintService {

    private static final Pattern TOKEN_SPLIT_PATTERN = Pattern.compile("[\\s,;.:/|()\\-\\[\\]{}]+");

    @Override
    public String generateBinaryChecksum(byte[] fileBytes) {
        if (fileBytes == null || fileBytes.length == 0) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(fileBytes);
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 digest algorithm not available", e);
            throw new IllegalStateException("Cryptographic digest unavailable", e);
        }
    }

    @Override
    public String generateTextNormalizedHash(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String normalized = text.toLowerCase()
                .replaceAll("\\s+", " ")
                .trim();
        return generateBinaryChecksum(normalized.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public double calculateTextSimilarity(String textA, String textB) {
        if (textA == null || textB == null) {
            return 0.0;
        }
        if (textA.isBlank() && textB.isBlank()) {
            return 1.0;
        }
        if (textA.isBlank() || textB.isBlank()) {
            return 0.0;
        }

        Set<String> tokensA = extractTokens(textA);
        Set<String> tokensB = extractTokens(textB);

        if (tokensA.isEmpty() || tokensB.isEmpty()) {
            return 0.0;
        }

        Set<String> intersection = new HashSet<>(tokensA);
        intersection.retainAll(tokensB);

        Set<String> union = new HashSet<>(tokensA);
        union.addAll(tokensB);

        return (double) intersection.size() / union.size();
    }

    private Set<String> extractTokens(String text) {
        String[] parts = TOKEN_SPLIT_PATTERN.split(text.toLowerCase());
        Set<String> set = new HashSet<>(parts.length);
        for (String p : parts) {
            String trimmed = p.trim();
            if (trimmed.length() >= 2) {
                set.add(trimmed);
            }
        }
        return set;
    }
}

