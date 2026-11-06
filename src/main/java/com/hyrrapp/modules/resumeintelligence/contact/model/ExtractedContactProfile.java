package com.hyrrapp.modules.resumeintelligence.contact.model;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactExtractionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregate contact and personal identity extraction result for a specific resume version.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedContactProfile {
    private Long resumeVersionId;
    private Long documentId;
    private Long candidateId;

    private String fullName;
    private String firstName;
    private String lastName;

    private String primaryEmail;
    @Builder.Default
    private List<String> additionalEmails = new ArrayList<>();

    private String primaryPhone;
    private String phoneCountryCode;
    @Builder.Default
    private List<String> additionalPhones = new ArrayList<>();

    private String city;
    private String stateOrRegion;
    private String country;
    private String postalCode;
    private String formattedLocation;

    private String linkedinUrl;
    private String githubUrl;
    private String portfolioUrl;
    private String websiteUrl;
    @Builder.Default
    private List<String> additionalLinks = new ArrayList<>();

    private ContactExtractionStatus status;
    private int fieldsExtractedCount;

    @Builder.Default
    private List<String> missingFields = new ArrayList<>();

    @Builder.Default
    private List<String> ambiguousFields = new ArrayList<>();

    @Builder.Default
    private List<ExtractedContactField> fieldEvidence = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private Instant extractedAt;
}

