package com.hyrrapp.modules.resumeintelligence.qualifications.engine;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.DegreeType;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.LanguageProficiency;
import com.hyrrapp.modules.resumeintelligence.qualifications.enums.QualificationsExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.*;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 09: Deterministic Qualifications & Credentials Extraction Engine Tests")
class ResumeQualificationsExtractionEngineTest {

    private EducationExtractor educationExtractor;
    private CertificationExtractor certificationExtractor;
    private ProjectExtractor projectExtractor;
    private LanguageExtractor languageExtractor;
    private ResumeQualificationsExtractionEngine engine;

    @BeforeEach
    void setUp() {
        educationExtractor = new EducationExtractor();
        certificationExtractor = new CertificationExtractor();
        projectExtractor = new ProjectExtractor();
        languageExtractor = new LanguageExtractor();

        engine = new ResumeQualificationsExtractionEngineImpl(
                educationExtractor,
                certificationExtractor,
                projectExtractor,
                languageExtractor
        );
    }

    @Test
    @DisplayName("1. Education Extraction: identifies degree, field, institution, dates, GPA, and honors")
    void testEducationExtraction() {
        String educationText = """
                EDUCATION
                Stanford University | Stanford, CA
                Master of Science in Computer Science | GPA: 3.92 / 4.0
                Sep 2020 - Jun 2022
                Dean's Honor List; Graduate Fellowship.
                
                University of California, Berkeley | Berkeley, CA
                Bachelor of Science in Electrical Engineering & Computer Science
                Aug 2016 - May 2020
                Summa Cum Laude | CGPA: 3.98/4.0
                """;

        List<ExtractedEducationRecord> records = educationExtractor.extractEducationRecords(educationText, List.of());
        assertNotNull(records);
        assertEquals(2, records.size());

        // Degree 1
        ExtractedEducationRecord ed1 = records.get(0);
        assertTrue(ed1.getQualification().contains("Master of Science"));
        assertEquals(DegreeType.MASTERS, ed1.getDegreeType());
        assertEquals("Computer Science", ed1.getFieldOfStudy());
        assertTrue(ed1.getInstitution().contains("Stanford University"));
        assertEquals("Stanford, CA", ed1.getLocation());
        assertEquals("2020-09", ed1.getStartDate());
        assertEquals("2022-06", ed1.getEndDate());
        assertFalse(ed1.isCurrent());
        assertTrue(ed1.getGrade().contains("3.92"));
        assertTrue(ed1.getDistinctions().contains("Dean's Honor List"));

        // Degree 2
        ExtractedEducationRecord ed2 = records.get(1);
        assertTrue(ed2.getQualification().contains("Bachelor of Science"));
        assertEquals(DegreeType.BACHELORS, ed2.getDegreeType());
        assertTrue(ed2.getFieldOfStudy().contains("Electrical Engineering"));
        assertTrue(ed2.getInstitution().contains("University of California, Berkeley"));
        assertEquals("2016-08", ed2.getStartDate());
        assertEquals("2020-05", ed2.getEndDate());
        assertTrue(ed2.getGrade().contains("3.98"));
        assertTrue(ed2.getDistinctions().contains("Summa Cum Laude"));
    }

    @Test
    @DisplayName("2. In-Progress Degree Detection: recognizes ongoing study without graduation date")
    void testInProgressDegreeDetection() {
        String text = """
                EDUCATION
                Massachusetts Institute of Technology (MIT)
                Doctor of Philosophy in Artificial Intelligence
                Sep 2023 - Present
                Expected graduation: May 2027
                """;

        List<ExtractedEducationRecord> records = educationExtractor.extractEducationRecords(text, List.of());
        assertEquals(1, records.size());
        ExtractedEducationRecord ed = records.get(0);
        assertEquals(DegreeType.DOCTORATE, ed.getDegreeType());
        assertTrue(ed.isCurrent());
        assertEquals("2023-09", ed.getStartDate());
        assertNull(ed.getEndDate());
    }

