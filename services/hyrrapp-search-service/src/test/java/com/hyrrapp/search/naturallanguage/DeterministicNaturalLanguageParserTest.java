package com.hyrrapp.search.naturallanguage;

import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Module 62 — Deterministic Natural-Language Search Query Parsing")
class DeterministicNaturalLanguageParserTest {

    private DeterministicNaturalLanguageParser parser;
    private DeterministicNaturalLanguageSearchService service;
    private SearchPrincipal mockPrincipal;

    @BeforeEach
    void setUp() {
        parser = new DeterministicNaturalLanguageParser();
        BooleanSearchService booleanSearchService = new BooleanSearchService();
        service = new DeterministicNaturalLanguageSearchService(
                parser, booleanSearchService, new NaturalLanguageInterpretationProperties()
        );
        mockPrincipal = SearchPrincipal.of(100L, "recruiter@acme.com", "RECRUITER", 1L);
    }

    @Nested
    @DisplayName("1. Intent & Domain Identification")
    class IntentAndDomainTests {

        @Test
        @DisplayName("Extracts candidate discovery intent from developer sentence")
        void testCandidateDiscoveryIntent() {
            String query = "Find Java developers with 3 years of experience in Hyderabad.";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getSearchDomain()).isEqualTo(SearchEntityType.CANDIDATE);
            assertThat(res.getSearchIntent()).isEqualTo(SearchIntentType.CANDIDATE_DISCOVERY);
            assertThat(res.getExtractedSkills()).contains("Java");
            assertThat(res.getExtractedJobTitles()).contains("Developer");
            assertThat(res.getExtractedLocations()).contains("Hyderabad");
            assertThat(res.getExtractedExperience()).isNotNull();
            assertThat(res.getExtractedExperience().getOperator()).isEqualTo(ExperienceOperator.GREATER_THAN_OR_EQUAL);
            assertThat(res.getExtractedExperience().getMinYears()).isEqualTo(3);
        }

