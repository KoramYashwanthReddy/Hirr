package com.hyrrapp.modules.resumeintelligence.contact.engine;

import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldStatus;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactFieldType;
import com.hyrrapp.modules.resumeintelligence.contact.enums.ContactExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactField;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactProfile;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 07: Deterministic Candidate Contact & Personal Information Extraction Engine Tests")
class ResumeContactExtractionEngineTest {

    private ResumeContactExtractionEngine engine;
    private CandidateNameExtractor nameExtractor;
    private EmailExtractor emailExtractor;
    private PhoneExtractor phoneExtractor;
    private LocationExtractor locationExtractor;
    private ProfessionalUrlExtractor urlExtractor;

    @BeforeEach
    void setUp() {
        nameExtractor = new CandidateNameExtractor();
        emailExtractor = new EmailExtractor();
        phoneExtractor = new PhoneExtractor();
        locationExtractor = new LocationExtractor();
        urlExtractor = new ProfessionalUrlExtractor();

        engine = new ResumeContactExtractionEngineImpl(
                nameExtractor,
                emailExtractor,
                phoneExtractor,
                locationExtractor,
                urlExtractor
        );
    }

    @Test
    @DisplayName("Extracts complete contact profile from standard resume header")
    void extractsCompleteContactProfile() {
        String resumeText = """
                Jane Doe
                jane.doe@example.com | (415) 555-0199 | San Francisco, CA 94105
                https://linkedin.com/in/janedoe | https://github.com/janedoe | https://janedoe.dev
                
                PROFESSIONAL SUMMARY
                Experienced Staff Software Engineer with expertise in Java, distributed systems, and cloud platforms.
                
                EXPERIENCE
                Senior Engineer at CloudCorp (2020 - Present)
                - Built microservices and pipelines.
                """;

        ExtractedContactProfile profile = engine.extractContactInfo(10L, 100L, 1L, resumeText, null);

        assertNotNull(profile);
        assertEquals(ContactExtractionStatus.COMPLETED, profile.getStatus());
        assertEquals("Jane Doe", profile.getFullName());
        assertEquals("jane.doe@example.com", profile.getPrimaryEmail());
        assertEquals("+14155550199", profile.getPrimaryPhone());
        assertEquals("San Francisco, CA 94105", profile.getFormattedLocation());
        assertEquals("https://linkedin.com/in/janedoe", profile.getLinkedinUrl());
        assertEquals("https://github.com/janedoe", profile.getGithubUrl());
        assertEquals("https://janedoe.dev", profile.getWebsiteUrl());

        assertFalse(profile.getFieldEvidence().isEmpty());
        assertTrue(profile.getFieldsExtractedCount() >= 5);
    }

    @Test
    @DisplayName("Candidate Name: handles various cultural conventions, suffixes, and apostrophes")
    void handlesVariousNameConventions() {
        // Hyphenated
        CandidateNameExtractor.NameExtractionResult hyphenated = nameExtractor.extractName("Jean-Luc Picard\nCaptain of Starfleet", "HEADER", 0);
        assertEquals("Jean-Luc Picard", hyphenated.getFullName());

        // Apostrophe
        CandidateNameExtractor.NameExtractionResult apostrophe = nameExtractor.extractName("Michael O'Connor\nSoftware Engineer", "HEADER", 0);
        assertEquals("Michael O'Connor", apostrophe.getFullName());

        // Suffix & Middle Initial
        CandidateNameExtractor.NameExtractionResult suffix = nameExtractor.extractName("Robert M. Downey Jr.\nDeveloper", "HEADER", 0);
        assertEquals("Robert M. Downey Jr.", suffix.getFullName());

        // All Uppercase
        CandidateNameExtractor.NameExtractionResult uppercase = nameExtractor.extractName("ALEXANDER HAMILTON\nTreasury Secretary", "HEADER", 0);
        assertEquals("Alexander Hamilton", uppercase.getFullName());
    }

    @Test
    @DisplayName("Candidate Name: rejects job titles, company names, and section headings")
    void rejectsJobTitlesAndHeadingsAsNames() {
        String lines = """
                RESUME OF QUALIFICATIONS
                SENIOR SOFTWARE ENGINEER
                Google LLC
                David Miller
                david.miller@example.com
                """;

        CandidateNameExtractor.NameExtractionResult nameResult = nameExtractor.extractName(lines, "HEADER", 0);
        assertEquals("David Miller", nameResult.getFullName());
        assertNotEquals("SENIOR SOFTWARE ENGINEER", nameResult.getFullName());
        assertNotEquals("Google LLC", nameResult.getFullName());
        assertNotEquals("RESUME OF QUALIFICATIONS", nameResult.getFullName());
    }

