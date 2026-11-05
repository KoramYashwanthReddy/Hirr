package com.hyrrapp.search.retrieval;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Value;

/**
 * Immutable server-side definition of an approved OpenSearch searchable field (Module 20).
 */
@Value
@Builder
public class SearchFieldDefinition {

    public enum FieldMappingKind {
        /**
         * OpenSearch {@code text} field tokenized by standard tokenizer with lowercase + asciifolding.
         */
        ANALYZED_TEXT,

        /**
         * OpenSearch {@code keyword} field normalized with lowercase + asciifolding (preserves symbols like C++, C#, .NET).
         */
        NORMALIZED_KEYWORD,

        /**
         * OpenSearch {@code .raw} keyword subfield on a text property using keyword normalizer.
         */
        RAW_SUBFIELD
    }

    SearchEntityType entityType;
    String logicalName;
    String openSearchFieldPath;
    FieldMappingKind mappingKind;
    float boost;
    String analyzerOrNormalizer;
    String privacyClassification;

    /**
     * Returns the OpenSearch boosted field expression (e.g., {@code "title^3.0"}).
     */
    public String toBoostedFieldExpression() {
        return openSearchFieldPath + "^" + boost;
    }
}

