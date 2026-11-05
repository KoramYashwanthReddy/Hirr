package com.hyrrapp.search.booleanquery;

import com.hyrrapp.search.booleanquery.ast.*;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.retrieval.SearchFieldDefinition.FieldMappingKind;
import com.hyrrapp.search.retrieval.SearchableFieldCatalog;
import lombok.RequiredArgsConstructor;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.query_dsl.Query;
import org.opensearch.client.opensearch._types.query_dsl.TextQueryType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Translates a validated Boolean Query AST into an OpenSearch {@link Query} specification (Module 61).
 *
 * <p>Translates:
 * <ul>
 *   <li>{@code AND} $\to$ {@code bool.must}</li>
 *   <li>{@code OR} $\to$ {@code bool.should} with {@code minimum_should_match = 1}</li>
 *   <li>{@code NOT} $\to$ {@code bool.must_not}</li>
 *   <li>Unqualified term $\to$ {@code multi_match} across approved analyzed fields</li>
 *   <li>Field-qualified term $\to$ {@code term} or {@code match} against canonical index path</li>
 *   <li>Exact phrase $\to$ {@code match_phrase} or {@code multi_match(type=phrase)}</li>
 *   <li>Grouping $\to$ nested {@code bool} composition preserving parenthesis boundaries</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class OpenSearchBooleanQueryTranslator {

    private final SearchableFieldCatalog fieldCatalog;
    private final BooleanSearchFieldRegistry fieldRegistry;

    public OpenSearchBooleanQueryTranslator() {
        this(new SearchableFieldCatalog(), new BooleanSearchFieldRegistry());
    }

    /**
     * Translates the given AST into an executable OpenSearch {@link Query} for the target entity type.
     */
    public Query translate(SearchEntityType entityType, BooleanExpressionNode node) {
        if (node == null) {
            throw new IllegalArgumentException("AST node must not be null");
        }
        TranslationVisitor visitor = new TranslationVisitor(entityType);
        return node.accept(visitor);
    }

    private class TranslationVisitor implements BooleanQueryVisitor<Query> {

        private final SearchEntityType entityType;
        private final List<String> boostedAnalyzedFields;

        TranslationVisitor(SearchEntityType entityType) {
            this.entityType = entityType;
            this.boostedAnalyzedFields = fieldCatalog.getBoostedAnalyzedFieldExpressions(entityType);
        }

        @Override
        public Query visit(TermNode node) {
            String fieldQualifier = node.getFieldQualifier();
            if (fieldQualifier == null) {
                // Multi-match across boosted analyzed fields
                return Query.of(q -> q.multiMatch(mm -> mm
                        .query(node.getTerm())
                        .fields(boostedAnalyzedFields)
                        .type(TextQueryType.BestFields)
                ));
            }

            // Field-qualified term
            BooleanSearchFieldRegistry.GovernedFieldMapping mapping = fieldRegistry.resolveField(entityType, fieldQualifier)
                    .orElseThrow(() -> new BooleanQueryValidationException("Field '" + fieldQualifier + "' is not supported for domain '" + entityType.getCode() + "'"));

            if (mapping.mappingKind() == FieldMappingKind.NORMALIZED_KEYWORD) {
                return Query.of(q -> q.term(t -> t
                        .field(mapping.openSearchFieldPath())
                        .value(FieldValue.of(node.getTerm()))
                        .boost(mapping.boost())
                ));
            } else {
                return Query.of(q -> q.match(m -> m
                        .field(mapping.openSearchFieldPath())
                        .query(FieldValue.of(node.getTerm()))
                        .boost(mapping.boost())
                ));
            }
        }

        @Override
        public Query visit(PhraseNode node) {
            String fieldQualifier = node.getFieldQualifier();
            if (fieldQualifier == null) {
                // Multi-match phrase across boosted analyzed fields
                return Query.of(q -> q.multiMatch(mm -> mm
                        .query(node.getPhrase())
                        .fields(boostedAnalyzedFields)
                        .type(TextQueryType.Phrase)
                ));
            }

            // Field-qualified phrase
            BooleanSearchFieldRegistry.GovernedFieldMapping mapping = fieldRegistry.resolveField(entityType, fieldQualifier)
                    .orElseThrow(() -> new BooleanQueryValidationException("Field '" + fieldQualifier + "' is not supported for domain '" + entityType.getCode() + "'"));

            return Query.of(q -> q.matchPhrase(mp -> mp
                    .field(mapping.openSearchFieldPath())
                    .query(node.getPhrase())
                    .boost(mapping.boost())
            ));
        }

        @Override
        public Query visit(AndNode node) {
            Query left = node.getLeft().accept(this);
            Query right = node.getRight().accept(this);

            return Query.of(q -> q.bool(b -> b.must(List.of(left, right))));
        }

        @Override
        public Query visit(OrNode node) {
            Query left = node.getLeft().accept(this);
            Query right = node.getRight().accept(this);

            return Query.of(q -> q.bool(b -> b
                    .should(List.of(left, right))
                    .minimumShouldMatch("1")
            ));
        }

        @Override
        public Query visit(NotNode node) {
            Query expression = node.getExpression().accept(this);

            return Query.of(q -> q.bool(b -> b.mustNot(expression)));
        }

        @Override
        public Query visit(GroupNode node) {
            return node.getInner().accept(this);
        }
    }
}

