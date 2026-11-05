package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * High-level service facade for parsing, validating, and translating Boolean search queries (Module 61).
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class BooleanSearchService {

    private final BooleanQueryTokenizer tokenizer;
    private final BooleanQueryParser parser;
    private final BooleanQueryValidator validator;
    private final OpenSearchBooleanQueryTranslator translator;
    private final BooleanQueryProperties properties;

    public BooleanSearchService() {
        this(
                new BooleanQueryTokenizer(),
                new BooleanQueryParser(),
                new BooleanQueryValidator(),
                new OpenSearchBooleanQueryTranslator(),
                new BooleanQueryProperties()
        );
    }

    /**
     * Checks if a raw query string qualifies for Boolean query parsing.
     */
    public boolean isBooleanQuery(String rawQuery) {
        if (!properties.isEnabled() || rawQuery == null || rawQuery.isBlank()) {
            return false;
        }
        return tokenizer.hasBooleanSyntax(rawQuery);
    }

    /**
     * Parses and validates a raw Boolean query string for the specified target entity type and principal.
     */
    public Optional<BooleanExpressionNode> parseAndValidate(
            String rawQuery,
            SearchEntityType targetEntityType,
            SearchPrincipal principal
    ) {
        if (!isBooleanQuery(rawQuery)) {
            return Optional.empty();
        }

        log.debug("Processing Boolean search query: targetEntity={}", targetEntityType);
        BooleanExpressionNode ast = parser.parse(rawQuery);
        validator.validate(ast, targetEntityType, principal);
        return Optional.of(ast);
    }

    /**
     * Parses a Boolean query string into an AST without target entity validation.
     */
    public BooleanExpressionNode parseToAst(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return null;
        }
        return parser.parse(rawQuery);
    }

    /**
     * Translates a validated Boolean AST into an OpenSearch {@link Query}.
     */
    public Query translateToOpenSearch(SearchEntityType entityType, BooleanExpressionNode ast) {
        return translator.translate(entityType, ast);
    }
}

