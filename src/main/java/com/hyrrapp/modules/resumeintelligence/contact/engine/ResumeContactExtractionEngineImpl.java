package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactProfile;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;

@Slf4j
@Component
@RequiredArgsConstructor
public class ResumeContactExtractionEngineImpl implements ResumeContactExtractionEngine {

    private final CandidateNameExtractor nameExtractor;
    private final EmailExtractor emailExtractor;
    private final PhoneExtractor phoneExtractor;
    private final LocationExtractor locationExtractor;
    private final ProfessionalUrlExtractor urlExtractor;

    @Override
    public ExtractedContactProfile extractContactInfo(Long resumeVersionId,
                                                      Long documentId,
                                                      Long candidateId,
                                                      String normalizedText,
                                                      List<RecognizedSection> recognizedSections) {
        long startTime = System.currentTimeMillis();

        List<ExtractedContactField> allEvidence = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> missingFields = new ArrayList<>();
        List<String> ambiguousFields = new ArrayList<>();

        if (normalizedText == null || normalizedText.trim().length() < 10) {
            return buildEmptyProfile(resumeVersionId, documentId, candidateId, startTime,
                    "Document text is empty or too short for contact extraction");
        }

        // 1. Identify primary text regions to scan:
        // Priority A: Contact & Preamble sections from Module 06
        StringBuilder priorityBlock = new StringBuilder();
        int priorityLineOffset = 0;

        if (recognizedSections != null) {
            for (RecognizedSection sec : recognizedSections) {
                if (sec.getSectionType() == SectionType.CONTACT || sec.getSectionType() == SectionType.PREAMBLE) {
                    if (sec.getContent() != null) {
                        priorityBlock.append(sec.getContent()).append("\n");
                    }
                }
            }
        }

        // Priority B: Header lines of full document (first 15 lines)
        String[] fullDocLines = normalizedText.split("\r?\n");
        StringBuilder headerBlock = new StringBuilder();
        int headerLimit = Math.min(fullDocLines.length, 15);
        for (int i = 0; i < headerLimit; i++) {
            headerBlock.append(fullDocLines[i]).append("\n");
        }

        // Combine text for complete contact scanning
        String textToScan = priorityBlock.length() > 0 ? priorityBlock.toString() : headerBlock.toString();
        String fullHeaderAndPreamble = headerBlock.toString() + "\n" + priorityBlock.toString();

        // 2. Extract Candidate Name
        CandidateNameExtractor.NameExtractionResult nameResult = nameExtractor.extractName(
                fullHeaderAndPreamble,
                priorityBlock.length() > 0 ? "CONTACT_SECTION" : "HEADER_PREAMBLE",
                0
        );
        allEvidence.addAll(nameResult.getEvidence());
        String fullName = nameResult.getFullName();
        String firstName = nameResult.getFirstName();
        String lastName = nameResult.getLastName();

        if (fullName == null) {
            missingFields.add("NAME");
            warnings.add("Candidate name could not be reliably extracted from resume header");
        } else if (nameResult.isAmbiguous()) {
            ambiguousFields.add("NAME");
            warnings.add("Multiple potential candidate names detected in document header; requires verification");
        }

        // 3. Extract Emails
        EmailExtractor.EmailExtractionResult emailResult = emailExtractor.extractEmails(
                textToScan,
                "CONTACT_INFO",
                0
        );
        // If no email in priority block, scan full document
        if (emailResult.getPrimaryEmail() == null && !textToScan.equals(normalizedText)) {
            emailResult = emailExtractor.extractEmails(normalizedText, "DOCUMENT_BODY", 0);
        }
        allEvidence.addAll(emailResult.getEvidence());
        String primaryEmail = emailResult.getPrimaryEmail();
        List<String> additionalEmails = emailResult.getAdditionalEmails();

        if (primaryEmail == null) {
            missingFields.add("EMAIL");
            warnings.add("No email address detected in document");
        }

        // 4. Extract Phone Numbers
        PhoneExtractor.PhoneExtractionResult phoneResult = phoneExtractor.extractPhones(
                textToScan,
                "CONTACT_INFO",
                0
        );
        if (phoneResult.getPrimaryPhone() == null && !textToScan.equals(normalizedText)) {
            phoneResult = phoneExtractor.extractPhones(headerBlock.toString(), "HEADER_PREAMBLE", 0);
            if (phoneResult.getPrimaryPhone() == null) {
                phoneResult = phoneExtractor.extractPhones(normalizedText, "DOCUMENT_BODY", 0);
            }
        }
        allEvidence.addAll(phoneResult.getEvidence());
        String primaryPhone = phoneResult.getPrimaryPhone();
        String countryCode = phoneResult.getCountryCode();
        List<String> additionalPhones = phoneResult.getAdditionalPhones();

        if (primaryPhone == null) {
            missingFields.add("PHONE");
            warnings.add("No phone number detected in document");
        }

        // 5. Extract Location
        LocationExtractor.LocationExtractionResult locResult = locationExtractor.extractLocation(
                textToScan,
                "CONTACT_INFO",
                0
        );
        if (locResult.getFormattedLocation() == null && !textToScan.equals(headerBlock.toString())) {
            locResult = locationExtractor.extractLocation(headerBlock.toString(), "HEADER_PREAMBLE", 0);
            if (locResult.getFormattedLocation() == null && !textToScan.equals(normalizedText)) {
                locResult = locationExtractor.extractLocation(normalizedText, "DOCUMENT_BODY", 0);
            }
        }
        allEvidence.addAll(locResult.getEvidence());
        String city = locResult.getCity();
        String state = locResult.getStateOrRegion();
        String country = locResult.getCountry();
        String postalCode = locResult.getPostalCode();
        String formattedLocation = locResult.getFormattedLocation();

        if (formattedLocation == null) {
            missingFields.add("LOCATION");
        }

        // 6. Extract Professional URLs
        ProfessionalUrlExtractor.UrlExtractionResult urlResult = urlExtractor.extractUrls(
                textToScan,
                "CONTACT_INFO",
                0
        );
        if ((urlResult.getLinkedinUrl() == null || urlResult.getGithubUrl() == null || urlResult.getPortfolioUrl() == null) && !textToScan.equals(headerBlock.toString())) {
            ProfessionalUrlExtractor.UrlExtractionResult headerUrls = urlExtractor.extractUrls(headerBlock.toString(), "HEADER_PREAMBLE", 0);
            urlResult = mergeUrlResults(urlResult, headerUrls);
        }
        if ((urlResult.getLinkedinUrl() == null || urlResult.getGithubUrl() == null || urlResult.getPortfolioUrl() == null) && !textToScan.equals(normalizedText)) {
            ProfessionalUrlExtractor.UrlExtractionResult docUrls = urlExtractor.extractUrls(normalizedText, "DOCUMENT_BODY", 0);
            urlResult = mergeUrlResults(urlResult, docUrls);
        }
        allEvidence.addAll(urlResult.getEvidence());
        String linkedin = urlResult.getLinkedinUrl();
        String github = urlResult.getGithubUrl();
        String portfolio = urlResult.getPortfolioUrl();
        String website = urlResult.getWebsiteUrl();
        List<String> additionalLinks = urlResult.getAdditionalLinks();

        // 7. Calculate Counts & Status
        int fieldsCount = 0;
        if (fullName != null) fieldsCount++;
        if (primaryEmail != null) fieldsCount++;
        if (primaryPhone != null) fieldsCount++;
        if (formattedLocation != null) fieldsCount++;
        if (linkedin != null) fieldsCount++;
        if (github != null) fieldsCount++;
        if (portfolio != null) fieldsCount++;
        if (website != null) fieldsCount++;

        ContactExtractionStatus status;
        if (fieldsCount == 0) {
            status = ContactExtractionStatus.NOT_FOUND;
        } else if (!ambiguousFields.isEmpty()) {
            status = ContactExtractionStatus.AMBIGUOUS;
        } else if (fullName != null && primaryEmail != null && primaryPhone != null) {
            status = warnings.isEmpty() ? ContactExtractionStatus.COMPLETED : ContactExtractionStatus.COMPLETED_WITH_WARNINGS;
        } else {
            status = ContactExtractionStatus.PARTIALLY_EXTRACTED;
        }

        long duration = System.currentTimeMillis() - startTime;

        return ExtractedContactProfile.builder()
                .resumeVersionId(resumeVersionId)
                .documentId(documentId)
                .candidateId(candidateId)
                .fullName(fullName)
                .firstName(firstName)
                .lastName(lastName)
                .primaryEmail(primaryEmail)
                .additionalEmails(additionalEmails)
                .primaryPhone(primaryPhone)
                .phoneCountryCode(countryCode)
                .additionalPhones(additionalPhones)
                .city(city)
                .stateOrRegion(state)
                .country(country)
                .postalCode(postalCode)
                .formattedLocation(formattedLocation)
                .linkedinUrl(linkedin)
                .githubUrl(github)
                .portfolioUrl(portfolio)
                .websiteUrl(website)
                .additionalLinks(additionalLinks)
                .status(status)
                .fieldsExtractedCount(fieldsCount)
                .missingFields(missingFields)
                .ambiguousFields(ambiguousFields)
                .fieldEvidence(allEvidence)
                .warnings(warnings)
                .durationMs(duration)
                .extractedAt(Instant.now())
                .build();
    }

