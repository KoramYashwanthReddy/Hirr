package com.hyrrapp.search.document;

/**
 * Contract for mapping source domain projections to canonical search document envelopes.
 *
 * @param <S> the source domain entity/projection type
 */
public interface SearchDocumentMapper<S> {

    /**
     * Identifies the canonical entity type supported by this mapper.
     */
    SearchEntityType getSupportedEntityType();

    /**
     * Converts a source domain record into a validated, canonical SearchDocumentEnvelope.
     *
     * @param source the authoritative source record
     * @return the derived search document envelope
     */
    SearchDocumentEnvelope toDocument(S source);
}

