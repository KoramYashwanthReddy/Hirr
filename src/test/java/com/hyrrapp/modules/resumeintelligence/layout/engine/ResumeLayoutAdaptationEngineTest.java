package com.hyrrapp.modules.resumeintelligence.layout.engine;

import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionDiagnostics;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.model.PageExtractionData;
import com.hyrrapp.modules.resumeintelligence.layout.enums.BlockType;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutCompatibilityStatus;
import com.hyrrapp.modules.resumeintelligence.layout.enums.LayoutProfile;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutAdaptationResult;
import com.hyrrapp.modules.resumeintelligence.layout.model.LayoutBlock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 05: Resume Layout Adaptation Engine Tests")
class ResumeLayoutAdaptationEngineTest {

    private ResumeLayoutAdaptationEngineImpl engine;

    @BeforeEach
    void setUp() {
        engine = new ResumeLayoutAdaptationEngineImpl();
    }

    @Test
    @DisplayName("Single-column standard resume produces COMPATIBLE status and clean sequential blocks")
    void testSingleColumnLayoutAdaptation() {
        String text = """
                ALICE JOHNSON
                Senior Java Engineer | alice@example.com | (555) 123-4567

                PROFESSIONAL SUMMARY
                Experienced backend software architect specializing in distributed systems,
                microservices reliability, and transactional persistence patterns.

                WORK EXPERIENCE
                Senior Software Engineer - Acme Corp
                • Designed cloud microservices using Java 21 and Spring Boot.
                • Scaled PostgreSQL database clusters handling 50k transactions/sec.
                • Implemented CI/CD automated deployment pipelines with Docker.

                EDUCATION
                B.S. in Computer Science - University of California
                """;

        ExtractionResult extraction = buildExtractionResult(text, List.of(text));
        LayoutAdaptationResult result = engine.adaptLayout(extraction);

        assertNotNull(result);
        assertEquals(LayoutProfile.SINGLE_COLUMN, result.getLayoutProfile());
        assertEquals(LayoutCompatibilityStatus.COMPATIBLE, result.getCompatibilityStatus());
        assertTrue(result.isCompatible());
        assertNotNull(result.getAdaptedText());
        assertFalse(result.getStructuralBlocks().isEmpty());

        // Check headings identified
        boolean hasHeading = result.getStructuralBlocks().stream()
                .anyMatch(b -> b.getBlockType() == BlockType.HEADING && b.getText().contains("PROFESSIONAL SUMMARY"));
        assertTrue(hasHeading);

        // Check list items identified
        boolean hasListItem = result.getStructuralBlocks().stream()
                .anyMatch(b -> b.getBlockType() == BlockType.LIST_ITEM && b.getText().contains("Java 21"));
        assertTrue(hasListItem);
    }

    @Test
    @DisplayName("Two-column resume with left rail linearizes columns into logical sequential blocks")
    void testMultiColumnLeftRailLinearization() {
        // Multi-column layout with 4+ space gutter:
        // Left rail (skills) width ~25-30 chars, right rail (experience) width 40+ chars
        String page1 = """
                ALICE JOHNSON
                Senior Java Engineer | alice@example.com

                SKILLS                      EXPERIENCE
                Java 21, Spring Boot        Acme Corp - Lead Architect
                PostgreSQL, Redis           • Led migration of legacy backend to Java 21.
                Docker, Kubernetes          • Designed distributed transactional outbox engine.
                CI/CD, GitHub Actions       • Mentored junior engineers across 4 squads.
                C++ and Node.js             • Reduced median latency by 35%.
                """;

        ExtractionResult extraction = buildExtractionResult(page1, List.of(page1));
        LayoutAdaptationResult result = engine.adaptLayout(extraction);

        assertNotNull(result);
        assertEquals(LayoutProfile.MULTI_COLUMN_LEFT_RAIL, result.getLayoutProfile());
        assertEquals(LayoutCompatibilityStatus.MULTI_COLUMN_ADAPTED, result.getCompatibilityStatus());
        assertTrue(result.isCompatible());

        // Verify that column blocks were generated
        List<LayoutBlock> colBlocks = result.getStructuralBlocks().stream()
                .filter(b -> b.getBlockType() == BlockType.COLUMN_BLOCK)
                .toList();

        assertEquals(2, colBlocks.size());

        LayoutBlock leftRail = colBlocks.stream()
                .filter(b -> "LEFT_RAIL".equals(b.getColumnRole()))
                .findFirst().orElse(null);
        assertNotNull(leftRail);
        assertTrue(leftRail.getText().contains("Java 21, Spring Boot"));
        assertTrue(leftRail.getText().contains("PostgreSQL, Redis"));

        LayoutBlock rightRail = colBlocks.stream()
                .filter(b -> "RIGHT_RAIL".equals(b.getColumnRole()))
                .findFirst().orElse(null);
        assertNotNull(rightRail);
        assertTrue(rightRail.getText().contains("Acme Corp - Lead Architect"));
        assertTrue(rightRail.getText().contains("transactional outbox engine"));
    }

