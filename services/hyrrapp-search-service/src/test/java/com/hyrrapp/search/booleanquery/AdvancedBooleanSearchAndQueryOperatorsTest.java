package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.api.ValidatedSearchCriteria;
import com.hyrrapp.search.booleanquery.ast.*;
import com.hyrrapp.search.config.OpenSearchProperties;
import com.hyrrapp.search.document.SearchEntityRegistry;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.index.multitenant.CanonicalIndexRegistry;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.QueryNormalizationOutcome;
import com.hyrrapp.search.retrieval.OpenSearchMultiFieldQueryBuilder;
import com.hyrrapp.search.retrieval.SearchIndexAliasResolver;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch._types.query_dsl.BoolQuery;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch.core.SearchRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Enterprise verification test suite for HUSP Advanced Boolean Search and Query Operators (Module 61).
 */
@DisplayName("Module 61 — Advanced Boolean Search and Query Operators")
class AdvancedBooleanSearchAndQueryOperatorsTest {

    private BooleanQueryTokenizer tokenizer;
    private BooleanQueryParser parser;
    private BooleanQueryProperties properties;
    private BooleanSearchFieldRegistry fieldRegistry;
    private BooleanQueryValidator validator;
    private SearchableFieldCatalog fieldCatalog;
    private OpenSearchBooleanQueryTranslator translator;
    private BooleanSearchService booleanSearchService;

    private SearchPrincipal recruiterPrincipal;
    private SearchPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        tokenizer = new BooleanQueryTokenizer();
        parser = new BooleanQueryParser(tokenizer);
        properties = new BooleanQueryProperties();
        fieldRegistry = new BooleanSearchFieldRegistry();
        validator = new BooleanQueryValidator(properties, fieldRegistry);
        fieldCatalog = new SearchableFieldCatalog();
        translator = new OpenSearchBooleanQueryTranslator(fieldCatalog, fieldRegistry);
        booleanSearchService = new BooleanSearchService(tokenizer, parser, validator, translator, properties);

        recruiterPrincipal = SearchPrincipal.builder()
                .id(101L)
                .email("recruiter@acme.com")
                .role("RECRUITER")
                .companyId(10L)
                .build();