    @Test
    @DisplayName("3. Certification Extraction: parses name, issuer, issue date, expiration, and credential URL")
    void testCertificationExtraction() {
        String certText = """
                CERTIFICATIONS & LICENSES
                AWS Certified Solutions Architect - Professional
                Amazon Web Services | Issued: March 2023 | Expires: March 2026
                Credential ID: AWS-PRO-987654321
                Verification: https://cp.certmetrics.com/amazon/public/verify/credential/AWS-PRO-987654321
                
                Certified Kubernetes Administrator (CKA)
                Cloud Native Computing Foundation (CNCF) | Issued Jan 2022
                https://www.credly.com/badges/cka-sample-badge
                """;

        List<ExtractedCertificationRecord> certs = certificationExtractor.extractCertifications(certText, List.of());
        assertNotNull(certs);
        assertEquals(2, certs.size());

        ExtractedCertificationRecord c1 = certs.get(0);
        assertTrue(c1.getName().contains("AWS Certified Solutions Architect"));
        assertTrue(c1.getIssuingOrganization().contains("Amazon Web Services"));
        assertEquals("2023-03", c1.getIssueDate());
        assertEquals("2026-03", c1.getExpirationDate());
        assertEquals("AWS-PRO-987654321", c1.getCredentialId());
        assertEquals("https://cp.certmetrics.com/amazon/public/verify/credential/AWS-PRO-987654321", c1.getCredentialUrl());

        ExtractedCertificationRecord c2 = certs.get(1);
        assertTrue(c2.getName().contains("Certified Kubernetes Administrator"));
        assertTrue(c2.getIssuingOrganization().contains("Cloud Native Computing Foundation"));
        assertEquals("2022-01", c2.getIssueDate());
        assertEquals("https://www.credly.com/badges/cka-sample-badge", c2.getCredentialUrl());
    }

    @Test
    @DisplayName("4. Project Extraction: parses title, description, contributions, technologies, and URLs")
    void testProjectExtraction() {
        String projectText = """
                PROJECTS
                Distributed Raft Consensus Engine
                Jan 2024 - Apr 2024
                - Implemented leader election and log replication algorithms in Java 21.
                - Benchmarked 100,000 commits per second across 5-node cluster.
                Technologies: Java 21, gRPC, Protocol Buffers, Docker, JUnit 5
                Code: https://github.com/developer/raft-consensus
                Demo: https://raft-demo.example.com
                
                HirrApp Enterprise Resume Intelligence
                Ongoing
                Built deterministic text processing and extraction pipeline.
                Stack: Java, Spring Boot, PostgreSQL, Redis
                """;

        List<ExtractedProjectRecord> projects = projectExtractor.extractProjects(projectText, List.of());
        assertNotNull(projects);
        assertEquals(2, projects.size());

        ExtractedProjectRecord p1 = projects.get(0);
        assertEquals("Distributed Raft Consensus Engine", p1.getName());
        assertEquals("2024-01", p1.getStartDate());
        assertEquals("2024-04", p1.getEndDate());
        assertFalse(p1.getResponsibilities().isEmpty());
        assertTrue(p1.getResponsibilities().stream().anyMatch(r -> r.contains("leader election")));
        assertFalse(p1.getTechnologies().isEmpty());
        assertTrue(p1.getTechnologies().contains("Java 21"));
        assertTrue(p1.getTechnologies().contains("Docker"));
        assertEquals("https://github.com/developer/raft-consensus", p1.getRepositoryUrl());
        assertEquals("https://raft-demo.example.com", p1.getDemoUrl());

        ExtractedProjectRecord p2 = projects.get(1);
        assertEquals("HirrApp Enterprise Resume Intelligence", p2.getName());
        assertTrue(p2.getTechnologies().contains("Spring Boot"));
    }

    @Test
    @DisplayName("5. Language Extraction: discriminates natural spoken languages from programming languages")
    void testLanguageExtractionAntiCollision() {
        String languageText = """
                LANGUAGES
                English (Native / Bilingual)
                Spanish (Professional Working Proficiency - Fluent Reading & Speaking)
                German (Elementary, A2 Level)
                Japanese - Conversational
                Java, Python, C++, SQL, Go, Rust
                """;

        List<ExtractedLanguageRecord> languages = languageExtractor.extractLanguages(languageText, List.of());
        assertNotNull(languages);
        assertEquals(4, languages.size());

        // Check English
        ExtractedLanguageRecord lang1 = languages.stream().filter(l -> l.getLanguage().equalsIgnoreCase("English")).findFirst().orElseThrow();
        assertEquals(LanguageProficiency.NATIVE, lang1.getProficiency());
        assertTrue(lang1.isNative());

        // Check Spanish
        ExtractedLanguageRecord lang2 = languages.stream().filter(l -> l.getLanguage().equalsIgnoreCase("Spanish")).findFirst().orElseThrow();
        assertEquals(LanguageProficiency.PROFESSIONAL_WORKING, lang2.getProficiency());
        assertNotNull(lang2.getReadingProficiency());
        assertNotNull(lang2.getSpeakingProficiency());

        // Check German
        ExtractedLanguageRecord lang3 = languages.stream().filter(l -> l.getLanguage().equalsIgnoreCase("German")).findFirst().orElseThrow();
        assertEquals(LanguageProficiency.ELEMENTARY, lang3.getProficiency());

        // Check Japanese
        ExtractedLanguageRecord lang4 = languages.stream().filter(l -> l.getLanguage().equalsIgnoreCase("Japanese")).findFirst().orElseThrow();
        assertEquals(LanguageProficiency.INTERMEDIATE, lang4.getProficiency());

        // Verify CRITICAL ZERO-COLLISION: Programming languages MUST NEVER be added
        assertFalse(languages.stream().anyMatch(l -> l.getLanguage().equalsIgnoreCase("Java")));
        assertFalse(languages.stream().anyMatch(l -> l.getLanguage().equalsIgnoreCase("Python")));
        assertFalse(languages.stream().anyMatch(l -> l.getLanguage().equalsIgnoreCase("C++")));
        assertFalse(languages.stream().anyMatch(l -> l.getLanguage().equalsIgnoreCase("SQL")));
        assertFalse(languages.stream().anyMatch(l -> l.getLanguage().equalsIgnoreCase("Go")));
        assertFalse(languages.stream().anyMatch(l -> l.getLanguage().equalsIgnoreCase("Rust")));
    }