    @Test
    @DisplayName("Email Extractor: parses, validates syntax, strips trailing punctuation, and deduplicates")
    void parsesAndValidatesEmails() {
        String content = "Contact me at: john.smith@company.org. or secondary: <john.personal@gmail.com>; john.smith@company.org";

        EmailExtractor.EmailExtractionResult emailResult = emailExtractor.extractEmails(content, "CONTACT", 1);
        List<ExtractedContactField> emails = emailResult.getEvidence();
        assertEquals(2, emails.size(), "Duplicate email must be deduplicated");

        assertEquals("john.smith@company.org", emails.get(0).getNormalizedValue());
        assertEquals(ContactFieldType.EMAIL, emails.get(0).getFieldType());
        assertEquals(ContactFieldStatus.EXTRACTED, emails.get(0).getStatus());

        assertEquals("john.personal@gmail.com", emails.get(1).getNormalizedValue());
        assertEquals("john.smith@company.org", emailResult.getPrimaryEmail());
    }

    @Test
    @DisplayName("Phone Extractor: formats international and domestic numbers to E.164")
    void parsesInternationalAndDomesticPhones() {
        // US domestic with parens
        PhoneExtractor.PhoneExtractionResult usResult = phoneExtractor.extractPhones("(650) 253-0000", "CONTACT", 1);
        assertFalse(usResult.getEvidence().isEmpty());
        assertEquals("+16502530000", usResult.getPrimaryPhone());

        // UK international
        PhoneExtractor.PhoneExtractionResult ukResult = phoneExtractor.extractPhones("+44 20 7946 0991", "CONTACT", 1);
        assertFalse(ukResult.getEvidence().isEmpty());
        assertEquals("+442079460991", ukResult.getPrimaryPhone());

        // India international
        PhoneExtractor.PhoneExtractionResult inResult = phoneExtractor.extractPhones("+91 98765 43210", "CONTACT", 1);
        assertFalse(inResult.getEvidence().isEmpty());
        assertEquals("+919876543210", inResult.getPrimaryPhone());

        // Extension handling
        PhoneExtractor.PhoneExtractionResult extResult = phoneExtractor.extractPhones("800-555-0100 ext. 4321", "CONTACT", 1);
        assertFalse(extResult.getEvidence().isEmpty());
        assertTrue(extResult.getPrimaryPhone().contains("+18005550100"));
        assertTrue(extResult.getPrimaryPhone().contains("x4321"));
    }

    @Test
    @DisplayName("Phone Extractor: rejects false positives like year ranges, dates, and postal codes")
    void rejectsFalsePositivePhoneNumbers() {
        String nonPhoneContent = """
                Experience: 2018 - 2024
                Graduated: 05/12/2019
                ZIP code: 94105-1234
                IP Address: 192.168.1.1
                Port: 8080
                """;

        PhoneExtractor.PhoneExtractionResult nonResult = phoneExtractor.extractPhones(nonPhoneContent, "BODY", 1);
        assertTrue(nonResult.getEvidence().isEmpty(), "Dates, year spans, zip codes, and IP addresses must not be parsed as phone numbers");
    }

    @Test
    @DisplayName("Location Extractor: recognizes City, State, Country, and Postal Codes")
    void recognizesLocations() {
        LocationExtractor.LocationExtractionResult loc1 = locationExtractor.extractLocation("San Francisco, CA 94105", "CONTACT", 1);
        assertEquals("San Francisco", loc1.getCity());
        assertEquals("CA", loc1.getStateOrRegion());
        assertEquals("94105", loc1.getPostalCode());
        assertEquals("San Francisco, CA 94105", loc1.getFormattedLocation());

        LocationExtractor.LocationExtractionResult loc2 = locationExtractor.extractLocation("Bengaluru, India", "CONTACT", 2);
        assertEquals("Bengaluru", loc2.getCity());
        assertEquals("India", loc2.getCountry());
        assertEquals("Bengaluru, India", loc2.getFormattedLocation());
    }

    @Test
    @DisplayName("Professional URL Extractor: extracts LinkedIn, GitHub, portfolios, and websites with protocol normalization")
    void extractsProfessionalUrls() {
        String text = """
                Check my profiles:
                linkedin.com/in/robert-developer
                github.com/robertdev
                behance.net/robertdesign
                https://robert.codes
                """;

        ProfessionalUrlExtractor.UrlExtractionResult urlResult = urlExtractor.extractUrls(text, "CONTACT", 1);
        assertEquals("https://linkedin.com/in/robert-developer", urlResult.getLinkedinUrl());
        assertEquals("https://github.com/robertdev", urlResult.getGithubUrl());
        assertEquals("https://behance.net/robertdesign", urlResult.getPortfolioUrl());
        assertEquals("https://robert.codes", urlResult.getWebsiteUrl());
        assertEquals(4, urlResult.getEvidence().size());
    }