        @Test
        @DisplayName("Extracts job discovery intent from active jobs query")
        void testJobDiscoveryIntent() {
            String query = "Find active Java developer jobs in Hyderabad";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getSearchDomain()).isEqualTo(SearchEntityType.JOB);
            assertThat(res.getSearchIntent()).isEqualTo(SearchIntentType.JOB_DISCOVERY);
            assertThat(res.getExtractedSkills()).contains("Java");
            assertThat(res.getExtractedJobTitles()).contains("Developer");
            assertThat(res.getExtractedLocations()).contains("Hyderabad");
        }

        @Test
        @DisplayName("Extracts company discovery intent from companies hiring query")
        void testCompanyDiscoveryIntent() {
            String query = "Companies hiring backend developers";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getSearchDomain()).isEqualTo(SearchEntityType.COMPANY);
            assertThat(res.getSearchIntent()).isEqualTo(SearchIntentType.COMPANY_DISCOVERY);
            assertThat(res.getExtractedJobTitles()).contains("Backend Developer");
        }

        @Test
        @DisplayName("Extracts document intent from resume/guideline query")
        void testDocumentDiscoveryIntent() {
            String query = "Find recruitment documents containing interview guidelines";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getSearchDomain()).isEqualTo(SearchEntityType.DOCUMENT);
            assertThat(res.getSearchIntent()).isEqualTo(SearchIntentType.DOCUMENT_DISCOVERY);
        }
    }

    @Nested
    @DisplayName("2. Entity & Attribute Extraction")
    class EntityExtractionTests {

        @Test
        @DisplayName("Extracts multiple skills and connectors")
        void testMultipleSkills() {
            String query = "Candidates who know Java and Spring Boot";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedSkills()).contains("Java", "Spring Boot");
            assertThat(res.getCompiledBooleanExpression()).contains("Java");
            assertThat(res.getCompiledBooleanExpression()).contains("\"Spring Boot\"");
        }

        @Test
        @DisplayName("Extracts location aliases accurately")
        void testLocationAliasExtraction() {
            String query = "Java engineers in Bangalore or Bombay";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedLocations()).contains("Bengaluru", "Mumbai");
        }

        @Test
        @DisplayName("Extracts work mode aliases")
        void testWorkModeExtraction() {
            String query = "Remote Python developers with AWS experience";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedWorkMode()).isEqualTo("REMOTE");
            assertThat(res.getExtractedSkills()).contains("Python", "AWS");
        }

        @Test
        @DisplayName("Extracts seniority and education")
        void testSeniorityAndEducation() {
            String query = "Find senior DevOps engineers with Master's degree";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedSeniority()).isEqualTo("Senior");
            assertThat(res.getExtractedJobTitles()).contains("DevOps Engineer");
            assertThat(res.getExtractedEducation()).isEqualTo("Master's");
        }
    }

    @Nested
    @DisplayName("3. Experience Comparison Semantics")
    class ExperienceSemanticsTests {

        @Test
        @DisplayName("Extracts more than comparison")
        void testMoreThanExperience() {
            String query = "Find senior Java developers with more than 5 years of experience";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedExperience()).isNotNull();
            assertThat(res.getExtractedExperience().getOperator()).isEqualTo(ExperienceOperator.GREATER_THAN);
            assertThat(res.getExtractedExperience().getMinYears()).isEqualTo(5);
        }

        @Test
        @DisplayName("Extracts between range comparison")
        void testBetweenExperience() {
            String query = "Software engineers with between 2 and 5 years experience in Pune";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedExperience()).isNotNull();
            assertThat(res.getExtractedExperience().getOperator()).isEqualTo(ExperienceOperator.BETWEEN);
            assertThat(res.getExtractedExperience().getMinYears()).isEqualTo(2);
            assertThat(res.getExtractedExperience().getMaxYears()).isEqualTo(5);
        }

        @Test
        @DisplayName("Extracts at least comparison")
        void testAtLeastExperience() {
            String query = "Recruiters looking for Python developers with at least 4 years experience";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedExperience()).isNotNull();
            assertThat(res.getExtractedExperience().getOperator()).isEqualTo(ExperienceOperator.GREATER_THAN_OR_EQUAL);
            assertThat(res.getExtractedExperience().getMinYears()).isEqualTo(4);
        }

        @Test
        @DisplayName("Extracts less than comparison")
        void testLessThanExperience() {
            String query = "Frontend developers with less than 3 years experience";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedExperience()).isNotNull();
            assertThat(res.getExtractedExperience().getOperator()).isEqualTo(ExperienceOperator.LESS_THAN);
            assertThat(res.getExtractedExperience().getMaxYears()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("4. Boolean Compilation & Module 61 Integration")
    class BooleanCompilationTests {

        @Test
        @DisplayName("Compiles OR disjunction with NOT exclusion into Module 61 Boolean expression")
        void testOrAndNotCompilation() {
            String query = "Candidates with Java or Kotlin skills but without Android experience";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getExtractedSkills()).contains("Java", "Kotlin");
            assertThat(res.getCompiledBooleanExpression()).isEqualTo("(Java OR Kotlin) AND NOT Android");

            // Verify Module 61 AST compilation
            Optional<BooleanExpressionNode> ast = service.compileToAst(res, SearchEntityType.CANDIDATE, mockPrincipal);
            assertThat(ast).isPresent();
        }

        @Test
        @DisplayName("Compiles conjunction of multiple skills with exact phrases")
        void testConjunctionCompilation() {
            String query = "Find developers with Java and Spring Boot experience in Hyderabad";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getCompiledBooleanExpression()).contains("Java");
            assertThat(res.getCompiledBooleanExpression()).contains("\"Spring Boot\"");

            Optional<BooleanExpressionNode> ast = service.compileToAst(res, SearchEntityType.CANDIDATE, mockPrincipal);
            assertThat(ast).isPresent();
        }
    }

    @Nested
    @DisplayName("5. Ambiguity & Transparency")
    class AmbiguityAndTransparencyTests {

        @Test
        @DisplayName("Detects ambiguous queries lacking specific skills or titles")
        void testClarificationRequiredForVagueQuery() {
            String query = "Find candidates";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getConfidenceState()).isEqualTo(InterpretationConfidenceState.CLARIFICATION_REQUIRED);
            assertThat(res.isRequiresClarification()).isTrue();
            assertThat(res.getClarificationPrompt()).isNotNull();
        }

        @Test
        @DisplayName("Generates transparent user-facing explanation summary")
        void testUserExplanationSummary() {
            String query = "Find Java developers with 3 years of experience in Hyderabad";
            DeterministicQueryInterpretationDto res = parser.parse(query);

            assertThat(res.getUserExplanationSummary())
                    .contains("Searching Professional Profiles & Resumes")
                    .contains("skills: Java")
                    .contains("location: Hyderabad")
                    .contains("experience: At least 3 years");
        }
    }

    @Nested
    @DisplayName("6. Backward Compatibility & Boundaries")
    class CompatibilityTests {

        @Test
        @DisplayName("Plain keywords are not treated as natural language sentences")
        void testPlainKeywordNotNaturalLanguage() {
            assertThat(service.isNaturalLanguageQuery("Java")).isFalse();
            assertThat(service.isNaturalLanguageQuery("Spring Boot")).isFalse();
        }

        @Test
        @DisplayName("Rejects null or blank input")
        void testRejectsNullOrBlank() {
            assertThrows(IllegalArgumentException.class, () -> parser.parse(""));
            assertThrows(IllegalArgumentException.class, () -> parser.parse("   "));
        }
    }
}