    @Test
    @DisplayName("Repeated candidate headers and running footers across multi-page resume are stripped")
    void testRepeatedHeaderAndFooterStripping() {
        String page1 = """
                JOHN DOE
                john.doe@example.com | (555) 987-6543
                Austin, Texas

                PROFESSIONAL EXPERIENCE
                Software Architect - Tech Systems (2020 - Present)
                • Architected multi-region backend services using Spring Boot and PostgreSQL.
                • Designed automated test pipelines with 95% branch coverage.

                Page 1 of 2
                """;

        String page2 = """
                JOHN DOE
                john.doe@example.com | (555) 987-6543
                Austin, Texas

                EDUCATION
                Master of Science in Software Engineering - UT Austin (2018)
                Bachelor of Science in Computer Science - Texas A&M (2016)

                CERTIFICATIONS
                AWS Certified Solutions Architect
                Oracle Certified Java 21 Professional

                Page 2 of 2
                """;

        ExtractionResult extraction = buildExtractionResult(page1 + "\n\n" + page2, List.of(page1, page2));
        LayoutAdaptationResult result = engine.adaptLayout(extraction);

        assertNotNull(result);
        assertTrue(result.getStrippedHeadersCount() >= 1, "Should have stripped repeated header on page 2");
        assertEquals(2, result.getStrippedFootersCount(), "Should have stripped footers on both pages");
        assertEquals(LayoutCompatibilityStatus.COMPATIBLE_WITH_ADAPTATIONS, result.getCompatibilityStatus());

        // Body text must NOT contain "Page 1 of 2" or "Page 2 of 2"
        assertFalse(result.getAdaptedText().contains("Page 1 of 2"));
        assertFalse(result.getAdaptedText().contains("Page 2 of 2"));

        // Page 1 header should remain intact in body text
        assertTrue(result.getAdaptedText().contains("JOHN DOE"));
    }

    @Test
    @DisplayName("Table-based resume layout detected and formatted into coherent table row blocks")
    void testTableBasedLayoutAdaptation() {
        String pageText = """
                CANDIDATE QUALIFICATIONS MATRIX

                Category | Primary Technologies | Experience Level
                Backend | Java 21, Spring Boot, Hibernate | Senior (8+ Years)
                Databases | PostgreSQL, Redis, Elasticsearch | Advanced (6+ Years)
                DevOps | Docker, Kubernetes, CI/CD | Intermediate (4+ Years)
                Cloud | AWS, GCP, Terraform | Intermediate (3+ Years)

                SUMMARY OF PROJECT ACCOMPLISHMENTS
                Delivered enterprise SaaS applications on time with zero downtime deployments.
                """;

        ExtractionResult extraction = buildExtractionResult(pageText, List.of(pageText));
        LayoutAdaptationResult result = engine.adaptLayout(extraction);

        assertNotNull(result);
        assertEquals(LayoutProfile.TABLE_BASED_LAYOUT, result.getLayoutProfile());
        assertEquals(LayoutCompatibilityStatus.COMPATIBLE_WITH_ADAPTATIONS, result.getCompatibilityStatus());

        boolean hasTableBlock = result.getStructuralBlocks().stream()
                .anyMatch(b -> b.getBlockType() == BlockType.TABLE_ROW);
        assertTrue(hasTableBlock, "Should have produced TABLE_ROW structural blocks");
    }

    @Test
    @DisplayName("Hard-wrapped paragraph lines unwrapped while list items and headings remain unbroken")
    void testHardWrapUnwrapping() {
        String text = """
                SUMMARY
                Results-driven senior engineer with extensive experience building
                scalable distributed platforms, high-throughput message pipelines,
                and fault-tolerant microservice architectures in financial services.

                KEY ACCOMPLISHMENTS
                • Spearheaded the cloud migration initiative reducing hosting costs by 40%.
                • Engineered an ultra-low latency event processor handling 100k events/sec.
                """;

        ExtractionResult extraction = buildExtractionResult(text, List.of(text));
        LayoutAdaptationResult result = engine.adaptLayout(extraction);

        assertNotNull(result);
        // Paragraph should be joined with space:
        assertTrue(result.getAdaptedText().contains("Results-driven senior engineer with extensive experience building scalable distributed platforms"));

        // Bullet points must remain intact
        assertTrue(result.getAdaptedText().contains("• Spearheaded the cloud migration initiative reducing hosting costs by 40%."));
        assertTrue(result.getAdaptedText().contains("• Engineered an ultra-low latency event processor handling 100k events/sec."));
    }