    @Test
    @DisplayName("Section-Aware Prioritization: prioritizes Module 06 CONTACT and PREAMBLE sections")
    void prioritizesContactSectionsOverBody() {
        String resumeText = """
                Alice Walker
                alice@walker.com | +1 415-555-0100
                
                EXPERIENCE
                Google - Contact client service at support@google.com or call 1-800-555-9999.
                """;

        List<RecognizedSection> recognizedSections = List.of(
                RecognizedSection.builder()
                        .sectionType(SectionType.CONTACT)
                        .originalHeading("Contact Information")
                        .normalizedHeading("contact information")
                        .startLine(1)
                        .endLine(2)
                        .matchType(HeadingMatchType.PREAMBLE)
                        .content("Alice Walker\nalice@walker.com | +1 415-555-0100")
                        .build(),
                RecognizedSection.builder()
                        .sectionType(SectionType.EXPERIENCE)
                        .originalHeading("Experience")
                        .normalizedHeading("experience")
                        .startLine(4)
                        .endLine(5)
                        .matchType(HeadingMatchType.EXACT_DICTIONARY)
                        .content("Google - Contact client service at support@google.com or call 1-800-555-9999.")
                        .build()
        );

        ExtractedContactProfile profile = engine.extractContactInfo(10L, 100L, 1L, resumeText, recognizedSections);

        assertNotNull(profile);
        assertEquals("Alice Walker", profile.getFullName());
        assertEquals("alice@walker.com", profile.getPrimaryEmail(), "Primary email must be candidate's contact email, not company support");
        assertEquals("+14155550100", profile.getPrimaryPhone(), "Primary phone must be candidate's phone, not company 800 line");
    }

    @Test
    @DisplayName("Handles empty, minimal, and low-confidence contact inputs gracefully")
    void handlesEmptyAndLowConfidenceInputs() {
        String emptyText = "";
        ExtractedContactProfile emptyProfile = engine.extractContactInfo(10L, 100L, 1L, emptyText, null);

        assertNotNull(emptyProfile);
        assertEquals(ContactExtractionStatus.NOT_FOUND, emptyProfile.getStatus());
        assertNull(emptyProfile.getFullName());
        assertNull(emptyProfile.getPrimaryEmail());
        assertNull(emptyProfile.getPrimaryPhone());
        assertTrue(emptyProfile.getFieldEvidence().isEmpty());

        String nameOnlyText = "Just Some Name\nNo contact info provided anywhere.";
        ExtractedContactProfile nameOnlyProfile = engine.extractContactInfo(10L, 100L, 1L, nameOnlyText, null);

        assertNotNull(nameOnlyProfile);
        assertEquals(ContactExtractionStatus.PARTIALLY_EXTRACTED, nameOnlyProfile.getStatus());
        assertEquals("Just Some Name", nameOnlyProfile.getFullName());
        assertNull(nameOnlyProfile.getPrimaryEmail());
        assertNull(nameOnlyProfile.getPrimaryPhone());
    }

    @Test
    @DisplayName("Deterministic Repeatability: identical text produces identical extraction outputs")
    void verifiesDeterministicRepeatability() {
        String resume = """
                Carlos Santana
                csantana@music.org | +1 (312) 555-7890
                Chicago, IL 60601
                https://linkedin.com/in/csantana
                """;

        ExtractedContactProfile run1 = engine.extractContactInfo(10L, 100L, 1L, resume, null);
        ExtractedContactProfile run2 = engine.extractContactInfo(10L, 100L, 1L, resume, null);

        assertEquals(run1.getStatus(), run2.getStatus());
        assertEquals(run1.getFullName(), run2.getFullName());
        assertEquals(run1.getPrimaryEmail(), run2.getPrimaryEmail());
        assertEquals(run1.getPrimaryPhone(), run2.getPrimaryPhone());
        assertEquals(run1.getFormattedLocation(), run2.getFormattedLocation());
        assertEquals(run1.getLinkedinUrl(), run2.getLinkedinUrl());
        assertEquals(run1.getFieldEvidence().size(), run2.getFieldEvidence().size());
        for (int i = 0; i < run1.getFieldEvidence().size(); i++) {
            assertEquals(run1.getFieldEvidence().get(i).getNormalizedValue(), run2.getFieldEvidence().get(i).getNormalizedValue());
            assertEquals(run1.getFieldEvidence().get(i).getFieldType(), run2.getFieldEvidence().get(i).getFieldType());
            assertEquals(run1.getFieldEvidence().get(i).getStatus(), run2.getFieldEvidence().get(i).getStatus());
        }
    }
}