    private ExtractedContactProfile buildEmptyProfile(Long versionId, Long docId, Long candId,
                                                      long startTime, String warning) {
        long duration = System.currentTimeMillis() - startTime;
        return ExtractedContactProfile.builder()
                .resumeVersionId(versionId)
                .documentId(docId)
                .candidateId(candId)
                .status(ContactExtractionStatus.NOT_FOUND)
                .fieldsExtractedCount(0)
                .missingFields(List.of("NAME", "EMAIL", "PHONE", "LOCATION"))
                .ambiguousFields(Collections.emptyList())
                .fieldEvidence(Collections.emptyList())
                .warnings(List.of(warning))
                .durationMs(duration)
                .extractedAt(Instant.now())
                .build();
    }

    private ProfessionalUrlExtractor.UrlExtractionResult mergeUrlResults(
            ProfessionalUrlExtractor.UrlExtractionResult primary,
            ProfessionalUrlExtractor.UrlExtractionResult secondary) {
        if (primary == null) return secondary;
        if (secondary == null) return primary;

        String linkedin = primary.getLinkedinUrl() != null ? primary.getLinkedinUrl() : secondary.getLinkedinUrl();
        String github = primary.getGithubUrl() != null ? primary.getGithubUrl() : secondary.getGithubUrl();
        String portfolio = primary.getPortfolioUrl() != null ? primary.getPortfolioUrl() : secondary.getPortfolioUrl();
        String website = primary.getWebsiteUrl() != null ? primary.getWebsiteUrl() : secondary.getWebsiteUrl();

        List<String> additional = new ArrayList<>(primary.getAdditionalLinks() != null ? primary.getAdditionalLinks() : List.of());
        if (secondary.getAdditionalLinks() != null) {
            for (String link : secondary.getAdditionalLinks()) {
                if (!additional.contains(link)) {
                    additional.add(link);
                }
            }
        }

        List<ExtractedContactField> evidence = new ArrayList<>(primary.getEvidence() != null ? primary.getEvidence() : List.of());
        if (secondary.getEvidence() != null) {
            evidence.addAll(secondary.getEvidence());
        }

        return new ProfessionalUrlExtractor.UrlExtractionResult(linkedin, github, portfolio, website, additional, evidence);
    }
}