    @Test
    @DisplayName("6. End-to-End Engine: coordinates multi-category extraction deterministically with sections")
    void testFullEngineExecution() {
        String fullResumeText = """
                Jane Doe
                Software Engineer
                
                EDUCATION
                Carnegie Mellon University
                Bachelor of Science in Computer Science
                Aug 2018 - May 2022
                GPA: 3.89
                
                CERTIFICATIONS
                AWS Certified Solutions Architect Associate
                Amazon Web Services | 2023
                ID: AWS-998877
                
                PROJECTS
                Cloud Native Microservices Platform
                2023 - 2024
                Engineered fault-tolerant event broker.
                Tech: Java, Spring Cloud, Kafka, Docker
                
                LANGUAGES
                English (Native), Mandarin (Fluent), Spanish (Conversational)
                """;

        RecognizedSection eduSec = RecognizedSection.builder()
                .sectionType(SectionType.EDUCATION)
                .normalizedHeading("EDUCATION")
                .originalHeading("EDUCATION")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .content("""
                        Carnegie Mellon University
                        Bachelor of Science in Computer Science
                        Aug 2018 - May 2022
                        GPA: 3.89
                        """)
                .build();

        RecognizedSection certSec = RecognizedSection.builder()
                .sectionType(SectionType.CERTIFICATIONS)
                .normalizedHeading("CERTIFICATIONS")
                .originalHeading("CERTIFICATIONS")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .content("""
                        AWS Certified Solutions Architect Associate
                        Amazon Web Services | 2023
                        ID: AWS-998877
                        """)
                .build();

        RecognizedSection projSec = RecognizedSection.builder()
                .sectionType(SectionType.PROJECTS)
                .normalizedHeading("PROJECTS")
                .originalHeading("PROJECTS")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .content("""
                        Cloud Native Microservices Platform
                        2023 - 2024
                        Engineered fault-tolerant event broker.
                        Tech: Java, Spring Cloud, Kafka, Docker
                        """)
                .build();

        RecognizedSection langSec = RecognizedSection.builder()
                .sectionType(SectionType.LANGUAGES)
                .normalizedHeading("LANGUAGES")
                .originalHeading("LANGUAGES")
                .matchType(HeadingMatchType.EXACT_DICTIONARY)
                .content("English (Native), Mandarin (Fluent), Spanish (Conversational)")
                .build();

        ExtractedQualificationsProfile profile = engine.extractQualifications(
                10L, 100L, 1L, fullResumeText, List.of(eduSec, certSec, projSec, langSec)
        );

        assertNotNull(profile);
        assertTrue(profile.getStatus() == QualificationsExtractionStatus.COMPLETED || profile.getStatus() == QualificationsExtractionStatus.COMPLETED_WITH_WARNINGS);
        assertEquals(1, profile.getEducationCount());
        assertEquals(1, profile.getCertificationsCount());
        assertEquals(1, profile.getProjectsCount());
        assertEquals(3, profile.getLanguagesCount());

        // Repeatability test: run second time, verify identical outputs
        ExtractedQualificationsProfile profile2 = engine.extractQualifications(
                10L, 100L, 1L, fullResumeText, List.of(eduSec, certSec, projSec, langSec)
        );

        assertEquals(profile.getEducationCount(), profile2.getEducationCount());
        assertEquals(profile.getCertificationsCount(), profile2.getCertificationsCount());
        assertEquals(profile.getProjectsCount(), profile2.getProjectsCount());
        assertEquals(profile.getLanguagesCount(), profile2.getLanguagesCount());
        assertEquals(profile.getEducationRecords().get(0).getQualification(), profile2.getEducationRecords().get(0).getQualification());
        assertEquals(profile.getCertifications().get(0).getName(), profile2.getCertifications().get(0).getName());
        assertEquals(profile.getProjects().get(0).getName(), profile2.getProjects().get(0).getName());
        assertEquals(profile.getLanguages().get(0).getLanguage(), profile2.getLanguages().get(0).getLanguage());
    }
}