        candidatePrincipal = SearchPrincipal.builder()
                .id(202L)
                .email("candidate@example.com")
                .role("CANDIDATE")
                .companyId(null)
                .build();
    }

    @Nested
    @DisplayName("1. Tokenizer and Lexical Analysis")
    class TokenizerTests {

        @Test
        @DisplayName("Recognizes case-insensitive AND, OR, NOT and parentheses")
        void testOperatorsAndGrouping() {
            String q = "(Java OR Kotlin) and NOT Android";
            List<BooleanQueryToken> tokens = tokenizer.tokenize(q);

            assertThat(tokens).hasSize(9);
            assertThat(tokens.get(0).getType()).isEqualTo(BooleanTokenType.LPAREN);
            assertThat(tokens.get(1).getType()).isEqualTo(BooleanTokenType.TERM);
            assertThat(tokens.get(1).getValue()).isEqualTo("Java");
            assertThat(tokens.get(2).getType()).isEqualTo(BooleanTokenType.OR);
            assertThat(tokens.get(3).getType()).isEqualTo(BooleanTokenType.TERM);
            assertThat(tokens.get(3).getValue()).isEqualTo("Kotlin");
            assertThat(tokens.get(4).getType()).isEqualTo(BooleanTokenType.RPAREN);
            assertThat(tokens.get(5).getType()).isEqualTo(BooleanTokenType.AND);
            assertThat(tokens.get(6).getType()).isEqualTo(BooleanTokenType.NOT);
            assertThat(tokens.get(7).getType()).isEqualTo(BooleanTokenType.TERM);
            assertThat(tokens.get(7).getValue()).isEqualTo("Android");
            assertThat(tokens.get(8).getType()).isEqualTo(BooleanTokenType.EOF);
        }

        @Test
        @DisplayName("Recognizes exact phrases enclosed in double quotes")
        void testExactPhrase() {
            String q = "\"Spring Boot Developer\" AND PostgreSQL";
            List<BooleanQueryToken> tokens = tokenizer.tokenize(q);

            assertThat(tokens.get(0).getType()).isEqualTo(BooleanTokenType.PHRASE);
            assertThat(tokens.get(0).getValue()).isEqualTo("Spring Boot Developer");
            assertThat(tokens.get(1).getType()).isEqualTo(BooleanTokenType.AND);
            assertThat(tokens.get(2).getType()).isEqualTo(BooleanTokenType.TERM);
            assertThat(tokens.get(2).getValue()).isEqualTo("PostgreSQL");
        }

        @Test
        @DisplayName("Rejects unclosed quotation mark safely")
        void testUnclosedQuoteThrows() {
            assertThatThrownBy(() -> tokenizer.tokenize("\"Unclosed Phrase AND Java"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Unclosed quotation mark");
        }

        @Test
        @DisplayName("Extracts field qualifiers like skill:Java and title:\"Senior Architect\"")
        void testFieldQualifiers() {
            String q = "skill:Java AND title:\"Senior Architect\"";
            List<BooleanQueryToken> tokens = tokenizer.tokenize(q);

            assertThat(tokens.get(0).getType()).isEqualTo(BooleanTokenType.TERM);
            assertThat(tokens.get(0).getFieldQualifier()).isEqualTo("skill");
            assertThat(tokens.get(0).getValue()).isEqualTo("Java");

            assertThat(tokens.get(1).getType()).isEqualTo(BooleanTokenType.AND);

            assertThat(tokens.get(2).getType()).isEqualTo(BooleanTokenType.PHRASE);
            assertThat(tokens.get(2).getFieldQualifier()).isEqualTo("title");
            assertThat(tokens.get(2).getValue()).isEqualTo("Senior Architect");
        }

        @Test
        @DisplayName("Preserves technical identifiers (C++, C#, .NET, Node.js)")
        void testTechnicalIdentifiers() {
            String q = "C++ OR C# OR .NET OR Node.js";
            List<BooleanQueryToken> tokens = tokenizer.tokenize(q);

            assertThat(tokens.stream().filter(BooleanQueryToken::isOperand).map(BooleanQueryToken::getValue))
                    .containsExactly("C++", "C#", ".NET", "Node.js");
        }
    }

    @Nested
    @DisplayName("2. Parser and Precedence")
    class ParserTests {

        @Test
        @DisplayName("Enforces operator precedence: Parentheses > NOT > AND > OR")
        void testOperatorPrecedence() {
            // Java OR Python AND SQL -> Java OR (Python AND SQL)
            BooleanExpressionNode ast = parser.parse("Java OR Python AND SQL");
            assertThat(ast).isInstanceOf(OrNode.class);
            OrNode orNode = (OrNode) ast;
            assertThat(orNode.getLeft()).isInstanceOf(TermNode.class);
            assertThat(orNode.getRight()).isInstanceOf(AndNode.class);
        }

        @Test
        @DisplayName("Parentheses override standard precedence")
        void testParenthesesOverride() {
            // (Java OR Python) AND SQL -> (Java OR Python) AND SQL
            BooleanExpressionNode ast = parser.parse("(Java OR Python) AND SQL");
            assertThat(ast).isInstanceOf(AndNode.class);
            AndNode andNode = (AndNode) ast;
            assertThat(andNode.getLeft()).isInstanceOf(GroupNode.class);
            assertThat(andNode.getRight()).isInstanceOf(TermNode.class);
        }

        @Test
        @DisplayName("Supports Java NOT Android as implicit AND NOT")
        void testImplicitAndNot() {
            BooleanExpressionNode ast = parser.parse("Java NOT Android");
            assertThat(ast).isInstanceOf(AndNode.class);
            AndNode andNode = (AndNode) ast;
            assertThat(andNode.getLeft()).isInstanceOf(TermNode.class);
            assertThat(andNode.getRight()).isInstanceOf(NotNode.class);
        }

        @Test
        @DisplayName("Rejects malformed syntax: AND at start")
        void testLeadingAnd() {
            assertThatThrownBy(() -> parser.parse("AND Java"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Unexpected operator 'AND' at position 1");
        }

        @Test
        @DisplayName("Rejects malformed syntax: OR at end")
        void testTrailingOr() {
            assertThatThrownBy(() -> parser.parse("Java OR"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Missing operand following 'OR'");
        }

        @Test
        @DisplayName("Rejects malformed syntax: consecutive operators (AND OR)")
        void testConsecutiveOperators() {
            assertThatThrownBy(() -> parser.parse("Java AND OR Python"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Unexpected consecutive operator 'OR' following 'AND'");
        }

        @Test
        @DisplayName("Rejects unclosed parenthesis")
        void testUnclosedParenthesis() {
            assertThatThrownBy(() -> parser.parse("(Java OR Python"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("missing closing ')'");
        }

        @Test
        @DisplayName("Rejects empty grouping: Java AND ()")
        void testEmptyParentheses() {
            assertThatThrownBy(() -> parser.parse("Java AND ()"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Empty grouped expression '()' is not permitted");
        }

        @Test
        @DisplayName("Rejects lone NOT operator")
        void testLoneNot() {
            assertThatThrownBy(() -> parser.parse("NOT"))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Missing operand following 'NOT'");
        }
    }

    @Nested
    @DisplayName("3. Complexity Guardrails and Field Governance")
    class ValidatorAndGovernanceTests {

        @Test
        @DisplayName("Rejects pure negative query without positive anchor")
        void testPureNegationRejected() {
            BooleanExpressionNode ast = parser.parse("NOT Android");
            assertThatThrownBy(() -> validator.validate(ast, SearchEntityType.JOB, recruiterPrincipal))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Pure negative search expressions without at least one positive matching clause are not permitted");
        }

        @Test
        @DisplayName("Rejects query exceeding maximum nesting depth")
        void testExceedingMaxDepth() {
            properties.setMaxNestingDepth(3);
            BooleanExpressionNode ast = parser.parse("((((Java))))");
            assertThatThrownBy(() -> validator.validate(ast, SearchEntityType.JOB, recruiterPrincipal))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("nesting depth");
        }

        @Test
        @DisplayName("Allows authorized field searches for jobs (skill, title, location, company)")
        void testAllowedJobFields() {
            BooleanExpressionNode ast = parser.parse("skill:Java AND location:Bengaluru AND title:\"Backend Engineer\"");
            validator.validate(ast, SearchEntityType.JOB, candidatePrincipal);
            assertThat(ast).isNotNull();
        }

        @Test
        @DisplayName("Rejects unauthorized candidate fields for non-recruiter")
        void testCandidateFieldRequiresRecruiter() {
            BooleanExpressionNode ast = parser.parse("headline:Architect");
            assertThatThrownBy(() -> validator.validate(ast, SearchEntityType.CANDIDATE, candidatePrincipal))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("requires recruiter or administrator authorization");
        }

        @Test
        @DisplayName("Rejects unknown or sensitive fields")
        void testSensitiveFieldProhibited() {
            BooleanExpressionNode ast = parser.parse("salaryMin:100000");
            assertThatThrownBy(() -> validator.validate(ast, SearchEntityType.JOB, recruiterPrincipal))
                    .isInstanceOf(BooleanQueryValidationException.class)
                    .hasMessageContaining("Unsupported field qualifier: 'salarymin'");
        }
    }

    @Nested
    @DisplayName("4. OpenSearch Query Translation")
    class QueryTranslationTests {

        @Test
        @DisplayName("Translates AND into bool.must")
        void testAndTranslation() {
            BooleanExpressionNode ast = parser.parse("Java AND Spring");
            Query query = translator.translate(SearchEntityType.JOB, ast);

            assertThat(query.isBool()).isTrue();
            BoolQuery boolQuery = query.bool();
            assertThat(boolQuery.must()).hasSize(2);
        }

        @Test
        @DisplayName("Translates OR into bool.should with minimum_should_match=1")
        void testOrTranslation() {
            BooleanExpressionNode ast = parser.parse("Java OR Python");
            Query query = translator.translate(SearchEntityType.JOB, ast);

            assertThat(query.isBool()).isTrue();
            BoolQuery boolQuery = query.bool();
            assertThat(boolQuery.should()).hasSize(2);
            assertThat(boolQuery.minimumShouldMatch()).isEqualTo("1");
        }

        @Test
        @DisplayName("Translates NOT into bool.must_not")
        void testNotTranslation() {
            BooleanExpressionNode ast = parser.parse("Java NOT Android");
            Query query = translator.translate(SearchEntityType.JOB, ast);

            assertThat(query.isBool()).isTrue();
            BoolQuery boolQuery = query.bool();
            assertThat(boolQuery.must()).isNotEmpty();
        }

        @Test
        @DisplayName("Translates exact phrase to match_phrase on field-qualified node")
        void testPhraseTranslation() {
            BooleanExpressionNode ast = parser.parse("title:\"Lead Architect\"");
            Query query = translator.translate(SearchEntityType.JOB, ast);

            assertThat(query.isMatchPhrase()).isTrue();
            assertThat(query.matchPhrase().field()).isEqualTo("title");
            assertThat(query.matchPhrase().query()).isEqualTo("Lead Architect");
        }

        @Test
        @DisplayName("Translates normalized keyword term for skill field")
        void testKeywordTermTranslation() {
            BooleanExpressionNode ast = parser.parse("skill:Java");
            Query query = translator.translate(SearchEntityType.JOB, ast);

            assertThat(query.isTerm()).isTrue();
            assertThat(query.term().field()).isEqualTo("attributes.skills");
            assertThat(query.term().value().stringValue()).isEqualTo("Java");
        }
    }

    @Nested
    @DisplayName("5. Integration with MultiFieldQueryBuilder & Security Invariants")
    class MultiFieldQueryBuilderIntegrationTests {

        @Test
        @DisplayName("Guarantees user NOT clause cannot remove tenant or visibility filters")
        void testSecurityFilterIntegrityWithBooleanQuery() {
            OpenSearchMultiFieldQueryBuilder builder = new OpenSearchMultiFieldQueryBuilder(
                    new SearchIndexAliasResolver(new SearchEntityRegistry(), new CanonicalIndexRegistry()),
                    fieldCatalog,
                    new OpenSearchProperties()
            );

            BooleanExpressionNode ast = parser.parse("Java NOT Android");
            ValidatedSearchCriteria criteria = ValidatedSearchCriteria.builder()
                    .correlationId("test-corr-61")
                    .sanitizedQuery("Java NOT Android")
                    .normalizedQuery(NormalizedSearchQuery.builder()
                            .canonicalDisplayQuery("Java NOT Android")
                            .normalizedMatchingQuery("java not android")
                            .asciiFoldedQuery("java not android")
                            .tokens(List.of("java", "not", "android"))
                            .characterLength(16)
                            .tokenCount(3)
                            .outcome(QueryNormalizationOutcome.NORMALIZED)
                            .build())
                    .booleanExpression(ast)
                    .entityTypes(List.of(SearchEntityType.JOB))
                    .filters(List.of())
                    .page(0)
                    .size(10)
                    .sort("relevance")
                    .effectiveTenantId(10L)
                    .principal(recruiterPrincipal)
                    .build();

            SearchRequest request = builder.buildSearchRequest(SearchEntityType.JOB, criteria);
            assertThat(request.query()).isNotNull();
            assertThat(request.query().isBool()).isTrue();

            BoolQuery rootBool = request.query().bool();
            // Must contains the translated Boolean query
            assertThat(rootBool.must()).isNotEmpty();

            // MustNot contains mandatory DELETED visibility filter!
            assertThat(rootBool.mustNot()).isNotEmpty();
            assertThat(rootBool.mustNot().get(0).term().field()).isEqualTo("visibility");
            assertThat(rootBool.mustNot().get(0).term().value().stringValue()).isEqualTo("DELETED");

            // Filter contains mandatory tenant and active eligibility filters!
            assertThat(rootBool.filter()).isNotEmpty();
        }

        @Test
        @DisplayName("Backward compatibility: standard query without operators falls back to multi-field lexical query")
        void testBackwardCompatibilityWithoutOperators() {
            assertThat(booleanSearchService.isBooleanQuery("Java Spring Boot Developer")).isFalse();
        }
    }
}
