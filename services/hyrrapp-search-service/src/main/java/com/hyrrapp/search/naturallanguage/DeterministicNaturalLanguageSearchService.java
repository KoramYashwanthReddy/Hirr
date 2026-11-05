package com.hyrrapp.search.naturallanguage;

import com.hyrrapp.search.booleanquery.BooleanSearchService;
import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Service facade orchestrating deterministic natural language search query parsing,
 * validation, and translation to Module 61 Boolean AST (Module 62).
 */
@Slf4j
@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class DeterministicNaturalLanguageSearchService {

    private final DeterministicNaturalLanguageParser parser;
    private final BooleanSearchService booleanSearchService;
    private final NaturalLanguageInterpretationProperties properties;

    public DeterministicNaturalLanguageSearchService() {
        this(
                new DeterministicNaturalLanguageParser(),
                new BooleanSearchService(),
                new NaturalLanguageInterpretationProperties()
        );
    }

    /**
     * Checks whether a raw query string qualifies for natural language sentence parsing.
     */
    public boolean isNaturalLanguageQuery(String rawQuery) {
        if (!properties.isEnabled() || rawQuery == null || rawQuery.isBlank()) {
            return false;
        }
        if (rawQuery.length() > properties.getMaxQueryLength()) {
            return false;
        }
        return parser.isNaturalLanguageSentence(rawQuery);
    }

    /**
     * Interprets a natural language query and compiles its logical structure to a Module 61 AST.
     */
    public Optional<DeterministicQueryInterpretationDto> interpret(String rawQuery, SearchPrincipal principal) {
        if (!isNaturalLanguageQuery(rawQuery)) {
            return Optional.empty();
        }

        log.debug("Interpreting natural language search query: '{}'", rawQuery);
        DeterministicQueryInterpretationDto interpretation = parser.parse(rawQuery);

        return Optional.of(interpretation);
    }

    /**
     * Compiles an interpretation's Boolean expression into a validated Module 61 AST node.
     */
    public Optional<BooleanExpressionNode> compileToAst(
            DeterministicQueryInterpretationDto interpretation,
            SearchEntityType targetEntity,
            SearchPrincipal principal
    ) {
        if (interpretation == null || interpretation.getCompiledBooleanExpression() == null) {
            return Optional.empty();
        }

        String booleanExpr = interpretation.getCompiledBooleanExpression();
        log.debug("Compiling natural language expression '{}' to Boolean AST for entity {}", booleanExpr, targetEntity);

        return booleanSearchService.parseAndValidate(booleanExpr, targetEntity, principal);
    }
}

