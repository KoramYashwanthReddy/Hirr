package com.hyrrapp.search.interpretation;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Value;

import java.util.List;
import java.util.Set;

/**
 * Immutable definition of a governed HUSP synonym rule (Module 21).
 */
@Value
@Builder
public class SynonymRule {

    /**
     * Stable, unique identifier for the rule (e.g., {@code SYN-JOB-001}).
     */
    String ruleId;

    /**
     * Canonical normalized term or phrase (e.g., {@code software engineer}).
     */
    String canonicalTerm;

    /**
     * Approved normalized alternative terms or phrases (e.g., {@code ["software developer"]}).
     */
    List<String> alternatives;

    /**
     * Expansion direction ({@link SynonymDirection#BIDIRECTIONAL} or {@link SynonymDirection#DIRECTIONAL}).
     */
    @Builder.Default
    SynonymDirection direction = SynonymDirection.BIDIRECTIONAL;

    /**
     * Entity types to which this rule applies. Empty set indicates global applicability across all domains.
     */
    @Builder.Default
    Set<SearchEntityType> applicableEntityTypes = Set.of();

    /**
     * Supported ISO language code (defaults to {@code "en"}).
     */
    @Builder.Default
    String locale = "en";

    /**
     * Whether this rule is active. Disabled rules are never applied.
     */
    @Builder.Default
    boolean enabled = true;

    /**
     * Schema/rule version number.
     */
    @Builder.Default
    int version = 1;

    public boolean appliesTo(SearchEntityType entityType) {
        if (!enabled) {
            return false;
        }
        if (applicableEntityTypes == null || applicableEntityTypes.isEmpty()) {
            return true;
        }
        return entityType != null && applicableEntityTypes.contains(entityType);
    }
}

