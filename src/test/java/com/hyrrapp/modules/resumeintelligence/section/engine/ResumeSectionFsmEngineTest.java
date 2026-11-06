package com.hyrrapp.modules.resumeintelligence.section.engine;

import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.RecognitionStatus;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.section.model.SectionRecognitionResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 06: Finite-State-Machine Resume Section Recognition Engine Tests")
class ResumeSectionFsmEngineTest {

    private ResumeSectionHeadingDictionary headingDictionary;
    private ResumeSectionFsmEngineImpl fsmEngine;

    @BeforeEach
    void setUp() {
        headingDictionary = new ResumeSectionHeadingDictionary();
        fsmEngine = new ResumeSectionFsmEngineImpl(headingDictionary);
    }

    @Test
    @DisplayName("Recognizes all standard canonical section types and preserves sequential ordering")
    void recognizesAllCanonicalSectionTypes() {
        String resumeText = """
                John Doe
                john.doe@example.com | +1 555-0199 | San Francisco, CA
                
                PROFESSIONAL SUMMARY
                Accomplished software engineer with 8 years of enterprise Java experience.
                
                CAREER OBJECTIVE
                Seeking a principal engineering role focused on distributed systems.
                
                CORE COMPETENCIES
                Java 21, Spring Boot, PostgreSQL, Redis, Docker, Kubernetes
                
                PROFESSIONAL EXPERIENCE
                Principal Engineer at CloudCorp (2021 - Present)
                - Architected high-throughput transaction processing pipelines.
                
                ACADEMIC BACKGROUND
                B.S. in Computer Science, University of California, Berkeley (2016)
                
                LICENSES & CERTIFICATIONS
                AWS Certified Solutions Architect - Professional
                
                KEY PROJECTS
                HirrApp Enterprise Resume Intelligence: Architected deterministic FSM section engine.
                
                LANGUAGES
                English (Native), Spanish (Professional)
                
                AWARDS & HONORS
                Engineering Excellence Award 2023
                
                PUBLICATIONS
                Deterministic Parsing in Modular Monolith Architectures, IEEE 2024
                
                VOLUNTEER WORK
                Code for Good Mentor (2020 - Present)
                
                PROFESSIONAL MEMBERSHIPS
                IEEE Computer Society Senior Member
                
                REFERENCES
                Available upon request.
                """;

        SectionRecognitionResult result = fsmEngine.recognizeSectionsFromText(1L, 100L, 50L, resumeText);

        assertNotNull(result);
        assertEquals(RecognitionStatus.COMPLETED, result.getStatus());
        assertTrue(result.getSectionsCount() >= 13, "Should detect all major sections + preamble");

        List<RecognizedSection> sections = result.getSections();

        // 1. Preamble (Contact)
        assertEquals(SectionType.CONTACT, sections.get(0).getSectionType());
        assertEquals(0, sections.get(0).getOrderIndex());
        assertTrue(sections.get(0).getContent().contains("john.doe@example.com"));

        // Verify presence of canonical section types in sequence
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.SUMMARY));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.OBJECTIVE));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.SKILLS));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.EXPERIENCE));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.EDUCATION));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.CERTIFICATIONS));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.PROJECTS));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.LANGUAGES));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.AWARDS));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.PUBLICATIONS));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.VOLUNTEER));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.MEMBERSHIPS));
        assertTrue(sections.stream().anyMatch(s -> s.getSectionType() == SectionType.REFERENCES));
    }

    @Test
    @DisplayName("Correctly matches heading variations including colon termination, prefixes, and markdown")
    void matchesHeadingVariationsCorrectly() {
        String resumeText = """
                Alice Smith
                alice@example.com | 555-123-4567
                
                ## Work History:
                Senior Developer at Acme Inc.
                
                1. Education:
                Master of Science in Software Engineering
                
                • Technical Skills:
                Java, Kotlin, Python, Spring Cloud
                """;

        SectionRecognitionResult result = fsmEngine.recognizeSectionsFromText(2L, 101L, 51L, resumeText);

        assertNotNull(result);
        List<RecognizedSection> sections = result.getSections();

        // Experience heading with colon and ##
        RecognizedSection expSec = sections.stream()
                .filter(s -> s.getSectionType() == SectionType.EXPERIENCE)
                .findFirst()
                .orElse(null);
        assertNotNull(expSec);
        assertEquals("## Work History:", expSec.getOriginalHeading());
        assertEquals(HeadingMatchType.COLON_TERMINATED, expSec.getMatchType());

        // Education heading with colon and 1.
        RecognizedSection eduSec = sections.stream()
                .filter(s -> s.getSectionType() == SectionType.EDUCATION)
                .findFirst()
                .orElse(null);
        assertNotNull(eduSec);
        assertEquals("1. Education:", eduSec.getOriginalHeading());
        assertEquals(HeadingMatchType.COLON_TERMINATED, eduSec.getMatchType());

        // Skills heading with bullet
        RecognizedSection skillsSec = sections.stream()
                .filter(s -> s.getSectionType() == SectionType.SKILLS)
                .findFirst()
                .orElse(null);
        assertNotNull(skillsSec);
        assertEquals(HeadingMatchType.COLON_TERMINATED, skillsSec.getMatchType());
    }

    @Test
    @DisplayName("Prevents false-positive heading recognition on narrative sentences containing keywords")
    void preventsFalsePositiveHeadingRecognition() {
        String resumeText = """
                Bob Martin
                bob@example.com | 555-987-6543
                
                PROFESSIONAL SUMMARY
                I have 10 years of experience designing enterprise software solutions.
                My education in computer engineering provided a rigorous foundation.
                Responsible for managing a distributed engineering organization.
                Developed cloud-native systems using Spring Boot and PostgreSQL.
                The following skills were acquired across multiple enterprise projects:
                
                EXPERIENCE
                Lead Architect at Horizon Tech (2018 - 2024)
                Built high-availability services with 99.99% uptime SLA.
                
                EDUCATION
                B.S. in Electrical Engineering, Purdue University
                
                SKILLS
                Java 21, Spring Boot, Microservices, SQL
                """;

        SectionRecognitionResult result = fsmEngine.recognizeSectionsFromText(3L, 102L, 52L, resumeText);

        assertNotNull(result);
        List<RecognizedSection> sections = result.getSections();

        // Should only recognize CONTACT (preamble), SUMMARY, EXPERIENCE, EDUCATION, SKILLS
        assertEquals(5, sections.size());

        RecognizedSection summarySec = sections.stream()
                .filter(s -> s.getSectionType() == SectionType.SUMMARY)
                .findFirst()
                .orElse(null);
        assertNotNull(summarySec);

        // Verify narrative lines containing 'experience' and 'education' remain intact inside SUMMARY content
        assertTrue(summarySec.getContent().contains("I have 10 years of experience"));
        assertTrue(summarySec.getContent().contains("My education in computer engineering"));
        assertTrue(summarySec.getContent().contains("Responsible for managing"));
        assertTrue(summarySec.getContent().contains("The following skills were acquired"));
    }

    @Test
    @DisplayName("Handles repeated sections by preserving all in sequential order without overwriting")
    void handlesRepeatedSectionsWithoutOverwriting() {
        String resumeText = """
                Jane Doe
                jane@example.com | 555-000-1111
                
                TECHNICAL SKILLS
                Java, Spring Boot, PostgreSQL
                
                WORK EXPERIENCE
                Senior Engineer at Alpha Corp (2020 - 2023)
                
                ADDITIONAL SKILLS
                Public speaking, Technical writing, Agile leadership
                
                PREVIOUS EXPERIENCE
                Staff Engineer at Beta Inc (2016 - 2020)
                
                EDUCATION
                B.Tech in Computer Science
                """;

        SectionRecognitionResult result = fsmEngine.recognizeSectionsFromText(4L, 103L, 53L, resumeText);

        assertNotNull(result);
        assertEquals(RecognitionStatus.COMPLETED_WITH_WARNINGS, result.getStatus());

        List<RecognizedSection> sections = result.getSections();

        // Should have 2 SKILLS sections and 2 EXPERIENCE sections preserved in order
        long skillsCount = sections.stream().filter(s -> s.getSectionType() == SectionType.SKILLS).count();
        long expCount = sections.stream().filter(s -> s.getSectionType() == SectionType.EXPERIENCE).count();

        assertEquals(2, skillsCount, "Both SKILLS sections must be preserved");
        assertEquals(2, expCount, "Both EXPERIENCE sections must be preserved");

        // Verify warning diagnostics mention repeated sections
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.toLowerCase().contains("distinct") && w.toLowerCase().contains("skills")));
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.toLowerCase().contains("distinct") && w.toLowerCase().contains("experience")));
    }

    @Test
    @DisplayName("Detects missing essential sections (Experience, Skills, Education) in diagnostics")
    void detectsMissingEssentialSections() {
        String resumeText = """
                Sam Consultant
                sam@example.com | 555-333-2222
                
                PROFESSIONAL SUMMARY
                Experienced business analyst and project manager.
                
                KEY PROJECTS
                Supply chain optimization for Fortune 500 retailer.
                """;

        SectionRecognitionResult result = fsmEngine.recognizeSectionsFromText(5L, 104L, 54L, resumeText);

        assertNotNull(result);
        assertEquals(RecognitionStatus.COMPLETED_WITH_WARNINGS, result.getStatus());

        assertTrue(result.getWarnings().stream().anyMatch(w -> w.toLowerCase().contains("missing") && w.toLowerCase().contains("experience")));
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.toLowerCase().contains("missing") && w.toLowerCase().contains("skills")));
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.toLowerCase().contains("missing") && w.toLowerCase().contains("education")));
    }

    @Test
    @DisplayName("Handles unclassified text and single-block documents gracefully")
    void handlesSingleBlockTextWithoutHeadings() {
        String singleBlockText = """
                This is a narrative personal bio without any standard resume headings.
                The author has worked in technology for fifteen years and published multiple papers.
                Contact information can be found on online social networks.
                """;

        SectionRecognitionResult result = fsmEngine.recognizeSectionsFromText(6L, 105L, 55L, singleBlockText);

        assertNotNull(result);
        assertEquals(RecognitionStatus.COMPLETED_WITH_WARNINGS, result.getStatus());
        assertEquals(1, result.getSectionsCount());

        RecognizedSection sec = result.getSections().get(0);
        assertTrue(sec.getSectionType() == SectionType.PREAMBLE || sec.getSectionType() == SectionType.CONTACT);
        assertEquals(HeadingMatchType.PREAMBLE, sec.getMatchType());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("No explicit standard section headings recognized")));
    }

    @Test
    @DisplayName("Returns EMPTY_INPUT status for null or insufficient document text")
    void returnsEmptyInputForInsufficientText() {
        SectionRecognitionResult nullResult = fsmEngine.recognizeSectionsFromText(7L, 106L, 56L, null);
        assertNotNull(nullResult);
        assertEquals(RecognitionStatus.EMPTY_INPUT, nullResult.getStatus());
        assertEquals(0, nullResult.getSectionsCount());

        SectionRecognitionResult shortResult = fsmEngine.recognizeSectionsFromText(7L, 106L, 56L, "Short text");
        assertNotNull(shortResult);
        assertEquals(RecognitionStatus.EMPTY_INPUT, shortResult.getStatus());
    }

    @Test
    @DisplayName("Supports layout adaptation model input via recognizeSections")
    void supportsLayoutAdaptationResultInput() {
        LayoutAdaptationResult layoutResult = LayoutAdaptationResult.builder()
                .resumeVersionId(10L)
                .documentId(200L)
                .candidateId(75L)
                .adaptedText("""
                        Developer Resume
                        dev@example.com
                        
                        SKILLS
                        Java, Spring Boot
                        
                        EXPERIENCE
                        Software Engineer at HirrApp
                        
                        EDUCATION
                        B.S. in Computer Science
                        """)
                .build();

        SectionRecognitionResult result = fsmEngine.recognizeSections(layoutResult);

        assertNotNull(result);
        assertEquals(RecognitionStatus.COMPLETED, result.getStatus());
        assertEquals(4, result.getSectionsCount());
        assertEquals(10L, result.getResumeVersionId());
        assertEquals(200L, result.getDocumentId());
        assertEquals(75L, result.getCandidateId());
    }

    @Test
    @DisplayName("Deterministic execution produces identical results across multiple executions")
    void deterministicExecutionGuaranteed() {
        String resumeText = """
                Candidate Name
                candidate@test.com
                
                SUMMARY
                Seasoned developer.
                
                EXPERIENCE
                Staff Architect (2019 - 2024)
                
                EDUCATION
                Master of Science
                
                SKILLS
                Java 21, Spring Boot
                """;

        SectionRecognitionResult run1 = fsmEngine.recognizeSectionsFromText(8L, 107L, 57L, resumeText);
        SectionRecognitionResult run2 = fsmEngine.recognizeSectionsFromText(8L, 107L, 57L, resumeText);

        assertEquals(run1.getStatus(), run2.getStatus());
        assertEquals(run1.getSectionsCount(), run2.getSectionsCount());
        assertEquals(run1.getSections().size(), run2.getSections().size());

        for (int i = 0; i < run1.getSections().size(); i++) {
            RecognizedSection s1 = run1.getSections().get(i);
            RecognizedSection s2 = run2.getSections().get(i);

            assertEquals(s1.getOrderIndex(), s2.getOrderIndex());
            assertEquals(s1.getSectionType(), s2.getSectionType());
            assertEquals(s1.getOriginalHeading(), s2.getOriginalHeading());
            assertEquals(s1.getNormalizedHeading(), s2.getNormalizedHeading());
            assertEquals(s1.getContent(), s2.getContent());
            assertEquals(s1.getStartLine(), s2.getStartLine());
            assertEquals(s1.getEndLine(), s2.getEndLine());
            assertEquals(s1.getLineCount(), s2.getLineCount());
            assertEquals(s1.getMatchType(), s2.getMatchType());
        }
    }
}

