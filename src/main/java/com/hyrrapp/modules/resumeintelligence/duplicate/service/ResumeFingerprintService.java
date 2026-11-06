package com.hyrrapp.modules.resumeintelligence.duplicate.service;

public interface ResumeFingerprintService {

    /**
     * Computes the SHA-256 cryptographic hexadecimal checksum of raw binary file bytes.
     */
    String generateBinaryChecksum(byte[] fileBytes);

    /**
     * Generates a normalized content hash from resume text (safe whitespace & case normalization).
     */
    String generateTextNormalizedHash(String text);

    /**
     * Calculates deterministic token-level Jaccard similarity between two resume texts (0.0 to 1.0).
     */
    double calculateTextSimilarity(String textA, String textB);
}