    @Test
    @DisplayName("Strict preservation of technical terms, acronyms, and symbols")
    void testTechnicalTermPreservation() {
        String techResume = """
                TECHNICAL EXPERTISE
                • Languages: Java 21, C++, C#, Node.js, Python, TypeScript
                • Frameworks & Tech: .NET Core, Spring Boot, React, Vue.js
                • Cloud & DevOps: CI/CD, Docker, Kubernetes, Terraform
                • Data & Protocols: PostgreSQL, Redis, REST API, GraphQL, TCP/IP
                • Contact: dev.ops@example.com | https://github.com/developer
                """;

        ExtractionResult extraction = buildExtractionResult(techResume, List.of(techResume));
        LayoutAdaptationResult result = engine.adaptLayout(extraction);

        assertNotNull(result);
        String adapted = result.getAdaptedText();

        assertTrue(adapted.contains("Java 21"));
        assertTrue(adapted.contains("C++"));
        assertTrue(adapted.contains("C#"));
        assertTrue(adapted.contains(".NET Core"));
        assertTrue(adapted.contains("Node.js"));
        assertTrue(adapted.contains("CI/CD"));
        assertTrue(adapted.contains("REST API"));
        assertTrue(adapted.contains("TCP/IP"));
        assertTrue(adapted.contains("dev.ops@example.com"));
        assertTrue(adapted.contains("https://github.com/developer"));
    }

    @Test
    @DisplayName("Scanned or image-based document correctly flagged as REQUIRES_OCR")
    void testRequiresOcrHandling() {
        ExtractionResult ocrExtraction = ExtractionResult.builder()
                .documentId(101L)
                .candidateId(202L)
                .filename("scanned_resume.pdf")
                .detectedFormat("PDF")
                .status(ExtractionStatus.REQUIRES_OCR)
                .rawText("")
                .normalizedText("")
                .pages(List.of())
                .diagnostics(ExtractionDiagnostics.builder()
                        .requiresOcr(true)
                        .pageCount(2)
                        .rawCharacterCount(12)
                        .normalizedCharacterCount(12)
                        .build())
                .extractedAt(Instant.now())
                .build();

        LayoutAdaptationResult result = engine.adaptLayout(ocrExtraction);

        assertNotNull(result);
        assertEquals(LayoutCompatibilityStatus.REQUIRES_OCR, result.getCompatibilityStatus());
        assertFalse(result.isCompatible());
        assertFalse(result.getWarnings().isEmpty());
    }

    @Test
    @DisplayName("Empty or near-empty document correctly flagged as INSUFFICIENT_TEXT")
    void testInsufficientTextHandling() {
        String blankText = "   Short  ";
        ExtractionResult blankExtraction = buildExtractionResult(blankText, List.of(blankText));

        LayoutAdaptationResult result = engine.adaptLayout(blankExtraction);

        assertNotNull(result);
        assertEquals(LayoutCompatibilityStatus.INSUFFICIENT_TEXT, result.getCompatibilityStatus());
        assertFalse(result.isCompatible());
    }

    // -------------------------------------------------------------------------
    // Test Helper
    // -------------------------------------------------------------------------

    private ExtractionResult buildExtractionResult(String fullText, List<String> pageTexts) {
        List<PageExtractionData> pages = new java.util.ArrayList<>();
        for (int i = 0; i < pageTexts.size(); i++) {
            String pt = pageTexts.get(i);
            pages.add(PageExtractionData.builder()
                    .pageNumber(i + 1)
                    .rawText(pt)
                    .normalizedText(pt)
                    .characterCount(pt.length())
                    .lineCount(pt.split("\n").length)
                    .build());
        }

        return ExtractionResult.builder()
                .documentId(1L)
                .candidateId(10L)
                .filename("sample_resume.pdf")
                .detectedFormat("PDF")
                .status(ExtractionStatus.COMPLETED)
                .rawText(fullText)
                .normalizedText(fullText)
                .pages(pages)
                .diagnostics(ExtractionDiagnostics.builder()
                        .extractionEngine("TestEngine")
                        .pageCount(pageTexts.size())
                        .requiresOcr(false)
                        .rawCharacterCount(fullText.length())
                        .normalizedCharacterCount(fullText.length())
                        .build())
                .extractedAt(Instant.now())
                .build();
    }
}

