package com.hyrrapp.modules.resumeintelligence.contact.dto;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactProfile;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedContactProfileDto {
    private Long id;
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
    private String statusDisplay;
    private int fieldsExtractedCount;

    @Builder.Default
    private List<String> missingFields = new ArrayList<>();

    @Builder.Default
    private List<String> ambiguousFields = new ArrayList<>();

    @Builder.Default
    private List<ExtractedContactFieldDto> fieldEvidence = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    private long durationMs;
    private LocalDateTime extractedAt;

    @com.fasterxml.jackson.annotation.JsonProperty("email")
    public String getEmail() {
        return primaryEmail;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("phoneNumber")
    public String getPhoneNumber() {
        return primaryPhone;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("phone")
    public String getPhone() {
        return primaryPhone;
    }

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public static ExtractedContactProfileDto fromModel(ExtractedContactProfile model) {
        if (model == null) return null;

        List<ExtractedContactFieldDto> evidenceDtos = new ArrayList<>();
        if (model.getFieldEvidence() != null) {
            for (ExtractedContactField f : model.getFieldEvidence()) {
                evidenceDtos.add(ExtractedContactFieldDto.fromModel(f));
            }
        }

        return ExtractedContactProfileDto.builder()
                .resumeVersionId(model.getResumeVersionId())
                .documentId(model.getDocumentId())
                .candidateId(model.getCandidateId())
                .fullName(model.getFullName())
                .firstName(model.getFirstName())
                .lastName(model.getLastName())
                .primaryEmail(model.getPrimaryEmail())
                .additionalEmails(model.getAdditionalEmails() != null ? model.getAdditionalEmails() : new ArrayList<>())
                .primaryPhone(model.getPrimaryPhone())
                .phoneCountryCode(model.getPhoneCountryCode())
                .additionalPhones(model.getAdditionalPhones() != null ? model.getAdditionalPhones() : new ArrayList<>())
                .city(model.getCity())
                .stateOrRegion(model.getStateOrRegion())
                .country(model.getCountry())
                .postalCode(model.getPostalCode())
                .formattedLocation(model.getFormattedLocation())
                .linkedinUrl(model.getLinkedinUrl())
                .githubUrl(model.getGithubUrl())
                .portfolioUrl(model.getPortfolioUrl())
                .websiteUrl(model.getWebsiteUrl())
                .additionalLinks(model.getAdditionalLinks() != null ? model.getAdditionalLinks() : new ArrayList<>())
                .status(model.getStatus())
                .statusDisplay(model.getStatus() != null ? model.getStatus().getDescription() : null)
                .fieldsExtractedCount(model.getFieldsExtractedCount())
                .missingFields(model.getMissingFields() != null ? model.getMissingFields() : new ArrayList<>())
                .ambiguousFields(model.getAmbiguousFields() != null ? model.getAmbiguousFields() : new ArrayList<>())
                .fieldEvidence(evidenceDtos)
                .warnings(model.getWarnings() != null ? model.getWarnings() : new ArrayList<>())
                .durationMs(model.getDurationMs())
                .extractedAt(model.getExtractedAt() != null ? LocalDateTime.ofInstant(model.getExtractedAt(), ZoneOffset.UTC) : LocalDateTime.now())
                .build();
    }

    public static ExtractedContactProfileDto fromEntity(ResumeContactExtractionEntity entity) {
        if (entity == null) return null;

        List<String> addEmails = parseJsonList(entity.getAdditionalEmails());
        List<String> addPhones = parseJsonList(entity.getAdditionalPhones());
        List<String> addLinks = parseJsonList(entity.getAdditionalLinks());
        List<String> missing = parseCommaSeparatedList(entity.getMissingFields());
        List<String> ambiguous = parseCommaSeparatedList(entity.getAmbiguousFields());
        List<String> warnList = entity.getWarnings() != null
                ? Arrays.stream(entity.getWarnings().split("\\s*\\|\\s*")).filter(s -> !s.isBlank()).toList()
                : new ArrayList<>();

        List<ExtractedContactFieldDto> evidenceDtos = new ArrayList<>();
        if (entity.getEvidenceJson() != null && !entity.getEvidenceJson().isBlank()) {
            try {
                List<ExtractedContactField> fields = OBJECT_MAPPER.readValue(entity.getEvidenceJson(), new TypeReference<>() {});
                for (ExtractedContactField f : fields) {
                    evidenceDtos.add(ExtractedContactFieldDto.fromModel(f));
                }
            } catch (Exception ex) {
                log.warn("Failed to deserialize evidenceJson for contact extraction entity {}: {}", entity.getId(), ex.getMessage());
            }
        }

        return ExtractedContactProfileDto.builder()
                .id(entity.getId())
                .resumeVersionId(entity.getResumeVersion() != null ? entity.getResumeVersion().getId() : null)
                .documentId(entity.getDocument() != null ? entity.getDocument().getId() : null)
                .candidateId(entity.getCandidate() != null ? entity.getCandidate().getId() : null)
                .fullName(entity.getFullName())
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .primaryEmail(entity.getPrimaryEmail())
                .additionalEmails(addEmails)
                .primaryPhone(entity.getPrimaryPhone())
                .phoneCountryCode(entity.getPhoneCountryCode())
                .additionalPhones(addPhones)
                .city(entity.getCity())
                .stateOrRegion(entity.getStateOrRegion())
                .country(entity.getCountry())
                .postalCode(entity.getPostalCode())
                .formattedLocation(entity.getFormattedLocation())
                .linkedinUrl(entity.getLinkedinUrl())
                .githubUrl(entity.getGithubUrl())
                .portfolioUrl(entity.getPortfolioUrl())
                .websiteUrl(entity.getWebsiteUrl())
                .additionalLinks(addLinks)
                .status(entity.getStatus())
                .statusDisplay(entity.getStatus() != null ? entity.getStatus().getDescription() : null)
                .fieldsExtractedCount(entity.getFieldsExtractedCount())
                .missingFields(missing)
                .ambiguousFields(ambiguous)
                .fieldEvidence(evidenceDtos)
                .warnings(warnList)
                .durationMs(entity.getDurationMs())
                .extractedAt(entity.getExtractedAt())
                .build();
    }

    private static List<String> parseJsonList(String json) {
        if (json == null || json.isBlank() || json.equals("[]")) return new ArrayList<>();
        try {
            return OBJECT_MAPPER.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return Arrays.stream(json.split("[,;]\\s*")).filter(s -> !s.isBlank()).toList();
        }
    }

    private static List<String> parseCommaSeparatedList(String commaList) {
        if (commaList == null || commaList.isBlank()) return new ArrayList<>();
        return Arrays.stream(commaList.split("[,;]\\s*")).filter(s -> !s.isBlank()).toList();
    }
}

